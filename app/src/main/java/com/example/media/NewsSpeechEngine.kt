package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class SpeechEngineState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val isPaused: Boolean = false,
    val currentChunkIndex: Int = 0,
    val totalChunks: Int = 0,
    val speechRate: Float = 1.0f,
    val errorMessage: String? = null
)

/**
 * Singleton wrapper over Android TextToSpeech configured in Spanish with media audio attributes
 * so news reading works properly across phone speakers, headphones, screen lock, and Android Auto.
 */
object NewsSpeechEngine {

    private const val TAG = "NewsSpeechEngine"
    private const val MAX_CHUNK_LEN = 380

    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isInitializing = false
    private var initialized = false

    private var chunks: List<String> = emptyList()
    private var currentIndex: Int = 0
    private var activeSequenceId: String = ""
    private var activeOnComplete: (() -> Unit)? = null
    private var activeOnError: ((String) -> Unit)? = null
    private var pendingStartAction: (() -> Unit)? = null
    private var shouldBePlaying: Boolean = false

    private val _state = MutableStateFlow(SpeechEngineState())
    val state: StateFlow<SpeechEngineState> = _state.asStateFlow()

    fun ensureInitialized(context: Context, onReady: (() -> Unit)? = null) {
        if (initialized && tts != null) {
            onReady?.invoke()
            return
        }
        if (onReady != null) {
            pendingStartAction = onReady
        }
        if (isInitializing) return
        isInitializing = true
        val appContext = context.applicationContext

        mainHandler.post {
            tts = TextToSpeech(appContext) { status ->
                isInitializing = false
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    if (engine != null) {
                        configureSpanishEngine(engine)
                        attachListener(engine)
                        initialized = true
                        _state.value = _state.value.copy(isReady = true, errorMessage = null)
                        val pending = pendingStartAction
                        pendingStartAction = null
                        pending?.invoke()
                    }
                } else {
                    Log.e(TAG, "TTS initialization failed with status=$status")
                    initialized = false
                    val pending = pendingStartAction
                    pendingStartAction = null
                    _state.value = _state.value.copy(
                        isReady = false,
                        errorMessage = "El lector de voz no está disponible en este dispositivo."
                    )
                    if (pending != null) {
                        activeOnError?.invoke("El lector de voz no está disponible.")
                    }
                }
            }
        }
    }

    private fun configureSpanishEngine(engine: TextToSpeech) {
        val esLocale = Locale("es", "ES")
        val res = engine.setLanguage(esLocale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            val genericEs = Locale("es")
            val fallbackRes = engine.setLanguage(genericEs)
            if (fallbackRes == TextToSpeech.LANG_MISSING_DATA || fallbackRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.getDefault())
            }
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.setSpeechRate(_state.value.speechRate)
    }

    private fun attachListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                // Handled by main-thread state updates when queuing chunks.
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    if (!shouldBePlaying || utteranceId == null || !utteranceId.startsWith(activeSequenceId)) {
                        return@post
                    }
                    val nextIdx = currentIndex + 1
                    if (nextIdx < chunks.size) {
                        currentIndex = nextIdx
                        speakCurrentChunk()
                    } else {
                        shouldBePlaying = false
                        val done = activeOnComplete
                        activeOnComplete = null
                        activeOnError = null
                        _state.value = _state.value.copy(
                            isSpeaking = false,
                            isPaused = false,
                            currentChunkIndex = chunks.size
                        )
                        done?.invoke()
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleChunkError(utteranceId, "Error al leer el texto en voz alta.")
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleChunkError(utteranceId, "Error de lectura de voz ($errorCode).")
            }
        })
    }

    private fun handleChunkError(utteranceId: String?, message: String) {
        mainHandler.post {
            if (!shouldBePlaying || utteranceId == null || !utteranceId.startsWith(activeSequenceId)) {
                return@post
            }
            Log.w(TAG, "TTS error on chunk $utteranceId: $message")
            shouldBePlaying = false
            val errCb = activeOnError
            activeOnComplete = null
            activeOnError = null
            _state.value = _state.value.copy(
                isSpeaking = false,
                isPaused = false,
                errorMessage = message
            )
            errCb?.invoke(message)
        }
    }

    fun speak(
        context: Context,
        text: String,
        onComplete: (() -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val cleanText = text.replace(Regex("\\s+"), " ").trim()
        if (cleanText.isEmpty()) {
            onComplete?.invoke()
            return
        }

        // Invalidate any previous sequence callbacks before initializing or speaking.
        activeSequenceId = UUID.randomUUID().toString()
        chunks = splitIntoSpeechChunks(cleanText)
        currentIndex = 0
        activeOnComplete = onComplete
        activeOnError = onError
        shouldBePlaying = true

        _state.value = _state.value.copy(
            isSpeaking = true,
            isPaused = false,
            currentChunkIndex = 0,
            totalChunks = chunks.size,
            errorMessage = null
        )

        val seqAtCall = activeSequenceId
        ensureInitialized(context) {
            if (activeSequenceId != seqAtCall || !shouldBePlaying) return@ensureInitialized
            speakCurrentChunk()
        }
    }

    private fun speakCurrentChunk() {
        val engine = tts ?: return
        if (!shouldBePlaying || currentIndex >= chunks.size) return
        val chunk = chunks[currentIndex]
        val utteranceId = "${activeSequenceId}_$currentIndex"
        engine.setSpeechRate(_state.value.speechRate)
        _state.value = _state.value.copy(
            isSpeaking = true,
            isPaused = false,
            currentChunkIndex = currentIndex,
            totalChunks = chunks.size,
            errorMessage = null
        )
        val result = engine.speak(chunk, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            handleChunkError(utteranceId, "No se pudo iniciar la lectura de voz.")
        }
    }

    fun pause() {
        if (!_state.value.isSpeaking) return
        shouldBePlaying = false
        tts?.stop()
        _state.value = _state.value.copy(isSpeaking = false, isPaused = true)
    }

    fun resume(context: Context) {
        if (!_state.value.isPaused || chunks.isEmpty()) return
        shouldBePlaying = true
        _state.value = _state.value.copy(isSpeaking = true, isPaused = false, errorMessage = null)
        ensureInitialized(context) {
            if (shouldBePlaying) {
                speakCurrentChunk()
            }
        }
    }

    fun setSpeechRate(rate: Float) {
        val bounded = rate.coerceIn(0.75f, 2.0f)
        _state.value = _state.value.copy(speechRate = bounded)
        tts?.setSpeechRate(bounded)
    }

    fun stop() {
        shouldBePlaying = false
        activeSequenceId = UUID.randomUUID().toString()
        activeOnComplete = null
        activeOnError = null
        pendingStartAction = null
        chunks = emptyList()
        currentIndex = 0
        runCatching { tts?.stop() }
        _state.value = _state.value.copy(
            isSpeaking = false,
            isPaused = false,
            currentChunkIndex = 0,
            totalChunks = 0
        )
    }

    fun splitIntoSpeechChunks(text: String): List<String> {
        val sentences = text.split(Regex("(?<=[.!?…])\\s+"))
        val result = mutableListOf<String>()
        val buffer = StringBuilder()

        for (sentence in sentences) {
            val trimmed = sentence.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.length > MAX_CHUNK_LEN) {
                if (buffer.isNotEmpty()) {
                    result.add(buffer.toString().trim())
                    buffer.setLength(0)
                }
                val words = trimmed.split(" ")
                val wordBuf = StringBuilder()
                for (w in words) {
                    if (wordBuf.length + w.length + 1 > MAX_CHUNK_LEN && wordBuf.isNotEmpty()) {
                        result.add(wordBuf.toString().trim())
                        wordBuf.setLength(0)
                    }
                    if (wordBuf.isNotEmpty()) wordBuf.append(' ')
                    wordBuf.append(w)
                }
                if (wordBuf.isNotEmpty()) result.add(wordBuf.toString().trim())
            } else {
                if (buffer.length + trimmed.length + 1 > MAX_CHUNK_LEN && buffer.isNotEmpty()) {
                    result.add(buffer.toString().trim())
                    buffer.setLength(0)
                }
                if (buffer.isNotEmpty()) buffer.append(' ')
                buffer.append(trimmed)
            }
        }
        if (buffer.isNotEmpty()) {
            result.add(buffer.toString().trim())
        }
        return result
    }
}
