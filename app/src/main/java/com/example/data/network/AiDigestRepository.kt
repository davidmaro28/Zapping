package com.example.data.network

import android.util.Log
import com.example.data.model.DailyDigestResult
import com.example.data.model.FeedArticle
import com.example.data.model.WeatherReport
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiDigestRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class AiDigestRepository {

    private val digestSchema = Schema.obj(
        properties = mapOf(
            "editionGreeting" to Schema.string(description = "Short warm editorial greeting in Spanish for today's edition."),
            "executiveSummary" to Schema.string(description = "Calm 2-3 sentence synthesis in Spanish of the most important real news provided."),
            "topHeadlines" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 concise bullet summaries in Spanish with source attribution."
            ),
            "watchOrListen" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 recommended items (YouTube videos or topics to follow on radio) from the input."
            ),
            "weatherNote" to Schema.string(description = "One short practical sentence in Spanish summarizing the weather alert/forecast provided.")
        )
    )

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = digestSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "Eres el editor jefe de Zapping, una revista digital española serena y sin ruido. " +
                        "Resume exclusivamente los titulares RSS y datos meteorológicos reales recibidos, sin inventar hechos. " +
                        "Responde en español claro, directo y calmado."
                )
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (MINIMAL returns HTTP 400).
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    suspend fun generateDailyDigest(
        articles: List<FeedArticle>,
        weather: WeatherReport?,
        onProgress: (String) -> Unit
    ): DailyDigestResult {
        val newsSection = articles.take(18).joinToString("\n") { article ->
            "- [${article.sourceName} | ${article.sourceKind.name}] ${article.title} (${article.publishedLabel})"
        }.ifBlank { "No hay titulares cargados todavía." }

        val weatherSection = if (weather != null) {
            "Ciudad: ${weather.cityName}. Actual: ${weather.currentTempC.toInt()}°C, ${weather.conditionLabel}. " +
                "Viento: ${weather.windSpeedKmh.toInt()} km/h, humedad: ${weather.humidityPercent}%, UV máx: ${weather.uvIndex}. " +
                "Hoy máx/mín: ${weather.daily.firstOrNull()?.tempMaxC?.toInt() ?: 0}°C / ${weather.daily.firstOrNull()?.tempMinC?.toInt() ?: 0}°C."
        } else {
            "Sin datos meteorológicos cargados."
        }

        val prompt = """
            Prepara el Resumen Diario de hoy para Zapping basándote únicamente en estos datos reales:

            TITULARES Y VÍDEOS:
            $newsSection

            EL TIEMPO:
            $weatherSection
        """.trimIndent()

        var usedFallback = false
        val rawJson = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                streamJson(primaryModel, prompt, onProgress)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary digest timed out; failing over to flash-lite", e)
            usedFallback = true
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamJson(fallbackModel, prompt, onProgress)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary digest hit transient failure; failing over to flash-lite", e)
            usedFallback = true
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamJson(fallbackModel, prompt, onProgress)
            }
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("El modelo devolvió un resumen vacío.")
        }

        val json = JSONObject(rawJson)
        val topArr = json.optJSONArray("topHeadlines")
        val topList = buildList {
            if (topArr != null) {
                for (i in 0 until topArr.length()) add(topArr.optString(i))
            }
        }.filter { it.isNotBlank() }

        val watchArr = json.optJSONArray("watchOrListen")
        val watchList = buildList {
            if (watchArr != null) {
                for (i in 0 until watchArr.length()) add(watchArr.optString(i))
            }
        }.filter { it.isNotBlank() }

        return DailyDigestResult(
            editionGreeting = json.optString("editionGreeting", "Tu edición de hoy"),
            executiveSummary = json.optString("executiveSummary", ""),
            topHeadlines = topList,
            watchOrListen = watchList,
            weatherNote = json.optString("weatherNote", ""),
            generatedWithFallback = usedFallback
        )
    }

    private suspend fun streamJson(
        model: GenerativeModel,
        prompt: String,
        onProgress: (String) -> Unit
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onProgress(buffer.toString())
            }
        }
        return buffer.toString()
    }
}
