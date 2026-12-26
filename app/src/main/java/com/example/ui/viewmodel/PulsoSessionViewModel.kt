package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalUserDataStore
import com.example.data.model.ChannelType
import com.example.data.model.CustomChannel
import com.example.data.model.CustomFeed
import com.example.data.model.FeedSource
import com.example.data.model.FeedSourceKind
import com.example.data.model.MediaChannel
import com.example.data.model.SpainCatalog
import com.example.data.model.UserPreferences
import com.example.data.network.RssRepository
import com.example.data.network.TdtChannelsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PulsoSessionViewModel(
    private val localStore: LocalUserDataStore,
    private val tdtRepo: TdtChannelsRepository = TdtChannelsRepository(),
    private val rssRepo: RssRepository = RssRepository()
) : ViewModel() {

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    private val _tdtChannels = MutableStateFlow<List<MediaChannel>>(SpainCatalog.fallbackTvChannels)
    private val _isLoadingTdt = MutableStateFlow(false)
    val isLoadingTdt: StateFlow<Boolean> = _isLoadingTdt.asStateFlow()

    val preferences: StateFlow<UserPreferences> = localStore.preferences
    val customFeeds: StateFlow<List<CustomFeed>> = localStore.customFeeds
    val customChannels: StateFlow<List<CustomChannel>> = localStore.customChannels
    val readArticleIds: StateFlow<Set<String>> = localStore.readArticleIds

    val radioStations: StateFlow<List<MediaChannel>> = customChannels
        .combine(preferences) { custom, _ ->
            val customRadios = custom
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
            customRadios + SpainCatalog.defaultRadioStations
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SpainCatalog.defaultRadioStations)

    val tvChannels: StateFlow<List<MediaChannel>> = combine(_tdtChannels, customChannels) { tdt, custom ->
        val customTvs = custom
            .filter { it.channelType == "tv" }
            .map { ch ->
                MediaChannel(
                    id = "custom_${ch.id}",
                    name = ch.name,
                    subtitle = "${ch.category} · IPTV propio",
                    streamUrl = ch.streamUrl,
                    channelType = ChannelType.TV,
                    category = ch.category,
                    accentColorHex = 0xFF365573,
                    badgeShort = ch.name.take(3).uppercase(),
                    customDocId = ch.id
                )
            }
        customTvs + tdt
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SpainCatalog.fallbackTvChannels)

    val feedSources: StateFlow<List<FeedSource>> = customFeeds
        .combine(preferences) { custom, prefs ->
            val defaults = SpainCatalog.defaultFeedSources.filterNot { it.id in prefs.hiddenDefaultFeedIds }
            val mapped = custom.map { feed ->
                val isYt = feed.feedType == "youtube_rss"
                FeedSource(
                    id = "custom_${feed.id}",
                    name = feed.name,
                    shortBadge = if (isYt) "YT" else feed.name.take(2).uppercase(),
                    url = feed.url,
                    kind = if (isYt) FeedSourceKind.YOUTUBE else FeedSourceKind.NEWSPAPER,
                    category = feed.category,
                    accentColorHex = if (isYt) 0xFFCC2B24 else 0xFF2E6A60,
                    customDocId = feed.id
                )
            }
            defaults + mapped
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SpainCatalog.defaultFeedSources)

    init {
        localStore.ensureInitialized()
        refreshTdtChannels()
    }

    fun refreshTdtChannels() {
        viewModelScope.launch {
            _isLoadingTdt.value = true
            try {
                _tdtChannels.value = tdtRepo.fetchSpanishTvChannels()
            } finally {
                _isLoadingTdt.value = false
            }
        }
    }

    fun saveDarkMode(enabled: Boolean) {
        localStore.saveDarkMode(enabled)
    }

    fun saveRadioWarmPoolEnabled(enabled: Boolean) {
        localStore.saveRadioWarmPoolEnabled(enabled)
        _userMessage.value = if (enabled) {
            "Cambio rápido activado (mantiene hasta 4 emisoras en silencio)."
        } else {
            "Cambio rápido desactivado (ahorro máximo de datos y batería)."
        }
    }

    fun notifyWebSessionsCleared() {
        _userMessage.value = "Sesiones locales de TV web borradas del dispositivo."
    }

    fun toggleFavoriteRadio(stationId: String) {
        localStore.toggleFavoriteRadio(stationId)
    }

    fun setFavoriteRadioOrder(orderedIds: List<String>) {
        localStore.setFavoriteRadioOrder(orderedIds)
    }

    fun toggleFavoriteTv(channelId: String) {
        localStore.toggleFavoriteTv(channelId)
    }

    fun setFavoriteTvOrder(orderedIds: List<String>) {
        localStore.setFavoriteTvOrder(orderedIds)
    }

    fun toggleFavoriteFeed(feedId: String) {
        localStore.toggleFavoriteFeed(feedId)
    }

    fun removeFeedSource(source: FeedSource) {
        if (source.customDocId != null) {
            localStore.deleteCustomFeed(source.customDocId)
        } else {
            localStore.hideDefaultFeed(source.id)
        }
        _userMessage.value = "Fuente eliminada: ${source.name}"
    }

    fun restoreDefaultFeeds() {
        localStore.restoreDefaultFeeds()
        _userMessage.value = "Fuentes predeterminadas restauradas."
    }

    fun saveCity(name: String, region: String, lat: Double, lon: Double) {
        localStore.saveCity(name, region, lat, lon)
        _userMessage.value = "Ciudad guardada: $name"
    }

    fun saveDailyLimit(limit: Int) {
        localStore.saveDailyLimit(limit)
        _userMessage.value = "Edición diaria ajustada a $limit noticias."
    }

    fun markArticleRead(articleHash: String) {
        localStore.markArticleRead(articleHash)
    }

    fun markDigestViewed() {
        localStore.markDigestViewed()
    }

    fun addCustomFeed(
        name: String,
        rawUrl: String,
        isYouTube: Boolean,
        category: String,
        onDone: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            val normalizedUrl = if (isYouTube) {
                RssRepository.normalizeYouTubeFeedUrl(rawUrl)
            } else {
                rawUrl.trim()
            }
            if (!normalizedUrl.startsWith("http://") && !normalizedUrl.startsWith("https://")) {
                onDone(false, "Introduce una URL válida que empiece por https://")
                return@launch
            }
            val validation = rssRepo.validateFeedUrl(normalizedUrl)
            if (validation.isFailure) {
                onDone(false, validation.exceptionOrNull()?.localizedMessage ?: "No se pudo validar el feed RSS.")
                return@launch
            }
            val finalName = name.trim().ifBlank { validation.getOrNull() ?: "Nueva fuente" }
            localStore.addCustomFeed(
                name = finalName,
                url = normalizedUrl,
                feedType = if (isYouTube) "youtube_rss" else "rss_news",
                category = category.ifBlank { if (isYouTube) "YouTube" else "Prensa" }
            )
            _userMessage.value = "Fuente añadida: $finalName"
            onDone(true, null)
        }
    }

    fun deleteCustomFeed(feedId: String) {
        localStore.deleteCustomFeed(feedId)
        _userMessage.value = "Fuente eliminada."
    }

    fun addCustomChannel(
        name: String,
        streamUrl: String,
        type: ChannelType,
        category: String,
        onDone: (Boolean, String?) -> Unit
    ) {
        val cleanName = name.trim()
        val cleanUrl = streamUrl.trim()
        if (cleanName.isBlank()) {
            onDone(false, "Escribe un nombre para el canal.")
            return
        }
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            onDone(false, "La URL debe empezar por https:// o http://")
            return
        }
        localStore.addCustomChannel(
            name = cleanName,
            streamUrl = cleanUrl,
            channelType = if (type == ChannelType.TV) "tv" else "radio",
            category = category.ifBlank { if (type == ChannelType.TV) "IPTV" else "Personalizada" }
        )
        _userMessage.value = "Canal guardado: $cleanName"
        onDone(true, null)
    }

    fun deleteCustomChannel(channelId: String) {
        localStore.deleteCustomChannel(channelId)
        _userMessage.value = "Canal eliminado."
    }

    fun clearMessage() {
        _userMessage.value = null
    }
}
