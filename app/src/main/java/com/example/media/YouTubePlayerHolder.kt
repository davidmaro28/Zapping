package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import com.example.data.model.FeedArticle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class YouTubePlaybackState(
    val activeArticle: FeedArticle? = null,
    val videoId: String? = null,
    val hasActiveSession: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isMuted: Boolean = false,
    val isFullscreenRequested: Boolean = false,
    val isAudioOnly: Boolean = false,
    val isFallbackWebMode: Boolean = false,
    val currentTimeSec: Float = 0f,
    val durationSec: Float = 0f,
    val errorMessage: String? = null,
    val customFullscreenView: View? = null
)

/**
 * Persistent YouTube player mirroring [WebTvPlayerHolder] so the exact same video session
 * survives tab switches (in-app floating mini-popup), landscape/fullscreen rotation,
 * Picture-in-Picture, and locked-screen background playback.
 *
 * Uses the official YouTube IFrame Player API inside a [BackgroundFriendlyWebView] with a
 * visibilityState shim so audio/video playback does not pause when locking the screen,
 * and falls back gracefully to the mobile watch page if a video disables embedding.
 */
object YouTubePlayerHolder {

    private const val TAG = "YouTubePlayerHolder"
    private val VIDEO_ID_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")

    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: BackgroundFriendlyWebView? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var appContextRef: Context? = null
    private var suppressOwnNotification: Boolean = false
    private var endedDispatchedForId: String? = null

    private val _state = MutableStateFlow(YouTubePlaybackState())
    val state: StateFlow<YouTubePlaybackState> = _state.asStateFlow()

    var onVideoEndedListener: (() -> Unit)? = null
    var onVideoErrorListener: ((String) -> Unit)? = null

    fun extractVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val patterns = listOf(
            Regex("[?&]v=([a-zA-Z0-9_-]{11})"),
            Regex("youtu\\.be/([a-zA-Z0-9_-]{11})"),
            Regex("youtube\\.com/embed/([a-zA-Z0-9_-]{11})"),
            Regex("youtube\\.com/shorts/([a-zA-Z0-9_-]{11})"),
            Regex("youtube\\.com/live/([a-zA-Z0-9_-]{11})")
        )
        for (p in patterns) {
            val match = p.find(url)?.groupValues?.getOrNull(1)
            if (match != null && VIDEO_ID_REGEX.matches(match)) {
                return match
            }
        }
        return null
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun ensureWebView(context: Context): BackgroundFriendlyWebView {
        val appContext = context.applicationContext
        appContextRef = appContext
        webView?.let { return it }

        return BackgroundFriendlyWebView(appContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = userAgentString.replace("; wv", "")
            }

            addJavascriptInterface(YouTubeJsBridge(), "ZappingYtBridge")

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val scheme = request?.url?.scheme?.lowercase()
                    return scheme != "http" && scheme != "https"
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (_state.value.isFallbackWebMode) {
                        injectBackgroundVisibilityShim(view)
                        if (_state.value.isMuted) applyMuteJs(true)
                        _state.value = _state.value.copy(isBuffering = false, isPlaying = true)
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view == null) {
                        callback?.onCustomViewHidden()
                        return
                    }
                    customViewCallback = callback
                    _state.value = _state.value.copy(customFullscreenView = view)
                }

