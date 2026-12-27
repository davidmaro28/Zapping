package com.example.data.network

import android.text.Html
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Fetches and extracts readable paragraph text from a news article URL so Android TextToSpeech
 * can read the full story aloud without HTML boilerplate, scripts, or navigation clutter.
 * Falls back cleanly to the RSS summary when a page is paywalled, blocked, or offline.
 */
object ArticleTextExtractor {

    private const val TAG = "ArticleTextExtractor"
    private const val MAX_BYTES = 1_200_000
    private const val MAX_SPEECH_CHARS = 10_000

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val BLOCK_TAGS_TO_STRIP = listOf(
        "script", "style", "noscript", "svg", "iframe", "header",
        "footer", "nav", "aside", "form", "button", "figure", "figcaption"
    )

    private val BOILERPLATE_HINTS = listOf(
        "cookies", "política de privacidad", "suscríbete", "inicia sesión",
        "derechos reservados", "síguenos en", "newsletter", "aviso legal",
        "boletín diario", "aceptar todas", "publicidad", "contenido patrocinado"
    )

    suspend fun extractReadableText(url: String, fallbackSummary: String): String = withContext(Dispatchers.IO) {
        val cleanFallback = fallbackSummary.trim()
        if (!isSafeHttpUrl(url)) return@withContext cleanFallback

        try {
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept", "text/html,application/xhtml+xml")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext cleanFallback
                }
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                if (contentType.isNotEmpty() && !contentType.contains("html") && !contentType.contains("text")) {
                    return@withContext cleanFallback
                }
                val bodyBytes = response.body?.source()?.let { source ->
                    source.request(MAX_BYTES.toLong())
                    val buffer = source.buffer
                    val readLen = buffer.size.coerceAtMost(MAX_BYTES.toLong()).toInt()
                    buffer.readByteArray(readLen.toLong())
                } ?: return@withContext cleanFallback

                val html = bodyBytes.toString(Charsets.UTF_8)
                val extracted = parseParagraphs(html)
                if (extracted.length >= 160 && extracted.length >= cleanFallback.length) {
                    extracted.take(MAX_SPEECH_CHARS)
                } else if (cleanFallback.isNotBlank()) {
                    cleanFallback
                } else {
                    extracted.take(MAX_SPEECH_CHARS)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not extract article text for $url: ${e.message}")
            cleanFallback
        }
    }

    fun isSafeHttpUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        return try {
            val uri = URI(rawUrl.trim())
            val scheme = uri.scheme?.lowercase()
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    private fun parseParagraphs(rawHtml: String): String {
        // Focus on <article> or <main> container when available for higher signal-to-noise ratio.
        val scoped = extractTagContent(rawHtml, "article")
            ?: extractTagContent(rawHtml, "main")
            ?: rawHtml

        var cleaned = scoped.replace(Regex("<!--[\\s\\S]*?-->"), " ")
        for (tag in BLOCK_TAGS_TO_STRIP) {
            cleaned = cleaned.replace(
                Regex("<$tag\\b[^>]*>[\\s\\S]*?</$tag>", RegexOption.IGNORE_CASE),
                " "
            )
        }

        val paragraphRegex = Regex("<p\\b[^>]*>([\\s\\S]*?)</p>", RegexOption.IGNORE_CASE)
        val paragraphs = mutableListOf<String>()
        val seen = HashSet<String>()

        for (match in paragraphRegex.findAll(cleaned)) {
            val text = decodeHtml(match.groupValues[1])
            if (text.length < 48) continue
            val lower = text.lowercase()
            if (BOILERPLATE_HINTS.any { lower.contains(it) }) continue
            if (seen.add(text)) {
                paragraphs.add(text)
            }
            if (paragraphs.sumOf { it.length } >= MAX_SPEECH_CHARS) break
        }

        return paragraphs.joinToString("\n\n").trim()
    }

    private fun extractTagContent(html: String, tagName: String): String? {
        val regex = Regex("<$tagName\\b[^>]*>([\\s\\S]*?)</$tagName>", RegexOption.IGNORE_CASE)
        return regex.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.length >= 250 }
    }

    private fun decodeHtml(raw: String): String {
        val withoutTags = raw.replace(Regex("<[^>]+>"), " ")
        val decoded = Html.fromHtml(withoutTags, Html.FROM_HTML_MODE_LEGACY).toString()
        return decoded
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
