package com.example.data.network

import android.text.Html
import android.util.Log
import com.example.data.local.LocalUserDataStore
import com.example.data.model.FeedArticle
import com.example.data.model.FeedSource
import com.example.data.model.FeedSourceKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class RssRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val dateFormats = listOf(
        SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH),
        SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.ENGLISH),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    )

    suspend fun fetchAllFeeds(sources: List<FeedSource>): Pair<List<FeedArticle>, String?> = coroutineScope {
        val results = sources.map { source ->
            async(Dispatchers.IO) {
                try {
                    Result.success(fetchSingleFeed(source))
                } catch (e: Exception) {
                    Log.w("RssRepository", "Failed feed ${source.name}: ${e.message}")
                    Result.failure(e)
                }
            }
        }.awaitAll()

        val articles = results.flatMap { it.getOrDefault(emptyList()) }
            .distinctBy { it.link }
            .sortedByDescending { it.publishedAtMillis }

        val failedCount = results.count { it.isFailure }
        val partialMsg = if (failedCount > 0 && articles.isNotEmpty()) {
            "$failedCount fuente(s) no respondieron ahora mismo."
        } else if (failedCount > 0 && articles.isEmpty()) {
            "No se pudieron cargar titulares. Comprueba tu conexión."
        } else null

        articles to partialMsg
    }

    suspend fun validateFeedUrl(url: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PulsoDiarioAndroid/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                if (body.contains("<rss", ignoreCase = true) || body.contains("<feed", ignoreCase = true)) {
                    Result.success(extractFeedTitle(body) ?: "Fuente RSS")
                } else {
                    Result.failure(Exception("La dirección no parece un feed RSS o Atom válido."))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchSingleFeed(source: FeedSource): List<FeedArticle> {
        val request = Request.Builder()
            .url(source.url)
            .header("User-Agent", "PulsoDiarioAndroid/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val xml = response.body?.string().orEmpty()
            return parseXml(xml, source).take(12)
        }
    }

    private fun extractFeedTitle(xml: String): String? {
        return try {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
            val parser = factory.newPullParser().apply { setInput(StringReader(xml)) }
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "title") {
                    return cleanHtml(parser.nextText()).take(60)
                }
                eventType = parser.next()
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun parseXml(xml: String, source: FeedSource): List<FeedArticle> {
        val items = mutableListOf<FeedArticle>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser().apply { setInput(StringReader(xml)) }

        var inEntry = false
        var currentTitle = ""
        var currentSummary = ""
        var currentLink = ""
        var currentDate = ""
        var currentImage: String? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase(Locale.US)
                    if (tag == "item" || tag == "entry") {
                        inEntry = true
                        currentTitle = ""
                        currentSummary = ""
                        currentLink = ""
                        currentDate = ""
                        currentImage = null
                    } else if (inEntry) {
                        when (tag) {
                            "title" -> currentTitle = safeNextText(parser)
                            "description", "summary", "media:description", "content:encoded" -> {
                                val text = safeNextText(parser)
                                if (currentSummary.isBlank() && text.isNotBlank()) {
                                    currentSummary = text
                                }
                                if (currentImage == null) {
                                    currentImage = extractImgFromHtml(text)
                                }
                            }
                            "link" -> {
                                val href = parser.getAttributeValue(null, "href")
                                if (!href.isNullOrBlank()) {
                                    val rel = parser.getAttributeValue(null, "rel")
                                    if (currentLink.isBlank() || rel == "alternate") {
                                        currentLink = href
                                    }
                                } else {
                                    val text = safeNextText(parser)
                                    if (text.isNotBlank()) currentLink = text
                                }
                            }
                            "pubdate", "published", "updated", "dc:date" -> {
                                if (currentDate.isBlank()) currentDate = safeNextText(parser)
                            }
                            "enclosure", "media:content", "media:thumbnail" -> {
                                val url = parser.getAttributeValue(null, "url")
                                if (!url.isNullOrBlank() && currentImage == null &&
                                    (tag == "media:thumbnail" || !url.endsWith(".mp3"))
                                ) {
                                    currentImage = url
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase(Locale.US)
                    if ((tag == "item" || tag == "entry") && inEntry) {
                        inEntry = false
                        val titleClean = cleanHtml(currentTitle)
                        val linkClean = currentLink.trim()
                        if (titleClean.isNotBlank() && linkClean.startsWith("http")) {
                            val millis = parseDateMillis(currentDate)
                            items.add(
                                FeedArticle(
                                    idHash = LocalUserDataStore.hashArticleUrl(linkClean),
                                    sourceId = source.id,
                                    sourceName = source.name,
                                    sourceShortBadge = source.shortBadge,
                                    sourceAccentHex = source.accentColorHex,
                                    sourceKind = source.kind,
                                    title = titleClean,
                                    summary = cleanHtml(currentSummary).take(220),
                                    link = linkClean,
                                    imageUrl = currentImage?.takeIf { it.startsWith("http") },
                                    publishedAtMillis = millis,
                                    publishedLabel = formatRelativeSpanish(millis)
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return try {
            parser.nextText().orEmpty().trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun cleanHtml(raw: String): String {
        if (raw.isBlank()) return ""
        val decoded = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
        return decoded.replace(Regex("\\s+"), " ").trim()
    }

    private fun extractImgFromHtml(html: String): String? {
        val match = Regex("<img[^>]+src=[\"'](https?://[^\"']+)[\"']", RegexOption.IGNORE_CASE)
            .find(html)
        return match?.groupValues?.getOrNull(1)
    }

    private fun parseDateMillis(raw: String): Long {
        if (raw.isBlank()) return System.currentTimeMillis()
        for (format in dateFormats) {
            try {
                val parsed = format.parse(raw.trim())
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return System.currentTimeMillis()
    }

    private fun formatRelativeSpanish(millis: Long): String {
        val diffMin = ((System.currentTimeMillis() - millis) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 2 -> "Ahora"
            diffMin < 60 -> "Hace $diffMin min"
            diffMin < 1440 -> "Hace ${diffMin / 60} h"
            else -> "Hace ${diffMin / 1440} d"
        }
    }

    companion object {
        fun normalizeYouTubeFeedUrl(input: String): String {
            val trimmed = input.trim()
            if (trimmed.contains("feeds/videos.xml")) return trimmed
            if (trimmed.startsWith("UC") && trimmed.length >= 20 && !trimmed.contains("/")) {
                return "https://www.youtube.com/feeds/videos.xml?channel_id=$trimmed"
            }
            val channelIdMatch = Regex("youtube\\.com/channel/(UC[a-zA-Z0-9_-]+)").find(trimmed)
            if (channelIdMatch != null) {
                return "https://www.youtube.com/feeds/videos.xml?channel_id=${channelIdMatch.groupValues[1]}"
            }
            return trimmed
        }
    }
}