                override fun onHideCustomView() {
                    customViewCallback = null
                    _state.value = _state.value.copy(customFullscreenView = null)
                }
            }

            webView = this
        }
    }

    fun playArticle(
        context: Context,
        article: FeedArticle,
        audioOnly: Boolean = false,
        managedByPlaylist: Boolean = false
    ) {
        val appContext = context.applicationContext
        appContextRef = appContext
        suppressOwnNotification = managedByPlaylist

        if (!managedByPlaylist) {
            FeedPlaylistController.stop(appContext, stopYouTube = false)
            PlaybackControllerHolder.pauseForTv()
            TvPlaybackHolder.stopAndClose()
            WebTvPlayerHolder.stopAndClose(appContext)
            NewsSpeechEngine.stop()
        }

        val videoId = extractVideoId(article.link)
        if (videoId == null) {
            Log.w(TAG, "Invalid YouTube URL: ${article.link}")
            val err = "No se pudo extraer el vídeo de YouTube."
            _state.value = YouTubePlaybackState(
                activeArticle = article,
                hasActiveSession = true,
                isAudioOnly = audioOnly,
                errorMessage = err
            )
            onVideoErrorListener?.invoke(err)
            return
        }

        val current = _state.value
        val wv = ensureWebView(appContext)
        wv.keepAliveInBackground = true
        wv.resumeTimers()

        if (current.hasActiveSession && current.videoId == videoId && current.errorMessage == null) {
            _state.value = current.copy(isAudioOnly = audioOnly)
            if (!current.isPlaying) {
                play()
            }
            if (!suppressOwnNotification) {
                YouTubeKeepAliveService.start(appContext, article.title, article.sourceName, isPlaying = true, isMuted = current.isMuted)
            }
            return
        }

        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        endedDispatchedForId = null

        _state.value = YouTubePlaybackState(
            activeArticle = article,
            videoId = videoId,
            hasActiveSession = true,
            isPlaying = false,
            isBuffering = true,
            isMuted = current.isMuted,
            isFullscreenRequested = if (audioOnly) false else current.isFullscreenRequested,
            isAudioOnly = audioOnly,
            isFallbackWebMode = false,
            errorMessage = null
        )

        val html = buildIFrameHtml(videoId = videoId, startMuted = current.isMuted)
        wv.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null)

        if (!suppressOwnNotification) {
            YouTubeKeepAliveService.start(appContext, article.title, article.sourceName, isPlaying = true, isMuted = current.isMuted)
        }
    }

    fun attachTo(context: Context, container: FrameLayout) {
        val customView = _state.value.customFullscreenView
        val target: View = customView ?: ensureWebView(context).also { wv ->
            wv.keepAliveInBackground = _state.value.hasActiveSession
        }
        val previousParent = target.parent as? ViewGroup
        if (previousParent !== container) {
            previousParent?.removeView(target)
            container.removeAllViews()
            container.addView(
                target,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
    }

    fun detachFrom(container: FrameLayout) {
        val wv = webView
        if (wv != null && wv.parent === container) {
            container.removeView(wv)
        }
        val customView = _state.value.customFullscreenView
        if (customView != null && customView.parent === container) {
            container.removeView(customView)
        }
    }

    fun play() {
        val wv = webView ?: return
        wv.resumeTimers()
        if (_state.value.isFallbackWebMode) {
            wv.evaluateJavascript("document.querySelectorAll('video').forEach(function(v){v.play();});", null)
        } else {
            wv.evaluateJavascript("if (window.ytPlayer && ytPlayer.playVideo) ytPlayer.playVideo();", null)
        }
        _state.value = _state.value.copy(isPlaying = true)
        syncNotification()
    }

    fun pause() {
        val wv = webView ?: return
        if (_state.value.isFallbackWebMode) {
            wv.evaluateJavascript("document.querySelectorAll('video').forEach(function(v){v.pause();});", null)
        } else {
            wv.evaluateJavascript("if (window.ytPlayer && ytPlayer.pauseVideo) ytPlayer.pauseVideo();", null)
        }
        _state.value = _state.value.copy(isPlaying = false)
        syncNotification()
    }

    fun togglePlayPause() {
        if (_state.value.isPlaying) pause() else play()
    }

    fun toggleMute() {
        val next = !_state.value.isMuted
        _state.value = _state.value.copy(isMuted = next)
        applyMuteJs(next)
        syncNotification()
    }

    fun setAudioOnly(audioOnly: Boolean) {
        _state.value = _state.value.copy(
            isAudioOnly = audioOnly,
            isFullscreenRequested = if (audioOnly) false else _state.value.isFullscreenRequested
        )
    }

    fun setFullscreenRequested(requested: Boolean) {
        _state.value = _state.value.copy(isFullscreenRequested = requested)
    }

    fun reload() {
        val article = _state.value.activeArticle ?: return
        val ctx = appContextRef ?: return
        val vid = _state.value.videoId ?: return
        endedDispatchedForId = null
        _state.value = _state.value.copy(isBuffering = true, errorMessage = null, isFallbackWebMode = false)
        val html = buildIFrameHtml(vid, _state.value.isMuted)
        ensureWebView(ctx).loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null)
        if (!suppressOwnNotification) {
            YouTubeKeepAliveService.start(ctx, article.title, article.sourceName, isPlaying = true, isMuted = _state.value.isMuted)
        }
    }

    fun openFallbackMobilePage() {
        val vid = _state.value.videoId ?: return
        if (!VIDEO_ID_REGEX.matches(vid)) return
        val wv = webView ?: return
        _state.value = _state.value.copy(isFallbackWebMode = true, isBuffering = true, errorMessage = null)
        wv.loadUrl("https://m.youtube.com/watch?v=$vid&autoplay=1")
    }

    fun stopAndClose(context: Context? = null) {
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        endedDispatchedForId = null
        suppressOwnNotification = false
        webView?.apply {
            keepAliveInBackground = false
            stopLoading()
            (parent as? ViewGroup)?.removeView(this)
            loadUrl("about:blank")
        }
        _state.value = YouTubePlaybackState(isMuted = _state.value.isMuted)
        val ctx = context?.applicationContext ?: appContextRef
        if (ctx != null) {
            YouTubeKeepAliveService.stop(ctx)
        }
    }

    fun release(context: Context? = null) {
        stopAndClose(context)
        webView?.destroy()
        webView = null
    }

    fun setNotificationSuppressed(suppressed: Boolean) {
        suppressOwnNotification = suppressed
        val ctx = appContextRef
        if (suppressed && ctx != null) {
            YouTubeKeepAliveService.stop(ctx)
        }
    }

    private fun syncNotification() {
        if (suppressOwnNotification) return
        val ctx = appContextRef ?: return
        val s = _state.value
        val article = s.activeArticle ?: return
        if (s.hasActiveSession) {
            YouTubeKeepAliveService.start(ctx, article.title, article.sourceName, s.isPlaying, s.isMuted)
        }
    }

    private fun applyMuteJs(muted: Boolean) {
        val wv = webView ?: return
        if (_state.value.isFallbackWebMode) {
            wv.evaluateJavascript(
                "document.querySelectorAll('video, audio').forEach(function(m){ try { m.muted = $muted; } catch(e){} });",
                null
            )
        } else {
            val cmd = if (muted) "mute()" else "unMute()"
            wv.evaluateJavascript("if (window.ytPlayer && ytPlayer.mute) ytPlayer.$cmd;", null)
        }
    }

    private fun injectBackgroundVisibilityShim(wv: WebView?) {
        val js = """
            (function(){
              try {
                Object.defineProperty(document, 'hidden', { get: function(){ return false; }, configurable: true });
                Object.defineProperty(document, 'visibilityState', { get: function(){ return 'visible'; }, configurable: true });
                document.addEventListener('visibilitychange', function(e){ e.stopImmediatePropagation(); }, true);
                document.addEventListener('webkitvisibilitychange', function(e){ e.stopImmediatePropagation(); }, true);
              } catch(e){}
            })();
        """.trimIndent()
        wv?.evaluateJavascript(js, null)
    }

    private fun buildIFrameHtml(videoId: String, startMuted: Boolean): String {
        require(VIDEO_ID_REGEX.matches(videoId)) { "Invalid videoId" }
        val muteVal = if (startMuted) 1 else 0
        return """
            <!DOCTYPE html>
            <html lang="es">
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
              <style>
                * { margin:0; padding:0; box-sizing:border-box; }
                html, body { width:100%; height:100%; background:#000; overflow:hidden; }
                #player { width:100%; height:100%; border:0; }
              </style>
              <script>
                // Prevent YouTube player JS from pausing when phone screen locks or app enters background.
                try {
                  Object.defineProperty(document, 'hidden', { get: function(){ return false; }, configurable: true });
                  Object.defineProperty(document, 'visibilityState', { get: function(){ return 'visible'; }, configurable: true });
                  document.addEventListener('visibilitychange', function(e){ e.stopImmediatePropagation(); }, true);
                  document.addEventListener('webkitvisibilitychange', function(e){ e.stopImmediatePropagation(); }, true);
                } catch(e) {}
              </script>
            </head>
            <body>
              <div id="player"></div>
              <script src="https://www.youtube.com/iframe_api"></script>
              <script>
                var ytPlayer = null;
                var progressTimer = null;
                function onYouTubeIframeAPIReady() {
                  ytPlayer = new YT.Player('player', {
                    width: '100%',
                    height: '100%',
                    videoId: '$videoId',
                    playerVars: {
                      autoplay: 1,
                      playsinline: 1,
                      rel: 0,
                      modestbranding: 1,
                      enablejsapi: 1,
                      mute: $muteVal,
                      origin: 'https://www.youtube.com'
                    },
                    events: {
                      onReady: function(e) {
                        try {
                          if ($muteVal === 1) e.target.mute();
                          e.target.playVideo();
                          ZappingYtBridge.onReady();
                        } catch(err) {}
                        if (progressTimer) clearInterval(progressTimer);
                        progressTimer = setInterval(function() {
                          try {
                            if (ytPlayer && ytPlayer.getCurrentTime && ytPlayer.getDuration) {
                              ZappingYtBridge.onProgress(ytPlayer.getCurrentTime() || 0, ytPlayer.getDuration() || 0);
                            }
                          } catch(err) {}
                        }, 1000);
                      },
                      onStateChange: function(e) {
                        try { ZappingYtBridge.onStateChange(e.data); } catch(err) {}
                      },
                      onError: function(e) {
                        try { ZappingYtBridge.onError(e.data); } catch(err) {}
                      }
                    }
                  });
                }
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private class YouTubeJsBridge {
        @JavascriptInterface
        fun onReady() {
            mainHandler.post {
                _state.value = _state.value.copy(isBuffering = false, errorMessage = null)
            }
        }

        @JavascriptInterface
        fun onStateChange(stateCode: Int) {
            mainHandler.post {
                // YT.PlayerState: -1 unstarted, 0 ended, 1 playing, 2 paused, 3 buffering, 5 cued
                when (stateCode) {
                    1 -> {
                        _state.value = _state.value.copy(isPlaying = true, isBuffering = false, errorMessage = null)
                        syncNotification()
                    }
                    2 -> {
                        _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
                        syncNotification()
                    }
                    3 -> {
                        _state.value = _state.value.copy(isBuffering = true)
                    }
                    0 -> {
                        _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
                        val vid = _state.value.videoId
                        if (vid != null && endedDispatchedForId != vid) {
                            endedDispatchedForId = vid
                            onVideoEndedListener?.invoke()
                        }
                    }
                }
            }
        }

        @JavascriptInterface
        fun onError(errorCode: Int) {
            mainHandler.post {
                Log.w(TAG, "YouTube IFrame error code=$errorCode")
                // 101 & 150 mean the uploader disabled embedded playback.
                if ((errorCode == 101 || errorCode == 150) && !_state.value.isFallbackWebMode) {
                    if (suppressOwnNotification) {
                        // In continuous audio playlist mode, report error so the queue skips smoothly.
                        val msg = "Este vídeo no permite reproducción integrada."
                        _state.value = _state.value.copy(isPlaying = false, isBuffering = false, errorMessage = msg)
                        onVideoErrorListener?.invoke(msg)
                    } else {
                        // In interactive player mode, fall back seamlessly to YouTube mobile web page.
                        openFallbackMobilePage()
                    }
                } else {
                    val msg = "No se pudo reproducir este vídeo (código $errorCode)."
                    _state.value = _state.value.copy(isPlaying = false, isBuffering = false, errorMessage = msg)
                    onVideoErrorListener?.invoke(msg)
                }
            }
        }

        @JavascriptInterface
        fun onProgress(currentSec: Float, durationSec: Float) {
            mainHandler.post {
                if (durationSec > 0f) {
                    _state.value = _state.value.copy(
                        currentTimeSec = currentSec.coerceAtLeast(0f),
                        durationSec = durationSec
                    )
                }
            }
        }
    }
}
