package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.data.model.CustomChannel
import com.example.data.model.CustomFeed
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Device-local storage backed by SharedPreferences.
 * No account, no login, and no cloud data collection.
 * Shared as a singleton so both the app UI and Android Auto's MediaLibraryService
 * stay immediately in sync for favorites and custom radio stations.
 */
class LocalUserDataStore private constructor(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _preferences = MutableStateFlow(loadPreferences())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    private val _customFeeds = MutableStateFlow(loadCustomFeeds())
    val customFeeds: StateFlow<List<CustomFeed>> = _customFeeds.asStateFlow()

    private val _customChannels = MutableStateFlow(loadCustomChannels())
    val customChannels: StateFlow<List<CustomChannel>> = _customChannels.asStateFlow()

    private val _readArticleIds = MutableStateFlow(loadReadArticleIds())
    val readArticleIds: StateFlow<Set<String>> = _readArticleIds.asStateFlow()

    private fun todayIsoDate(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date())
    }

    private fun loadPreferences(): UserPreferences {
        val hasInit = prefs.getBoolean(KEY_INITIALIZED, false)
        val favRadios = if (hasInit) {
            readStringList(KEY_FAV_RADIOS)
        } else {
            listOf("rne_1", "cadena_ser")
        }
        val favTvs = if (hasInit) {
            readStringList(KEY_FAV_TVS)
        } else {
            listOf("rtve_24h")
        }
        val favFeeds = readStringList(KEY_FAV_FEEDS)
        val hiddenDefaultFeeds = prefs.getStringSet(KEY_HIDDEN_DEFAULT_FEEDS, emptySet())?.toSet() ?: emptySet()
        return UserPreferences(
            cityName = prefs.getString(KEY_CITY_NAME, "Madrid") ?: "Madrid",
            cityRegion = prefs.getString(KEY_CITY_REGION, "Comunidad de Madrid, España")
                ?: "Comunidad de Madrid, España",
            latitude = prefs.getString(KEY_LAT, "40.4168")?.toDoubleOrNull() ?: 40.4168,
            longitude = prefs.getString(KEY_LON, "-3.7038")?.toDoubleOrNull() ?: -3.7038,
            dailyLimit = prefs.getInt(KEY_DAILY_LIMIT, 15).coerceIn(5, 50),
            favoriteRadioIds = favRadios,
            favoriteTvIds = favTvs,
            favoriteFeedIds = favFeeds,
            hiddenDefaultFeedIds = hiddenDefaultFeeds,
            darkMode = prefs.getBoolean(KEY_DARK_MODE, false),
            radioWarmPoolEnabled = prefs.getBoolean(KEY_RADIO_WARM_POOL, true),
            lastDigestDate = prefs.getString(KEY_LAST_DIGEST_DATE, "") ?: ""
        )
    }

    private fun loadCustomFeeds(): List<CustomFeed> {
        val raw = prefs.getString(KEY_CUSTOM_FEEDS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CustomFeed(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            url = obj.optString("url"),
                            feedType = obj.optString("feedType", "rss_news"),
                            category = obj.optString("category", "General")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun loadCustomChannels(): List<CustomChannel> {
        val raw = prefs.getString(KEY_CUSTOM_CHANNELS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CustomChannel(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            streamUrl = obj.optString("streamUrl"),
                            channelType = obj.optString("channelType", "radio"),
                            category = obj.optString("category", "Personalizada")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun loadReadArticleIds(): Set<String> {
        return prefs.getStringSet(KEY_READ_ARTICLES, emptySet())?.toSet() ?: emptySet()
    }

    private fun readStringList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i)
                    if (value.isNotBlank()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeStringList(key: String, values: List<String>) {
        val arr = JSONArray()
        values.forEach { arr.put(it) }
        prefs.edit {
            putBoolean(KEY_INITIALIZED, true)
            putString(key, arr.toString())
        }
    }

    fun ensureInitialized() {
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            prefs.edit {
                putBoolean(KEY_INITIALIZED, true)
                putString(KEY_FAV_RADIOS, JSONArray(listOf("rne_1", "cadena_ser")).toString())
                putString(KEY_FAV_TVS, JSONArray(listOf("rtve_24h")).toString())
            }
            _preferences.value = loadPreferences()
        }
    }

    fun saveCity(cityName: String, cityRegion: String, latitude: Double, longitude: Double) {
        val cleanName = cityName.trim().take(120)
        if (cleanName.isEmpty()) return
        val cleanRegion = cityRegion.trim().take(120)
        val lat = latitude.coerceIn(-90.0, 90.0)
        val lon = longitude.coerceIn(-180.0, 180.0)
        prefs.edit {
            putBoolean(KEY_INITIALIZED, true)
            putString(KEY_CITY_NAME, cleanName)
            putString(KEY_CITY_REGION, cleanRegion)
            putString(KEY_LAT, lat.toString())
            putString(KEY_LON, lon.toString())
        }
        _preferences.value = _preferences.value.copy(
            cityName = cleanName,
            cityRegion = cleanRegion,
            latitude = lat,
            longitude = lon
        )
    }

    fun saveDailyLimit(limit: Int) {
        val bounded = limit.coerceIn(5, 50)
        prefs.edit {
            putBoolean(KEY_INITIALIZED, true)
            putInt(KEY_DAILY_LIMIT, bounded)
        }
        _preferences.value = _preferences.value.copy(dailyLimit = bounded)
    }

    fun saveDarkMode(enabled: Boolean) {
        prefs.edit {
            putBoolean(KEY_INITIALIZED, true)
            putBoolean(KEY_DARK_MODE, enabled)
        }
        _preferences.value = _preferences.value.copy(darkMode = enabled)
    }

    fun saveRadioWarmPoolEnabled(enabled: Boolean) {
        prefs.edit {
            putBoolean(KEY_INITIALIZED, true)
            putBoolean(KEY_RADIO_WARM_POOL, enabled)
        }
        _preferences.value = _preferences.value.copy(radioWarmPoolEnabled = enabled)
    }

    fun toggleFavoriteRadio(stationId: String) {
        val current = _preferences.value.favoriteRadioIds
        val updated = if (stationId in current) {
            current.filterNot { it == stationId }
        } else {
            (current + stationId).distinct().take(100)
        }
        writeStringList(KEY_FAV_RADIOS, updated)
        _preferences.value = _preferences.value.copy(favoriteRadioIds = updated)
    }

    fun setFavoriteRadioOrder(orderedIds: List<String>) {
        val cleaned = orderedIds.distinct().take(100)
        writeStringList(KEY_FAV_RADIOS, cleaned)
        _preferences.value = _preferences.value.copy(favoriteRadioIds = cleaned)
    }

    fun toggleFavoriteTv(channelId: String) {
        val current = _preferences.value.favoriteTvIds
        val updated = if (channelId in current) {
            current.filterNot { it == channelId }
        } else {
            (current + channelId).distinct().take(100)
        }
        writeStringList(KEY_FAV_TVS, updated)
        _preferences.value = _preferences.value.copy(favoriteTvIds = updated)
    }

    fun setFavoriteTvOrder(orderedIds: List<String>) {
        val cleaned = orderedIds.distinct().take(100)
        writeStringList(KEY_FAV_TVS, cleaned)
        _preferences.value = _preferences.value.copy(favoriteTvIds = cleaned)
    }

    fun toggleFavoriteFeed(feedId: String) {
        val current = _preferences.value.favoriteFeedIds
        val updated = if (feedId in current) {
            current.filterNot { it == feedId }
        } else {
            (current + feedId).distinct().take(100)
        }
        writeStringList(KEY_FAV_FEEDS, updated)
        _preferences.value = _preferences.value.copy(favoriteFeedIds = updated)
    }

    fun hideDefaultFeed(feedId: String) {
        val updatedHidden = _preferences.value.hiddenDefaultFeedIds + feedId
        val updatedFavs = _preferences.value.favoriteFeedIds.filterNot { it == feedId }
        prefs.edit {
            putBoolean(KEY_INITIALIZED, true)
            putStringSet(KEY_HIDDEN_DEFAULT_FEEDS, updatedHidden)
        }
        writeStringList(KEY_FAV_FEEDS, updatedFavs)
        _preferences.value = _preferences.value.copy(
            hiddenDefaultFeedIds = updatedHidden,
            favoriteFeedIds = updatedFavs
        )
    }

    fun restoreDefaultFeeds() {
        prefs.edit {
            putBoolean(KEY_INITIALIZED, true)
            putStringSet(KEY_HIDDEN_DEFAULT_FEEDS, emptySet())
        }
        _preferences.value = _preferences.value.copy(hiddenDefaultFeedIds = emptySet())
    }

    fun markDigestViewed() {
        val today = todayIsoDate()
        prefs.edit {
            putBoolean(KEY_INITIALIZED, true)
            putString(KEY_LAST_DIGEST_DATE, today)
        }
        _preferences.value = _preferences.value.copy(lastDigestDate = today)
    }

    fun addCustomFeed(name: String, url: String, feedType: String, category: String) {
        val cleanName = name.trim().take(80)
        val cleanUrl = url.trim().take(500)
        val cleanCat = category.trim().ifBlank { "General" }.take(40)
        val cleanType = if (feedType == "youtube_rss") "youtube_rss" else "rss_news"
        if (cleanName.isEmpty() || (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://"))) {
            return
        }
        val item = CustomFeed(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            url = cleanUrl,
            feedType = cleanType,
            category = cleanCat
        )
        val updated = _customFeeds.value + item
        persistCustomFeeds(updated)
        _customFeeds.value = updated
    }

    fun deleteCustomFeed(feedId: String) {
        val updated = _customFeeds.value.filterNot { it.id == feedId }
        persistCustomFeeds(updated)
        _customFeeds.value = updated
        val fullId = "custom_$feedId"
        if (fullId in _preferences.value.favoriteFeedIds) {
            val updatedFavs = _preferences.value.favoriteFeedIds.filterNot { it == fullId }
            writeStringList(KEY_FAV_FEEDS, updatedFavs)
            _preferences.value = _preferences.value.copy(favoriteFeedIds = updatedFavs)
        }
    }

    private fun persistCustomFeeds(list: List<CustomFeed>) {
        val arr = JSONArray()
        list.forEach { feed ->
            arr.put(
                JSONObject().apply {
                    put("id", feed.id)
                    put("name", feed.name)
                    put("url", feed.url)
                    put("feedType", feed.feedType)
                    put("category", feed.category)
                }
            )
        }
        prefs.edit { putString(KEY_CUSTOM_FEEDS, arr.toString()) }
    }

    fun addCustomChannel(name: String, streamUrl: String, channelType: String, category: String) {
        val cleanName = name.trim().take(80)
        val cleanUrl = streamUrl.trim().take(500)
        val cleanCat = category.trim().ifBlank { "Personalizada" }.take(40)
        val cleanType = if (channelType == "tv") "tv" else "radio"
        if (cleanName.isEmpty() || (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://"))) {
            return
        }
        val item = CustomChannel(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            streamUrl = cleanUrl,
            channelType = cleanType,
            category = cleanCat
        )
        val updated = _customChannels.value + item
        persistCustomChannels(updated)
        _customChannels.value = updated
    }

    fun deleteCustomChannel(channelId: String) {
        val updated = _customChannels.value.filterNot { it.id == channelId }
        persistCustomChannels(updated)
        _customChannels.value = updated
    }

    private fun persistCustomChannels(list: List<CustomChannel>) {
        val arr = JSONArray()
        list.forEach { ch ->
            arr.put(
                JSONObject().apply {
                    put("id", ch.id)
                    put("name", ch.name)
                    put("streamUrl", ch.streamUrl)
                    put("channelType", ch.channelType)
                    put("category", ch.category)
                }
            )
        }
        prefs.edit { putString(KEY_CUSTOM_CHANNELS, arr.toString()) }
    }

    fun markArticleRead(articleHash: String) {
        val safeId = articleHash.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(64)
        if (safeId.isEmpty()) return
        val updated = (_readArticleIds.value + safeId)
        val bounded = if (updated.size > 500) updated.drop(updated.size - 500).toSet() else updated
        prefs.edit { putStringSet(KEY_READ_ARTICLES, bounded) }
        _readArticleIds.value = bounded
    }

    companion object {
        private const val PREFS_NAME = "pulso_diario_local_prefs"
        private const val KEY_INITIALIZED = "initialized"
        private const val KEY_CITY_NAME = "city_name"
        private const val KEY_CITY_REGION = "city_region"
        private const val KEY_LAT = "city_lat"
        private const val KEY_LON = "city_lon"
        private const val KEY_DAILY_LIMIT = "daily_limit"
        private const val KEY_FAV_RADIOS = "favorite_radio_ids"
        private const val KEY_FAV_TVS = "favorite_tv_ids"
        private const val KEY_FAV_FEEDS = "favorite_feed_ids"
        private const val KEY_HIDDEN_DEFAULT_FEEDS = "hidden_default_feed_ids"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_RADIO_WARM_POOL = "radio_warm_pool_enabled"
        private const val KEY_LAST_DIGEST_DATE = "last_digest_date"
        private const val KEY_CUSTOM_FEEDS = "custom_feeds"
        private const val KEY_CUSTOM_CHANNELS = "custom_channels"
        private const val KEY_READ_ARTICLES = "read_article_ids"

        @Volatile
        private var instance: LocalUserDataStore? = null

        fun getInstance(context: Context): LocalUserDataStore {
            return instance ?: synchronized(this) {
                instance ?: LocalUserDataStore(context.applicationContext).also { instance = it }
            }
        }

        fun hashArticleUrl(url: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
            return digest.take(16).joinToString("") { "%02x".format(it) }
        }
    }
}
