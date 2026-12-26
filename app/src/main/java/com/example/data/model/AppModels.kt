package com.example.data.model

// ---------------- Local User Models ----------------

data class UserPreferences(
    val cityName: String = "Madrid",
    val cityRegion: String = "Comunidad de Madrid, España",
    val latitude: Double = 40.4168,
    val longitude: Double = -3.7038,
    val dailyLimit: Int = 15,
    val favoriteRadioIds: List<String> = emptyList(),
    val favoriteTvIds: List<String> = emptyList(),
    val favoriteFeedIds: List<String> = emptyList(),
    val hiddenDefaultFeedIds: Set<String> = emptySet(),
    val darkMode: Boolean = false,
    val radioWarmPoolEnabled: Boolean = true,
    val lastDigestDate: String = ""
)

data class CustomFeed(
    val id: String = "",
    val name: String = "",
    val url: String = "",
    val feedType: String = "rss_news", // "rss_news" or "youtube_rss"
    val category: String = "General"
)

data class CustomChannel(
    val id: String = "",
    val name: String = "",
    val streamUrl: String = "",
    val channelType: String = "radio", // "radio" or "tv"
    val category: String = "General"
)

data class ReadArticle(
    val id: String = "",
    val articleUrl: String = "",
    val sourceName: String = "",
    val readDate: String = ""
)

// ---------------- Media & Content Domain Models ----------------

enum class ChannelType { RADIO, TV }

data class MediaChannel(
    val id: String,
    val name: String,
    val subtitle: String,
    val streamUrl: String,
    val channelType: ChannelType,
    val category: String,
    val accentColorHex: Long,
    val badgeShort: String,
    val logoUrl: String? = null,
    val customDocId: String? = null,
    val isWebChannel: Boolean = false,
    val webPlatformLabel: String? = null
)

enum class FeedSourceKind {
    NEWSPAPER,
    YOUTUBE
}

data class FeedSource(
    val id: String,
    val name: String,
    val shortBadge: String,
    val url: String,
    val kind: FeedSourceKind,
    val category: String,
    val accentColorHex: Long,
    val customDocId: String? = null
)

data class FeedArticle(
    val idHash: String,
    val sourceId: String,
    val sourceName: String,
    val sourceShortBadge: String,
    val sourceAccentHex: Long,
    val sourceKind: FeedSourceKind,
    val title: String,
    val summary: String,
    val link: String,
    val imageUrl: String?,
    val publishedAtMillis: Long,
    val publishedLabel: String
)

// ---------------- Weather Models ----------------

data class CityOption(
    val name: String,
    val region: String,
    val latitude: Double,
    val longitude: Double
)

data class HourlyForecastPoint(
    val hourLabel: String,
    val temperatureC: Double,
    val weatherCode: Int,
    val precipitationProb: Int
)

data class DailyForecastPoint(
    val dayLabel: String,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val precipitationProb: Int
)

data class WeatherReport(
    val cityName: String,
    val region: String,
    val currentTempC: Double,
    val apparentTempC: Double,
    val windSpeedKmh: Double,
    val humidityPercent: Int,
    val uvIndex: Double,
    val weatherCode: Int,
    val conditionLabel: String,
    val hourly: List<HourlyForecastPoint>,
    val daily: List<DailyForecastPoint>,
    val updatedTimeLabel: String
)

// ---------------- AI Daily Digest Models ----------------

data class DailyDigestResult(
    val editionGreeting: String,
    val executiveSummary: String,
    val topHeadlines: List<String>,
    val watchOrListen: List<String>,
    val weatherNote: String,
    val generatedWithFallback: Boolean = false
)

sealed interface DigestUiState {
    data object Idle : DigestUiState
    data object Loading : DigestUiState
    data class Streaming(val rawPreview: String) : DigestUiState
    data class Success(val digest: DailyDigestResult) : DigestUiState
    data class Error(val message: String) : DigestUiState
}

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Success(val report: WeatherReport) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

sealed interface PressUiState {
    data object Loading : PressUiState
    data class Success(
        val articles: List<FeedArticle>,
        val partialError: String? = null
    ) : PressUiState
    data class Error(val message: String) : PressUiState
}
