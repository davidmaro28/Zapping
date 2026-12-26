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
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

/**
 * Foreground MediaLibraryService keeping live radio playback alive across screen lock
 * and app switches, exposing Spanish radio + audio-only open-air TV to Android Auto,
 * and maintaining a bounded muted warm-connection pool (up to 4 favorite/recent stations)
 * so switching between stations is instant and avoids repeating opening pre-roll ads.
 */
@OptIn(UnstableApi::class)
class RadioPlaybackService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var localStore: LocalUserDataStore
    private lateinit var mediaSourceFactory: DefaultMediaSourceFactory
    private lateinit var audioAttributes: AudioAttributes
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Bounded LRU warm pool: key = channel id, value = live ExoPlayer (only activeId is audible).
    private val warmPlayers = LinkedHashMap<String, ExoPlayer>(4, 0.75f, true)
    private var activeChannelId: String? = null
    private var warmPreloadJob: Job? = null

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
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                .buildUpon()
                .add(SessionCommand(CMD_PLAY_STATION, Bundle.EMPTY))
                .add(SessionCommand(CMD_RELEASE_WARM_POOL, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            return when (customCommand.customAction) {
                CMD_PLAY_STATION -> {
                    val id = args.getString(EXTRA_CHANNEL_ID)
                    val station = id?.let(::findStationById)
                    if (station != null) {
                        activateStation(station)
                        Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    } else {
                        Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
                    }
                }
                CMD_RELEASE_WARM_POOL -> {
                    releaseInactiveWarmPlayers(stopActive = true)
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                else -> Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
            }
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

        audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) Zapping/2.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)

        mediaSourceFactory = DefaultMediaSourceFactory(httpDataSourceFactory)

        val initialPlayer = buildAudioOnlyPlayer(handleAudioFocus = true)

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, initialPlayer, libraryCallback)
            .setSessionActivity(sessionActivityIntent)
            .build()

        // Push live updates to Android Auto and enforce warm-pool toggle changes.
        serviceScope.launch {
            combine(localStore.preferences, localStore.customChannels) { prefs, custom ->
                Triple(prefs, prefs.favoriteTvIds, custom)
            }.drop(1).collect { (prefs, _, _) ->
                if (!prefs.radioWarmPoolEnabled) {
                    releaseInactiveWarmPlayers(stopActive = false)
                }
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
                    FOLDER_TV_AUDIO,
                    getStationsForFolder(FOLDER_TV_AUDIO).size,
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

    private fun buildAudioOnlyPlayer(handleAudioFocus: Boolean): ExoPlayer {
        return ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, handleAudioFocus)
            .setHandleAudioBecomingNoisy(handleAudioFocus)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                // Disable video decoding so TV HLS channels stream audio-only smoothly in Android Auto.
                trackSelectionParameters = trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .build()
            }
    }

    private fun activateStation(station: MediaChannel) {
        val warmEnabled = localStore.preferences.value.radioWarmPoolEnabled
        val session = mediaLibrarySession ?: return

        if (!warmEnabled) {
            releaseInactiveWarmPlayers(stopActive = false)
            val player = session.player as? ExoPlayer ?: buildAudioOnlyPlayer(true).also { session.setPlayer(it) }
            player.setAudioAttributes(audioAttributes, true)
            player.volume = 1f
            player.setMediaItem(toPlayableMediaItem(station))
            player.prepare()
            player.playWhenReady = true
            activeChannelId = station.id
            warmPlayers[station.id] = player
            return
        }

        val previousId = activeChannelId
        if (previousId != null && previousId != station.id) {
            warmPlayers[previousId]?.let { prev ->
                // Keep the previous HTTP stream alive & muted so switching back avoids repeating the pre-roll ad.
                prev.volume = 0f
                prev.setAudioAttributes(audioAttributes, false)
            }
        }

        val existing = warmPlayers[station.id]
        val canReuse = existing != null &&
            existing.playerError == null &&
            existing.playbackState != Player.STATE_IDLE &&
            existing.mediaItemCount > 0

        val target = if (canReuse) {
            existing.apply {
                setAudioAttributes(audioAttributes, true)
                volume = 1f
                playWhenReady = true
            }
        } else {
            existing?.release()
            warmPlayers.remove(station.id)
            evictIfNeeded(protectId = previousId)
            buildAudioOnlyPlayer(handleAudioFocus = true).apply {
                volume = 1f
                setMediaItem(toPlayableMediaItem(station))
                prepare()
                playWhenReady = true
            }
        }

        val previousSessionPlayer = session.player
        warmPlayers[station.id] = target
        activeChannelId = station.id
        if (session.player !== target) {
            session.setPlayer(target)
        }
        // Release the placeholder initial player created in onCreate() if it was never added to warmPlayers.
        if (previousSessionPlayer !== target && warmPlayers.values.none { it === previousSessionPlayer }) {
            runCatching { previousSessionPlayer.release() }
        }

        if (station.channelType == ChannelType.RADIO) {
            scheduleFavoritePrewarm(excludeId = station.id)
        }
    }

    private fun evictIfNeeded(protectId: String?) {
        while (warmPlayers.size >= MAX_WARM_PLAYERS) {
            val victimKey = warmPlayers.keys.firstOrNull { it != activeChannelId && it != protectId }
                ?: warmPlayers.keys.firstOrNull { it != activeChannelId }
                ?: break
            warmPlayers.remove(victimKey)?.release()
        }
    }

    private fun scheduleFavoritePrewarm(excludeId: String) {
        warmPreloadJob?.cancel()
        if (!localStore.preferences.value.radioWarmPoolEnabled) return
        warmPreloadJob = serviceScope.launch {
            val favorites = getStationsForFolder(FOLDER_FAVORITES)
                .filter { it.id != excludeId && it.id !in warmPlayers.keys }
                .take((MAX_WARM_PLAYERS - 1).coerceAtLeast(0))

            for (fav in favorites) {
                delay(1_500L)
                if (!localStore.preferences.value.radioWarmPoolEnabled) break
                if (activeChannelId == null) break
                if (fav.id in warmPlayers.keys) continue
                if (warmPlayers.size >= MAX_WARM_PLAYERS) break
                val mutedPlayer = buildAudioOnlyPlayer(handleAudioFocus = false).apply {
                    volume = 0f
                    setMediaItem(toPlayableMediaItem(fav))
                    prepare()
                    playWhenReady = true
                }
                warmPlayers[fav.id] = mutedPlayer
            }
        }
    }

    private fun releaseInactiveWarmPlayers(stopActive: Boolean) {
        warmPreloadJob?.cancel()
        val active = mediaLibrarySession?.player
        val activeKey = activeChannelId
        val iterator = warmPlayers.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (stopActive) {
                if (entry.value === active) {
                    entry.value.stop()
                    entry.value.clearMediaItems()
                    entry.value.volume = 1f
                } else {
                    entry.value.release()
                    iterator.remove()
                }
            } else if (entry.key != activeKey && entry.value !== active) {
                entry.value.release()
                iterator.remove()
            }
        }
        if (stopActive) {
            active?.stop()
            active?.clearMediaItems()
            activeChannelId = null
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        releaseInactiveWarmPlayers(stopActive = true)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        warmPreloadJob?.cancel()
        serviceScope.cancel()
        val sessionPlayer = mediaLibrarySession?.player
        val sessionInPool = sessionPlayer != null && warmPlayers.values.any { it === sessionPlayer }
        warmPlayers.values.forEach { runCatching { it.release() } }
        warmPlayers.clear()
        if (sessionPlayer != null && !sessionInPool) {
            runCatching { sessionPlayer.release() }
        }
        mediaLibrarySession?.release()
        mediaLibrarySession = null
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

    private fun allTvChannels(): List<MediaChannel> {
        val customTvs = localStore.customChannels.value
            .filter { it.channelType == "tv" }
            .map { ch ->
                MediaChannel(
                    id = "custom_${ch.id}",
                    name = ch.name,
                    subtitle = "${ch.category} · Añadida por ti",
                    streamUrl = ch.streamUrl,
                    channelType = ChannelType.TV,
                    category = ch.category,
                    accentColorHex = 0xFF1B56A8,
                    badgeShort = ch.name.take(3).uppercase(),
                    customDocId = ch.id
                )
            }
        // Only open-air HLS channels can play audio-only in Android Auto (skip WebView/DRM channels).
        val all = (customTvs + SpainCatalog.fallbackTvChannels.filterNot { it.isWebChannel })
            .sortedWith { a, b -> spanishCollator.compare(a.name, b.name) }
        val favIds = localStore.preferences.value.favoriteTvIds
        if (favIds.isEmpty()) return all
        val byId = all.associateBy { it.id }
        val orderedFavs = favIds.mapNotNull { byId[it] }
        val favSet = orderedFavs.map { it.id }.toSet()
        return orderedFavs + all.filter { it.id !in favSet }
    }

    private fun buildRootFolders(): List<MediaItem> {
        val stations = allStations()
        val tvCount = allTvChannels().size
        val favCount = localStore.preferences.value.favoriteRadioIds.count { id ->
            stations.any { it.id == id }
        }
        val categoriesCount = buildCategoryFolders().size

        // Top-level root fits cleanly within Android Auto's 4-tab limit.
        return listOf(
            buildFolderItem(
                FOLDER_FAVORITES,
                "Favoritas",
                if (favCount > 0) "$favCount emisoras" else "Marca tus favoritas en el móvil"
            ),
            buildFolderItem(FOLDER_ALL, "Todas (A–Z)", "${stations.size} emisoras"),
            buildFolderItem(FOLDER_CATEGORIES, "Categorías", "$categoriesCount grupos"),
            buildFolderItem(FOLDER_TV_AUDIO, "TV (Audio)", "$tvCount canales · solo audio")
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
            FOLDER_TV_AUDIO -> allTvChannels()
            else -> emptyList()
        }
    }

    private fun findStationById(mediaId: String): MediaChannel? {
        return allStations().firstOrNull { it.id == mediaId }
            ?: allTvChannels().firstOrNull { it.id == mediaId }
    }

    private fun searchStations(query: String): List<MediaChannel> {
        val q = query.trim().lowercase(Locale("es", "ES"))
        val combined = allStations() + allTvChannels()
        if (q.isEmpty()) return allStations().take(15)
        return combined.filter { station ->
            station.name.lowercase(Locale("es", "ES")).contains(q) ||
                station.category.lowercase(Locale("es", "ES")).contains(q) ||
                station.subtitle.lowercase(Locale("es", "ES")).contains(q)
        }
    }

    private fun resolveMediaItem(item: MediaItem): MediaItem? {
        val localConfig = item.localConfiguration
        if (localConfig != null && localConfig.uri.toString().isNotBlank()) {
            val builder = item.buildUpon()
            if (localConfig.uri.toString().contains(".m3u8", ignoreCase = true)) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            return builder.build()
        }
        findStationById(item.mediaId)?.let { return toPlayableMediaItem(it) }
        val voiceQuery = item.requestMetadata.searchQuery
        if (!voiceQuery.isNullOrBlank()) {
            searchStations(voiceQuery).firstOrNull()?.let { return toPlayableMediaItem(it) }
        }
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
        val subtitlePrefix = if (station.channelType == ChannelType.TV) "TV (audio)" else station.category
        val metadata = MediaMetadata.Builder()
            .setTitle(station.name)
            .setSubtitle("$subtitlePrefix · ${station.subtitle}")
            .setArtist(subtitlePrefix)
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
        const val MAX_WARM_PLAYERS = 4

        const val CMD_PLAY_STATION = "zapping_cmd_play_station"
        const val CMD_RELEASE_WARM_POOL = "zapping_cmd_release_warm_pool"
        const val EXTRA_CHANNEL_ID = "channel_id"

        const val ROOT_ID = "pulso_radio_root"
        const val FOLDER_FAVORITES = "pulso_folder_favorites"
        const val FOLDER_ALL = "pulso_folder_all"
        const val FOLDER_CATEGORIES = "pulso_folder_categories"
        const val FOLDER_NEWS = "pulso_folder_news"
        const val FOLDER_MUSIC = "pulso_folder_music"
        const val FOLDER_SPORTS = "pulso_folder_sports"
        const val FOLDER_CULTURE = "pulso_folder_culture"
        const val FOLDER_REGIONAL = "pulso_folder_regional"
        const val FOLDER_TV_AUDIO = "pulso_folder_tv_audio"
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
