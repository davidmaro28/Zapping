package com.example.media

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.example.MainActivity
import com.example.R
import com.example.data.local.LocalUserDataStore
import com.example.data.model.ChannelType
import com.example.data.model.MediaChannel
import com.example.data.model.SpainCatalog
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

/**
 * Foreground MediaLibraryService keeping live radio playback alive across screen lock
 * and app switches, AND exposing the full Spanish radio catalog to Android Auto with
 * browsable folders (Favoritas, Todas A–Z, Noticias, Música, Deportes, Cultura,
 * Autonómicas, Propias) and voice/text search.
 */
@OptIn(UnstableApi::class)
class RadioPlaybackService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var localStore: LocalUserDataStore
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val spanishCollator = Collator.getInstance(Locale("es", "ES")).apply {
        strength = Collator.PRIMARY
    }

    private val defaultArtworkUri: Uri by lazy {
        Uri.Builder()
            .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
            .authority(packageName)
            .appendPath(R.drawable.img_radio_hero_clean_1798106099283.toString())
            .build()
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS)
                .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
                .build()
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootExtras = Bundle().apply {
                putBoolean(EXTRA_CONTENT_STYLE_SUPPORTED, true)
                putBoolean(EXTRA_SEARCH_SUPPORTED, true)
                putInt(EXTRA_CONTENT_STYLE_BROWSABLE_HINT, CONTENT_STYLE_LIST_ITEM)
                putInt(EXTRA_CONTENT_STYLE_PLAYABLE_HINT, CONTENT_STYLE_LIST_ITEM)
            }
            val rootItem = buildFolderItem(
                id = ROOT_ID,
                title = getString(R.string.app_name),
                subtitle = getString(R.string.radio_subtitle)
            )
            val resultParams = LibraryParams.Builder()
                .setExtras(rootExtras)
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, resultParams))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val items = when (parentId) {
                ROOT_ID -> buildRootFolders()
                FOLDER_CATEGORIES -> buildCategoryFolders()
                else -> getStationsForFolder(parentId).map(::toPlayableMediaItem)
            }
            val safePage = page.coerceAtLeast(0)
            val safeSize = if (pageSize <= 0) items.size.coerceAtLeast(1) else pageSize
            val fromIndex = (safePage * safeSize).coerceAtMost(items.size)
            val toIndex = (fromIndex + safeSize).coerceAtMost(items.size)
            val pageSlice = items.subList(fromIndex, toIndex)
            return Futures.immediateFuture(
                LibraryResult.ofItemList(ImmutableList.copyOf(pageSlice), params)
            )
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            if (mediaId == ROOT_ID) {
                return Futures.immediateFuture(
                    LibraryResult.ofItem(
                        buildFolderItem(ROOT_ID, getString(R.string.app_name), getString(R.string.radio_subtitle)),
                        null
                    )
                )
            }
            (buildRootFolders() + buildCategoryFolders()).firstOrNull { it.mediaId == mediaId }?.let { folder ->
                return Futures.immediateFuture(LibraryResult.ofItem(folder, null))
            }
            val station = findStationById(mediaId)
            return if (station != null) {
                Futures.immediateFuture(LibraryResult.ofItem(toPlayableMediaItem(station), null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            }
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            val count = searchStations(query).size
            session.notifySearchResultChanged(browser, query, count, params)
            return Futures.immediateFuture(LibraryResult.ofVoid(params))
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val matches = searchStations(query).map(::toPlayableMediaItem)
            val safePage = page.coerceAtLeast(0)
            val safeSize = if (pageSize <= 0) matches.size.coerceAtLeast(1) else pageSize
            val fromIndex = (safePage * safeSize).coerceAtMost(matches.size)
            val toIndex = (fromIndex + safeSize).coerceAtMost(matches.size)
            return Futures.immediateFuture(
                LibraryResult.ofItemList(ImmutableList.copyOf(matches.subList(fromIndex, toIndex)), params)
            )
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.mapNotNull(::resolveMediaItem).toMutableList()
            return Futures.immediateFuture(resolved)
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val resolved = mediaItems.mapNotNull(::resolveMediaItem)
            val safeIndex = if (resolved.isEmpty()) 0 else startIndex.coerceIn(0, resolved.lastIndex)
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(resolved, safeIndex, startPositionMs)
            )
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val fallbackStation = getStationsForFolder(FOLDER_FAVORITES).firstOrNull()
                ?: allStations().firstOrNull()
            val items = fallbackStation?.let { listOf(toPlayableMediaItem(it)) }.orEmpty()
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(items, 0, C.TIME_UNSET)
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        localStore = LocalUserDataStore.getInstance(this)
        localStore.ensureInitialized()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.radio_notif_channel_name)
            .build()
            .apply { setSmallIcon(R.drawable.ic_car_radio_notification) }
        setMediaNotificationProvider(notificationProvider)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) PulsoDiario/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)

        val mediaSourceFactory = DefaultMediaSourceFactory(httpDataSourceFactory)

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, libraryCallback)
            .setSessionActivity(sessionActivityIntent)
            .build()

        // Push live updates to Android Auto whenever favorites or custom stations change on the phone.
        serviceScope.launch {
            combine(localStore.preferences, localStore.customChannels) { prefs, custom ->
                prefs.favoriteRadioIds to custom
            }.drop(1).collect {
                mediaLibrarySession?.notifyChildrenChanged(ROOT_ID, buildRootFolders().size, null)
                mediaLibrarySession?.notifyChildrenChanged(
                    FOLDER_FAVORITES,
                    getStationsForFolder(FOLDER_FAVORITES).size,
                    null
                )
                mediaLibrarySession?.notifyChildrenChanged(
                    FOLDER_ALL,
                    getStationsForFolder(FOLDER_ALL).size,
                    null
                )
                mediaLibrarySession?.notifyChildrenChanged(
                    FOLDER_CATEGORIES,
                    buildCategoryFolders().size,
                    null
                )
                mediaLibrarySession?.notifyChildrenChanged(
                    FOLDER_CUSTOM,
                    getStationsForFolder(FOLDER_CUSTOM).size,
                    null
                )
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        mediaLibrarySession?.player?.let { player ->
            player.stop()
            player.clearMediaItems()
        }
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }

    private fun allStations(): List<MediaChannel> {
        val customRadios = localStore.customChannels.value
            .filter { it.channelType == "radio" }
            .map { ch ->
                MediaChannel(
                    id = "custom_${ch.id}",
                    name = ch.name,
                    subtitle = "${ch.category} · Añadida por ti",
                    streamUrl = ch.streamUrl,
                    channelType = ChannelType.RADIO,
                    category = ch.category,
                    accentColorHex = 0xFF2E6A60,
                    badgeShort = ch.name.take(3).uppercase(),
                    customDocId = ch.id
                )
            }
        return (customRadios + SpainCatalog.defaultRadioStations)
            .sortedWith { a, b -> spanishCollator.compare(a.name, b.name) }
    }

    private fun buildRootFolders(): List<MediaItem> {
        val stations = allStations()
        val favCount = localStore.preferences.value.favoriteRadioIds.count { id ->
            stations.any { it.id == id }
        }
        val categoriesCount = buildCategoryFolders().size

        // Keep top-level root within Android Auto's recommended 4-tab limit.
        return listOf(
            buildFolderItem(
                FOLDER_FAVORITES,
                "Favoritas",
                if (favCount > 0) "$favCount emisoras" else "Marca tus favoritas en el móvil"
            ),
            buildFolderItem(FOLDER_ALL, "Todas (A–Z)", "${stations.size} emisoras"),
            buildFolderItem(FOLDER_CATEGORIES, "Categorías", "$categoriesCount grupos")
        )
    }

    private fun buildCategoryFolders(): List<MediaItem> {
        val stations = allStations()
        val customCount = stations.count { it.customDocId != null }

        return buildList {
            add(buildFolderItem(FOLDER_NEWS, "Noticias", "${getStationsForFolder(FOLDER_NEWS).size} emisoras"))
            add(buildFolderItem(FOLDER_MUSIC, "Música", "${getStationsForFolder(FOLDER_MUSIC).size} emisoras"))
            add(buildFolderItem(FOLDER_SPORTS, "Deportes", "${getStationsForFolder(FOLDER_SPORTS).size} emisoras"))
            add(buildFolderItem(FOLDER_CULTURE, "Cultura", "${getStationsForFolder(FOLDER_CULTURE).size} emisoras"))
            add(
                buildFolderItem(
                    FOLDER_REGIONAL,
                    "Autonómicas",
                    "${getStationsForFolder(FOLDER_REGIONAL).size} emisoras"
                )
            )
            if (customCount > 0) {
                add(buildFolderItem(FOLDER_CUSTOM, "Propias", "$customCount emisoras"))
            }
        }
    }

    private fun getStationsForFolder(folderId: String): List<MediaChannel> {
        val stations = allStations()
        val favIds = localStore.preferences.value.favoriteRadioIds
        return when (folderId) {
            FOLDER_FAVORITES -> {
                val byId = stations.associateBy { it.id }
                favIds.mapNotNull { byId[it] }
            }
            FOLDER_ALL -> stations
            FOLDER_NEWS -> stations.filter {
                it.category.equals("Noticias", ignoreCase = true) ||
                    it.category.contains("Info", ignoreCase = true)
            }
            FOLDER_MUSIC -> stations.filter { it.category.contains("Músic", ignoreCase = true) }
            FOLDER_SPORTS -> stations.filter { it.category.contains("Deport", ignoreCase = true) }
            FOLDER_CULTURE -> stations.filter { it.category.contains("Cultur", ignoreCase = true) }
            FOLDER_REGIONAL -> stations.filter { it.category.contains("Auton", ignoreCase = true) }
            FOLDER_CUSTOM -> stations.filter { it.customDocId != null }
            else -> emptyList()
        }
    }

    private fun findStationById(mediaId: String): MediaChannel? {
        return allStations().firstOrNull { it.id == mediaId }
    }

    private fun searchStations(query: String): List<MediaChannel> {
        val q = query.trim().lowercase(Locale("es", "ES"))
        val stations = allStations()
        if (q.isEmpty()) return stations.take(15)
        return stations.filter { station ->
            station.name.lowercase(Locale("es", "ES")).contains(q) ||
                station.category.lowercase(Locale("es", "ES")).contains(q) ||
                station.subtitle.lowercase(Locale("es", "ES")).contains(q)
        }
    }

    private fun resolveMediaItem(item: MediaItem): MediaItem? {
        // 1. Direct URI already provided by the in-app MediaController
        val localConfig = item.localConfiguration
        if (localConfig != null && localConfig.uri.toString().isNotBlank()) {
            val builder = item.buildUpon()
            if (localConfig.uri.toString().contains(".m3u8", ignoreCase = true)) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            return builder.build()
        }
        // 2. Lookup by mediaId (Android Auto browse selection)
        findStationById(item.mediaId)?.let { return toPlayableMediaItem(it) }
        // 3. Voice query fallback ("Reproducir LOS40 en Zapping")
        val voiceQuery = item.requestMetadata.searchQuery
        if (!voiceQuery.isNullOrBlank()) {
            searchStations(voiceQuery).firstOrNull()?.let { return toPlayableMediaItem(it) }
        }
        // 4. Empty play request (e.g. Android Auto auto-play): start first favorite or first station
        val fav = getStationsForFolder(FOLDER_FAVORITES).firstOrNull()
        return (fav ?: allStations().firstOrNull())?.let(::toPlayableMediaItem)
    }

    private fun buildFolderItem(id: String, title: String, subtitle: String): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun toPlayableMediaItem(station: MediaChannel): MediaItem {
        val artworkUri = station.logoUrl
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?.toUri()
            ?: defaultArtworkUri
        val metadata = MediaMetadata.Builder()
            .setTitle(station.name)
            .setSubtitle("${station.category} · ${station.subtitle}")
            .setArtist(station.category)
            .setStation(station.name)
            .setArtworkUri(artworkUri)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
            .build()
        val builder = MediaItem.Builder()
            .setMediaId(station.id)
            .setUri(station.streamUrl.toUri())
            .setMediaMetadata(metadata)
        if (station.streamUrl.contains(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        return builder.build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.radio_notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.radio_notif_channel_desc)
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "pulso_diario_live_radio"

        const val ROOT_ID = "pulso_radio_root"
        const val FOLDER_FAVORITES = "pulso_folder_favorites"
        const val FOLDER_ALL = "pulso_folder_all"
        const val FOLDER_CATEGORIES = "pulso_folder_categories"
        const val FOLDER_NEWS = "pulso_folder_news"
        const val FOLDER_MUSIC = "pulso_folder_music"
        const val FOLDER_SPORTS = "pulso_folder_sports"
        const val FOLDER_CULTURE = "pulso_folder_culture"
        const val FOLDER_REGIONAL = "pulso_folder_regional"
        const val FOLDER_CUSTOM = "pulso_folder_custom"

        private const val EXTRA_CONTENT_STYLE_SUPPORTED =
            "android.media.browse.CONTENT_STYLE_SUPPORTED"
        private const val EXTRA_SEARCH_SUPPORTED =
            "android.media.browse.SEARCH_SUPPORTED"
        private const val EXTRA_CONTENT_STYLE_BROWSABLE_HINT =
            "android.media.browse.CONTENT_STYLE_BROWSABLE_HINT"
        private const val EXTRA_CONTENT_STYLE_PLAYABLE_HINT =
            "android.media.browse.CONTENT_STYLE_PLAYABLE_HINT"
        private const val CONTENT_STYLE_LIST_ITEM = 1
    }
}
