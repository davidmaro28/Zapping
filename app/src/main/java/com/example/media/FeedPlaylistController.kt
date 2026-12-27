package com.example.media

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.local.LocalUserDataStore
import com.example.data.model.FeedArticle
import com.example.data.model.FeedSourceKind
import com.example.data.network.ArticleTextExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class FeedPlaylistScope { ALL, FAVORITES }

enum class FeedPlayPhase {
    IDLE,
    INTRODUCING,
    LOADING_TEXT,
    READING_ARTICLE,
    PLAYING_YOUTUBE,
    PAUSED,
    ERROR_SKIPPING
}

data class FeedPlaylistState(
    val isActive: Boolean = false,
    val isPlaylistMode: Boolean = false,
    val scope: FeedPlaylistScope = FeedPlaylistScope.ALL,
    val audioOnly: Boolean = false,
    val queue: List<FeedArticle> = emptyList(),
    val currentIndex: Int = -1,
    val phase: FeedPlayPhase = FeedPlayPhase.IDLE,
    val isPlaying: Boolean = false,
    val speechRate: Float = 1.0f,
    val statusMessage: String? = null
) {
    val currentItem: FeedArticle?
        get() = queue.getOrNull(currentIndex)

    val hasNext: Boolean
        get() = queue.isNotEmpty() && currentIndex < queue.lastIndex

    val hasPrevious: Boolean
        get() = queue.isNotEmpty() && currentIndex > 0
}

/**
 * Coordinates continuous playlist-style playback of the Press & YouTube feed (as well as
 * single-article listening). Every item begins with a short spoken announcement of the outlet
 * and title, followed by either full-article TextToSpeech reading or the in-app YouTube player.
 * When [audioOnly] is enabled (such as in Android Auto), YouTube plays audio-only without video.
 */
object FeedPlaylistController {

    private const val TAG = "FeedPlaylistController"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var appContextRef: Context? = null
    private var activeJob: Job? = null
    private var pausedFromPhase: FeedPlayPhase = FeedPlayPhase.IDLE
    private var currentArticleText: String? = null

    private val _state = MutableStateFlow(FeedPlaylistState())
    val state: StateFlow<FeedPlaylistState> = _state.asStateFlow()

    // Cached feed articles pushed from PressViewModel / UI so Android Auto can browse & play instantly.
    private val _cachedArticles = MutableStateFlow<List<FeedArticle>>(emptyList())
    val cachedArticles: StateFlow<List<FeedArticle>> = _cachedArticles.asStateFlow()

    var onPlaylistStateChangedForAuto: (() -> Unit)? = null

    init {
        YouTubePlayerHolder.onVideoEndedListener = {
            if (_state.value.isActive && _state.value.currentItem?.sourceKind == FeedSourceKind.YOUTUBE) {
                markCurrentRead()
                if (_state.value.isPlaylistMode && _state.value.hasNext) {
                    playAtIndex(_state.value.currentIndex + 1)
                } else {
                    appContextRef?.let { stop(it, stopYouTube = false) }
                }
            }
        }
        YouTubePlayerHolder.onVideoErrorListener = { msg ->
            if (_state.value.isActive && _state.value.currentItem?.sourceKind == FeedSourceKind.YOUTUBE) {
                if (_state.value.isPlaylistMode && _state.value.hasNext) {
                    Log.w(TAG, "Skipping YouTube item after error: $msg")
                    _state.value = _state.value.copy(
                        phase = FeedPlayPhase.ERROR_SKIPPING,
                        statusMessage = "Saltando vídeo no disponible…"
                    )
                    notifyAuto()
                    activeJob?.cancel()
                    activeJob = scope.launch {
                        delay(1800L)
                        if (_state.value.isActive && _state.value.hasNext) {
                            playAtIndex(_state.value.currentIndex + 1)
                        }
                    }
                } else {
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        statusMessage = msg
                    )
                    notifyAuto()
                }
            }
        }
    }

    fun updateCachedArticles(articles: List<FeedArticle>) {
        if (articles.isNotEmpty()) {
            _cachedArticles.value = articles
        }
    }

    fun startPlaylist(
        context: Context,
        items: List<FeedArticle>,
        playlistScope: FeedPlaylistScope,
        audioOnly: Boolean = false,
        startIndex: Int = 0
    ) {
        if (items.isEmpty()) return
        val appContext = context.applicationContext
        appContextRef = appContext

        // Stop competing playback engines so only one audio source is heard.
        PlaybackControllerHolder.pauseForTv()
        TvPlaybackHolder.stopAndClose()
        WebTvPlayerHolder.stopAndClose(appContext)
        YouTubePlayerHolder.setNotificationSuppressed(true)

        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        _state.value = FeedPlaylistState(
            isActive = true,
            isPlaylistMode = true,
            scope = playlistScope,
            audioOnly = audioOnly,
            queue = items,
            currentIndex = safeIndex,
            phase = FeedPlayPhase.INTRODUCING,
            isPlaying = true,
            speechRate = NewsSpeechEngine.state.value.speechRate,
            statusMessage = null
        )
        playAtIndex(safeIndex)
    }

    fun playSingleArticle(
        context: Context,
        article: FeedArticle,
        audioOnly: Boolean = true
    ) {
        val appContext = context.applicationContext
        appContextRef = appContext

        val current = _state.value
        if (current.isActive && !current.isPlaylistMode && current.currentItem?.idHash == article.idHash) {
            togglePlayPause(appContext)
            return
        }

        PlaybackControllerHolder.pauseForTv()
        TvPlaybackHolder.stopAndClose()
        WebTvPlayerHolder.stopAndClose(appContext)
        YouTubePlayerHolder.stopAndClose(appContext)
        YouTubePlayerHolder.setNotificationSuppressed(true)

        _state.value = FeedPlaylistState(
            isActive = true,
            isPlaylistMode = false,
            scope = FeedPlaylistScope.ALL,
            audioOnly = audioOnly,
            queue = listOf(article),
            currentIndex = 0,
            phase = FeedPlayPhase.INTRODUCING,
            isPlaying = true,
            speechRate = NewsSpeechEngine.state.value.speechRate,
            statusMessage = null
        )
        playAtIndex(0)
    }

    fun jumpToIndex(index: Int) {
        val current = _state.value
        if (!current.isActive || index !in current.queue.indices) return
        playAtIndex(index)
    }

    fun skipNext() {
        val current = _state.value
        if (!current.isActive || !current.hasNext) return
        playAtIndex(current.currentIndex + 1)
    }

    fun skipPrevious() {
        val current = _state.value
        if (!current.isActive) return
        if (current.hasPrevious) {
            playAtIndex(current.currentIndex - 1)
        } else {
            playAtIndex(0)
        }
    }

    fun togglePlayPause(context: Context? = null) {
        val ctx = context?.applicationContext ?: appContextRef ?: return
        val s = _state.value
        if (!s.isActive) return
        if (s.isPlaying) {
            pause(ctx)
        } else {
            resume(ctx)
        }
    }

    fun pause(context: Context? = null) {
        val ctx = context?.applicationContext ?: appContextRef
        val s = _state.value
        if (!s.isActive || !s.isPlaying) return
        pausedFromPhase = s.phase
        if (s.phase == FeedPlayPhase.PLAYING_YOUTUBE) {
            YouTubePlayerHolder.pause()
        } else {
            NewsSpeechEngine.pause()
        }
        _state.value = s.copy(phase = FeedPlayPhase.PAUSED, isPlaying = false)
        if (ctx != null) syncNotification(ctx)
        notifyAuto()
    }

    fun resume(context: Context? = null) {
        val ctx = context?.applicationContext ?: appContextRef ?: return
        val s = _state.value
        if (!s.isActive || s.isPlaying) return
        val targetPhase = if (pausedFromPhase == FeedPlayPhase.IDLE || pausedFromPhase == FeedPlayPhase.PAUSED) {
            if (s.currentItem?.sourceKind == FeedSourceKind.YOUTUBE) FeedPlayPhase.PLAYING_YOUTUBE
            else FeedPlayPhase.READING_ARTICLE
        } else pausedFromPhase

        _state.value = s.copy(phase = targetPhase, isPlaying = true)
        if (targetPhase == FeedPlayPhase.PLAYING_YOUTUBE) {
            YouTubePlayerHolder.play()
        } else if (NewsSpeechEngine.state.value.isPaused) {
            NewsSpeechEngine.resume(ctx)
        } else {
            playAtIndex(s.currentIndex)
            return
        }
        syncNotification(ctx)
        notifyAuto()
    }

    fun setAudioOnly(audioOnly: Boolean) {
        val s = _state.value
        _state.value = s.copy(audioOnly = audioOnly)
        if (s.currentItem?.sourceKind == FeedSourceKind.YOUTUBE) {
            YouTubePlayerHolder.setAudioOnly(audioOnly)
        }
        notifyAuto()
    }

    fun setSpeechRate(rate: Float) {
        val bounded = rate.coerceIn(0.75f, 2.0f)
        NewsSpeechEngine.setSpeechRate(bounded)
        _state.value = _state.value.copy(speechRate = bounded)
    }

    fun stop(context: Context? = null, stopYouTube: Boolean = true) {
        activeJob?.cancel()
        activeJob = null
        currentArticleText = null
        NewsSpeechEngine.stop()
        YouTubePlayerHolder.setNotificationSuppressed(false)
        if (stopYouTube) {
            YouTubePlayerHolder.stopAndClose(context ?: appContextRef)
        }
        pausedFromPhase = FeedPlayPhase.IDLE
        _state.value = FeedPlaylistState(speechRate = NewsSpeechEngine.state.value.speechRate)
        val ctx = context?.applicationContext ?: appContextRef
        if (ctx != null) {
            FeedPlaybackKeepAliveService.stop(ctx)
        }
        notifyAuto()
    }

    private fun playAtIndex(index: Int) {
        val ctx = appContextRef ?: return
        val s = _state.value
        val item = s.queue.getOrNull(index) ?: return

        activeJob?.cancel()
        NewsSpeechEngine.stop()
        currentArticleText = null

        // Stop previous YouTube playback cleanly when switching to a newspaper item.
        if (item.sourceKind == FeedSourceKind.NEWSPAPER) {
            YouTubePlayerHolder.stopAndClose(ctx)
            YouTubePlayerHolder.setNotificationSuppressed(true)
        }

        _state.value = s.copy(
            currentIndex = index,
            phase = FeedPlayPhase.INTRODUCING,
            isPlaying = true,
            statusMessage = null
        )
        syncNotification(ctx)
        notifyAuto()

        val introPrefix = if (item.sourceKind == FeedSourceKind.YOUTUBE) "Vídeo de" else "Noticia de"
        val introText = "$introPrefix ${item.sourceName}. ${item.title}."

        // Pre-fetch article body concurrently while TTS announces the source & title.
        var prefetchedBodyJob: Job? = null
        if (item.sourceKind == FeedSourceKind.NEWSPAPER) {
            prefetchedBodyJob = scope.launch {
                currentArticleText = ArticleTextExtractor.extractReadableText(item.link, item.summary)
            }
        }

        NewsSpeechEngine.speak(
            context = ctx,
            text = introText,
            onComplete = {
                mainHandler.post {
                    if (!_state.value.isActive || _state.value.currentIndex != index) return@post
                    if (item.sourceKind == FeedSourceKind.YOUTUBE) {
                        startYouTubeSegment(ctx, item, _state.value.audioOnly)
                    } else {
                        startNewspaperBodySegment(ctx, item, index, prefetchedBodyJob)
                    }
                }
            },
            onError = {
                mainHandler.post {
                    if (!_state.value.isActive || _state.value.currentIndex != index) return@post
                    if (item.sourceKind == FeedSourceKind.YOUTUBE) {
                        startYouTubeSegment(ctx, item, _state.value.audioOnly)
                    } else {
                        startNewspaperBodySegment(ctx, item, index, prefetchedBodyJob)
                    }
                }
            }
        )
    }

    private fun startYouTubeSegment(ctx: Context, item: FeedArticle, audioOnly: Boolean) {
        _state.value = _state.value.copy(
            phase = FeedPlayPhase.PLAYING_YOUTUBE,
            isPlaying = true,
            statusMessage = if (audioOnly) "YouTube (solo audio)" else "Reproduciendo vídeo"
        )
        YouTubePlayerHolder.setNotificationSuppressed(true)
        YouTubePlayerHolder.playArticle(
            context = ctx,
            article = item,
            audioOnly = audioOnly,
            managedByPlaylist = true
        )
        syncNotification(ctx)
        notifyAuto()
    }

    private fun startNewspaperBodySegment(
        ctx: Context,
        item: FeedArticle,
        index: Int,
        prefetchJob: Job?
    ) {
        activeJob = scope.launch {
            _state.value = _state.value.copy(phase = FeedPlayPhase.LOADING_TEXT)
            notifyAuto()
            prefetchJob?.join()
            if (!_state.value.isActive || _state.value.currentIndex != index) return@launch

            val body = currentArticleText?.takeIf { it.isNotBlank() }
                ?: item.summary.takeIf { it.isNotBlank() }
                ?: "No hay texto adicional disponible para esta noticia."

            _state.value = _state.value.copy(
                phase = FeedPlayPhase.READING_ARTICLE,
                isPlaying = true,
                statusMessage = null
            )
            syncNotification(ctx)
            notifyAuto()

            NewsSpeechEngine.speak(
                context = ctx,
                text = body,
                onComplete = {
                    mainHandler.post {
                        if (!_state.value.isActive || _state.value.currentIndex != index) return@post
                        markCurrentRead()
                        if (_state.value.isPlaylistMode && _state.value.hasNext) {
                            playAtIndex(index + 1)
                        } else {
                            stop(ctx)
                        }
                    }
                },
                onError = { err ->
                    mainHandler.post {
                        if (!_state.value.isActive || _state.value.currentIndex != index) return@post
                        if (_state.value.isPlaylistMode && _state.value.hasNext) {
                            playAtIndex(index + 1)
                        } else {
                            _state.value = _state.value.copy(isPlaying = false, statusMessage = err)
                            notifyAuto()
                        }
                    }
                }
            )
        }
    }

    private fun markCurrentRead() {
        val ctx = appContextRef ?: return
        val item = _state.value.currentItem ?: return
        runCatching {
            LocalUserDataStore.getInstance(ctx).markArticleRead(item.idHash)
        }
    }

    private fun syncNotification(ctx: Context) {
        val s = _state.value
        val item = s.currentItem ?: return
        val subtitle = when (s.phase) {
            FeedPlayPhase.INTRODUCING -> "${item.sourceName} · Presentando…"
            FeedPlayPhase.LOADING_TEXT -> "${item.sourceName} · Preparando artículo…"
            FeedPlayPhase.READING_ARTICLE -> "${item.sourceName} · Leyendo noticia"
            FeedPlayPhase.PLAYING_YOUTUBE -> "${item.sourceName} · YouTube${if (s.audioOnly) " (solo audio)" else ""}"
            FeedPlayPhase.PAUSED -> "${item.sourceName} · En pausa"
            FeedPlayPhase.ERROR_SKIPPING -> "Saltando…"
            FeedPlayPhase.IDLE -> item.sourceName
        }
        val counter = if (s.isPlaylistMode && s.queue.size > 1) {
            " (${s.currentIndex + 1}/${s.queue.size})"
        } else ""
        FeedPlaybackKeepAliveService.start(
            context = ctx,
            title = item.title,
            subtitle = "$subtitle$counter",
            isPlaying = s.isPlaying,
            showSkipActions = s.isPlaylistMode && s.queue.size > 1
        )
    }

    private fun notifyAuto() {
        onPlaylistStateChangedForAuto?.invoke()
    }
}
