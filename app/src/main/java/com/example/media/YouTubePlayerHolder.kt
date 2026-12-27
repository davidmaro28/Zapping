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
    val isFallbackVideoFocused: Boolean = false,
    val hasFallbackVideoDetected: Boolean = false,
    val fallbackUrl: String? = null,
    val currentTimeSec: Float = 0f,
    val durationSec: Float = 0f,
    val errorMessage: String? = null,
    val customFullscreenView: View? = null
)

/**
 * Persistent YouTube player mirroring [WebTvPlayerHolder] so the exact same video session
 * survives tab switches (in-app floating mini-popup), audio-only background listening,
 * landscape/fullscreen rotation, Picture-in-Picture, and locked-screen playback.
 *
 * Uses the YouTube privacy-enhanced embed (`youtube-nocookie.com`) loaded with the app's
 * package-name HTTPS origin and explicit `strict-origin-when-cross-origin` referrer policy
 * so YouTube accepts the embed (avoiding error codes 152/153), and automatically falls back
 * to the mobile watch page with video-focus CSS when an uploader disables embedding.
 */
object YouTubePlayerHolder {

    private const val TAG = "YouTubePlayerHolder"
    private val VIDEO_ID_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")
    private val CONSENT_OR_LOGIN_HINTS = listOf(
        "consent.youtube",
        "consent.google",
        "accounts.google",
        "/signin",
        "/login",
        "/ServiceLogin"
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: BackgroundFriendlyWebView? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var appContextRef: Context? = null
    private var suppressOwnNotification: Boolean = false
    private var endedDispatchedForId: String? = null
    private var fallbackProbeRunnable: Runnable? = null
    private var userManuallyExitedFallbackFocus: Boolean = false
    private var userPausedFallback: Boolean = false
    private var lastAppliedFallbackFocus: Boolean = false

    private val _state = MutableStateFlow(YouTubePlaybackState())
    val state: StateFlow<YouTubePlaybackState> = _state.asStateFlow()

    var onVideoEndedListener: (() -> Unit)? = null
    var onVideoErrorListener: ((String) -> Unit)? = null

    private fun appOrigin(context: Context): String = "https://${context.packageName}"

    private fun isConsentOrLoginUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return CONSENT_OR_LOGIN_HINTS.any { lower.contains(it) }
    }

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
                @Suppress("DEPRECATION")
                databaseEnabled = true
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

                override fun onPageStarted(
                    view: WebView?,
                    url: String?,
                    favicon: android.graphics.Bitmap?
                ) {
                    super.onPageStarted(view, url, favicon)
                    if (_state.value.isFallbackWebMode) {
                        val isAuthPage = isConsentOrLoginUrl(url)
                        _state.value = _state.value.copy(
                            isBuffering = true,
                            fallbackUrl = url,
                            hasFallbackVideoDetected = false,
                            isFallbackVideoFocused = if (isAuthPage) false else _state.value.isFallbackVideoFocused
                        )
                        if (isAuthPage) {
                            lastAppliedFallbackFocus = false
                        }
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    CookieManager.getInstance().flush()
                    if (_state.value.isFallbackWebMode) {
                        _state.value = _state.value.copy(fallbackUrl = url)
                        if (isConsentOrLoginUrl(url)) {
                            applyVideoFocusJs(false)
                            lastAppliedFallbackFocus = false
                            _state.value = _state.value.copy(
                                isBuffering = false,
                                isPlaying = false,
                                isFallbackVideoFocused = false
                            )
                        } else {
                            injectBackgroundVisibilityShim(view)
                            if (_state.value.isMuted) applyMuteJs(true)
                            probeAndBindFallbackVideo()
                            startFallbackProbeLoop()
                        }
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
            _state.value = current.copy(
                isAudioOnly = audioOnly,
                isFullscreenRequested = if (audioOnly) false else current.isFullscreenRequested
            )
            if (!current.isPlaying) {
                play()
            }
            if (!suppressOwnNotification) {
                YouTubeKeepAliveService.start(
                    appContext,
                    article.title,
                    article.sourceName,
                    isPlaying = true,
                    isMuted = current.isMuted
                )
            }
            return
        }

        stopFallbackProbeLoop()
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        endedDispatchedForId = null
        userManuallyExitedFallbackFocus = false
        userPausedFallback = false
        lastAppliedFallbackFocus = false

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
            isFallbackVideoFocused = false,
            hasFallbackVideoDetected = false,
            fallbackUrl = null,
            errorMessage = null
        )

        loadIFrameEmbed(appContext, wv, videoId, current.isMuted)

        if (!suppressOwnNotification) {
            YouTubeKeepAliveService.start(
                appContext,
                article.title,
                article.sourceName,
                isPlaying = true,
                isMuted = current.isMuted
            )
        }
    }

    private fun loadIFrameEmbed(
        context: Context,
        wv: BackgroundFriendlyWebView,
        videoId: String,
        startMuted: Boolean
    ) {
        val origin = appOrigin(context)
        val html = buildIFrameHtml(videoId = videoId, startMuted = startMuted, origin = origin)
        wv.loadDataWithBaseURL(origin, html, "text/html", "UTF-8", origin)
    }

    fun attachTo(context: Context, container: FrameLayout) {
        val customView = _state.value.customFullscreenView
        val target: View = customView ?: ensureWebView(context).also { wv ->
            wv.keepAliveInBackground = _state.value.hasActiveSession
        }
        val previousParent = target.parent as? ViewGroup
        if (previousParent !== container) {
            val wasPlaying = _state.value.isPlaying
            val isFallback = _state.value.isFallbackWebMode
            val isAudioOnly = _state.value.isAudioOnly
            previousParent?.removeView(target)
            container.removeAllViews()
            container.addView(
                target,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            // Keep playback rolling cleanly after reparenting between inline / mini-popup / fullscreen / hidden audio host.
            if (target is BackgroundFriendlyWebView && _state.value.hasActiveSession) {
                target.resumeTimers()
                if (wasPlaying) {
                    mainHandler.postDelayed({
                        if (_state.value.hasActiveSession && _state.value.isPlaying) {
                            if (isFallback) {
                                target.evaluateJavascript(
                                    "document.querySelectorAll('video').forEach(function(v){ if (v.paused) { var p = v.play(); if (p && p.catch) p.catch(function(){}); } });",
                                    null
                                )
                            } else {
                                target.evaluateJavascript(
                                    "if (window.ytPlayer && ytPlayer.getPlayerState && ytPlayer.getPlayerState() !== 1 && ytPlayer.playVideo) ytPlayer.playVideo();",
                                    null
                                )
                            }
                        }
                    }, 120L)
                }
                if (isFallback && !isAudioOnly && _state.value.isFallbackVideoFocused && !isConsentOrLoginUrl(_state.value.fallbackUrl)) {
                    applyVideoFocusJs(true)
                    lastAppliedFallbackFocus = true
                }
            }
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
        userPausedFallback = false
        wv.resumeTimers()
        if (_state.value.isFallbackWebMode) {
            wv.evaluateJavascript(
                "document.querySelectorAll('video').forEach(function(v){ var p = v.play(); if (p && p.catch) p.catch(function(){}); });",
                null
            )
        } else {
            wv.evaluateJavascript("if (window.ytPlayer && ytPlayer.playVideo) ytPlayer.playVideo();", null)
        }
        _state.value = _state.value.copy(isPlaying = true)
        syncNotification()
    }

    fun pause() {
        val wv = webView ?: return
        userPausedFallback = true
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
        val current = _state.value
        _state.value = current.copy(
            isAudioOnly = audioOnly,
            isFullscreenRequested = if (audioOnly) false else current.isFullscreenRequested
        )
        // If leaving audio-only back to video in fallback mode, reapply video focus neatly.
        if (!audioOnly && current.isFallbackWebMode && current.isFallbackVideoFocused && !isConsentOrLoginUrl(current.fallbackUrl)) {
            applyVideoFocusJs(true)
            lastAppliedFallbackFocus = true
        }
        syncNotification()
    }

    fun toggleFallbackVideoFocus() {
        if (!_state.value.isFallbackWebMode) return
        val next = !_state.value.isFallbackVideoFocused
        userManuallyExitedFallbackFocus = !next
        _state.value = _state.value.copy(isFallbackVideoFocused = next)
        applyVideoFocusJs(next)
        lastAppliedFallbackFocus = next
    }

    fun setFullscreenRequested(requested: Boolean) {
        _state.value = _state.value.copy(isFullscreenRequested = requested)
    }

    fun reload() {
        val article = _state.value.activeArticle ?: return
        val ctx = appContextRef ?: return
        val vid = _state.value.videoId ?: return
        stopFallbackProbeLoop()
        endedDispatchedForId = null
        userManuallyExitedFallbackFocus = false
        userPausedFallback = false
        lastAppliedFallbackFocus = false
        _state.value = _state.value.copy(
            isBuffering = true,
            errorMessage = null,
            isFallbackWebMode = false,
            isFallbackVideoFocused = false,
            hasFallbackVideoDetected = false,
            fallbackUrl = null
        )
        loadIFrameEmbed(ctx, ensureWebView(ctx), vid, _state.value.isMuted)
        if (!suppressOwnNotification) {
            YouTubeKeepAliveService.start(
                ctx,
                article.title,
                article.sourceName,
                isPlaying = true,
                isMuted = _state.value.isMuted
            )
        }
    }

    fun openFallbackMobilePage() {
        val vid = _state.value.videoId ?: return
        if (!VIDEO_ID_REGEX.matches(vid)) return
        val ctx = appContextRef ?: return
        val wv = ensureWebView(ctx)
        stopFallbackProbeLoop()
        endedDispatchedForId = null
        userManuallyExitedFallbackFocus = false
        userPausedFallback = false
        lastAppliedFallbackFocus = false
        wv.keepAliveInBackground = true
        wv.resumeTimers()
        val url = "https://m.youtube.com/watch?v=$vid"
        _state.value = _state.value.copy(
            isFallbackWebMode = true,
            isBuffering = true,
            isPlaying = false,
            errorMessage = null,
            isFallbackVideoFocused = false,
            hasFallbackVideoDetected = false,
            fallbackUrl = url
        )
        wv.loadUrl(url, mapOf("Referer" to appOrigin(ctx)))
        startFallbackProbeLoop()
    }

    fun stopAndClose(context: Context? = null) {
        stopFallbackProbeLoop()
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        endedDispatchedForId = null
        userManuallyExitedFallbackFocus = false
        userPausedFallback = false
        lastAppliedFallbackFocus = false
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

    private fun startFallbackProbeLoop() {
        stopFallbackProbeLoop()
        val runnable = object : Runnable {
            override fun run() {
                val s = _state.value
                if (!s.hasActiveSession || !s.isFallbackWebMode) return
                if (!isConsentOrLoginUrl(s.fallbackUrl)) {
                    probeAndBindFallbackVideo()
                }
                mainHandler.postDelayed(this, 2_000L)
            }
        }
        fallbackProbeRunnable = runnable
        mainHandler.postDelayed(runnable, 1_500L)
    }

    private fun stopFallbackProbeLoop() {
        fallbackProbeRunnable?.let { mainHandler.removeCallbacks(it) }
        fallbackProbeRunnable = null
    }

    /**
     * Finds the main mobile YouTube `<video>` element, binds lifecycle events back to Kotlin,
     * applies the background visibility shim, attempts autoplay if the user hasn't paused, and
     * focuses the video cleanly into the 16:9 box / mini-popup once ready.
     */
    private fun probeAndBindFallbackVideo() {
        val wv = webView ?: return
        val shouldTryAutoPlay = !userPausedFallback
        val muted = _state.value.isMuted
        val js = """
            (function(){
              try {
                Object.defineProperty(document, 'hidden', { get: function(){ return false; }, configurable: true });
                Object.defineProperty(document, 'visibilityState', { get: function(){ return 'visible'; }, configurable: true });
              } catch(e){}
              var vids = Array.from(document.querySelectorAll('video'));
              if (!vids.length) return '0';
              vids.sort(function(a, b){
                var ra = a.getBoundingClientRect(), rb = b.getBoundingClientRect();
                return (rb.width * rb.height) - (ra.width * ra.height);
              });
              var v = vids[0];
              if (!v.dataset.zappingYtBound) {
                v.dataset.zappingYtBound = '1';
                v.setAttribute('playsinline', '');
                v.setAttribute('webkit-playsinline', '');
                v.addEventListener('play', function(){
                  try { ZappingYtBridge.onFallbackState(true, v.currentTime || 0, v.duration || 0); } catch(e){}
                });
                v.addEventListener('playing', function(){
                  try { ZappingYtBridge.onFallbackState(true, v.currentTime || 0, v.duration || 0); } catch(e){}
                });
                v.addEventListener('pause', function(){
                  try { ZappingYtBridge.onFallbackState(false, v.currentTime || 0, v.duration || 0); } catch(e){}
                });
                v.addEventListener('ended', function(){
                  try { ZappingYtBridge.onEnded(); } catch(e){}
                });
                v.addEventListener('timeupdate', function(){
                  try { ZappingYtBridge.onProgress(v.currentTime || 0, v.duration || 0); } catch(e){}
                });
              }
              if ($muted) {
                try { v.muted = true; } catch(e){}
              }
              var ready = (v.readyState >= 2) || (!v.paused && v.currentTime > 0);
              if ($shouldTryAutoPlay && v.paused && !v.ended) {
                var p = v.play();
                if (p && p.catch) p.catch(function(){});
              }
              if (!v.paused) {
                try { ZappingYtBridge.onFallbackState(true, v.currentTime || 0, v.duration || 0); } catch(e){}
              }
              return ready ? (!v.paused ? 'PLAYING' : 'READY') : 'FOUND';
            })();
        """.trimIndent()
        wv.evaluateJavascript(js) { result ->
            val current = _state.value
            if (!current.isFallbackWebMode || !current.hasActiveSession) return@evaluateJavascript
            val hasVideo = result?.contains("READY") == true || result?.contains("PLAYING") == true
            val isNowPlaying = result?.contains("PLAYING") == true
            var updated = current
            if (hasVideo != current.hasFallbackVideoDetected) {
                updated = updated.copy(hasFallbackVideoDetected = hasVideo)
            }
            if (hasVideo && updated.isBuffering) {
                updated = updated.copy(isBuffering = false)
            }
            if (isNowPlaying && !updated.isPlaying) {
                updated = updated.copy(isPlaying = true, isBuffering = false)
            }
            val shouldFocus = hasVideo &&
                !userManuallyExitedFallbackFocus &&
                !updated.isAudioOnly &&
                !isConsentOrLoginUrl(updated.fallbackUrl)
            if (shouldFocus && (!updated.isFallbackVideoFocused || !lastAppliedFallbackFocus)) {
                updated = updated.copy(isFallbackVideoFocused = true)
                applyVideoFocusJs(true)
                lastAppliedFallbackFocus = true
            }
            if (updated != current) {
                _state.value = updated
                if (isNowPlaying != current.isPlaying) {
                    syncNotification()
                }
            }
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

    private fun applyVideoFocusJs(enable: Boolean) {
        val wv = webView ?: return
        val js = if (enable) {
            """
            (function(){
              var vids = Array.from(document.querySelectorAll('video'));
              if (!vids.length) return;
              vids.sort(function(a, b){
                var ra = a.getBoundingClientRect(), rb = b.getBoundingClientRect();
                return (rb.width * rb.height) - (ra.width * ra.height);
              });
              var v = vids[0];
              if (!v.dataset.zappingFocused) {
                v.dataset.zappingFocused = '1';
                v.dataset.zappingOrig = v.getAttribute('style') || '';
              }
              v.style.setProperty('position', 'fixed', 'important');
              v.style.setProperty('top', '0', 'important');
              v.style.setProperty('left', '0', 'important');
              v.style.setProperty('width', '100vw', 'important');
              v.style.setProperty('height', '100vh', 'important');
              v.style.setProperty('max-width', 'none', 'important');
              v.style.setProperty('max-height', 'none', 'important');
              v.style.setProperty('object-fit', 'contain', 'important');
              v.style.setProperty('background', '#000', 'important');
              v.style.setProperty('z-index', '2147483647', 'important');
              v.style.setProperty('margin', '0', 'important');
              v.style.setProperty('transform', 'none', 'important');
              var p = v.parentElement;
              while (p && p !== document.documentElement) {
                if (!p.dataset.zappingAnc) {
                  p.dataset.zappingAnc = '1';
                  p.dataset.zappingAncOrig = p.getAttribute('style') || '';
                }
                p.style.setProperty('overflow', 'visible', 'important');
                p.style.setProperty('transform', 'none', 'important');
                p.style.setProperty('filter', 'none', 'important');
                p.style.setProperty('clip-path', 'none', 'important');
                p = p.parentElement;
              }
              try {
                if (!document.documentElement.dataset.zappingBg) {
                  document.documentElement.dataset.zappingBg = document.body.style.overflow || '';
                }
                document.body.style.overflow = 'hidden';
              } catch(e){}
            })();
            """.trimIndent()
        } else {
            """
            (function(){
              document.querySelectorAll('[data-zapping-focused]').forEach(function(v){
                var orig = v.dataset.zappingOrig || '';
                if (orig) v.setAttribute('style', orig); else v.removeAttribute('style');
                delete v.dataset.zappingFocused;
                delete v.dataset.zappingOrig;
              });
              document.querySelectorAll('[data-zapping-anc]').forEach(function(p){
                var orig = p.dataset.zappingAncOrig || '';
                if (orig) p.setAttribute('style', orig); else p.removeAttribute('style');
                delete p.dataset.zappingAnc;
                delete p.dataset.zappingAncOrig;
              });
              try {
                if (document.documentElement.dataset.zappingBg !== undefined) {
                  document.body.style.overflow = document.documentElement.dataset.zappingBg;
                  delete document.documentElement.dataset.zappingBg;
                }
              } catch(e){}
            })();
            """.trimIndent()
        }
        wv.evaluateJavascript(js, null)
    }

    private fun buildIFrameHtml(videoId: String, startMuted: Boolean, origin: String): String {
        require(VIDEO_ID_REGEX.matches(videoId)) { "Invalid videoId" }
        val muteVal = if (startMuted) 1 else 0
        val safeOrigin = origin.replace("'", "")
        val embedSrc =
            "https://www.youtube-nocookie.com/embed/$videoId?enablejsapi=1&autoplay=1&playsinline=1&rel=0&modestbranding=1&mute=$muteVal&origin=$safeOrigin"
        return """
            <!DOCTYPE html>
            <html lang="es">
            <head>
              <meta charset="utf-8">
              <meta name="referrer" content="strict-origin-when-cross-origin">
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
              <style>
                * { margin:0; padding:0; box-sizing:border-box; }
                html, body { width:100%; height:100%; background:#000; overflow:hidden; }
                #player { width:100%; height:100%; border:0; display:block; }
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
              <iframe
                id="player"
                src="$embedSrc"
                referrerpolicy="strict-origin-when-cross-origin"
                allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
                allowfullscreen>
              </iframe>
              <script src="https://www.youtube.com/iframe_api"></script>
              <script>
                var ytPlayer = null;
                var progressTimer = null;
                function onYouTubeIframeAPIReady() {
                  try {
                    ytPlayer = new YT.Player('player', {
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
                  } catch(err) {
                    try { ZappingYtBridge.onError(152); } catch(e2) {}
                  }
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
                        _state.value = _state.value.copy(
                            isPlaying = true,
                            isBuffering = false,
                            errorMessage = null
                        )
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
                        onEnded()
                    }
                }
            }
        }

        @JavascriptInterface
        fun onFallbackState(isPlaying: Boolean, currentSec: Float, durationSec: Float) {
            mainHandler.post {
                val s = _state.value
                if (!s.isFallbackWebMode || !s.hasActiveSession) return@post
                val updated = s.copy(
                    isPlaying = isPlaying,
                    isBuffering = false,
                    errorMessage = null,
                    currentTimeSec = if (durationSec > 0f) currentSec.coerceAtLeast(0f) else s.currentTimeSec,
                    durationSec = if (durationSec > 0f) durationSec else s.durationSec
                )
                if (updated != s) {
                    _state.value = updated
                    if (isPlaying != s.isPlaying) {
                        syncNotification()
                    }
                }
            }
        }

        @JavascriptInterface
        fun onEnded() {
            mainHandler.post {
                _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
                val vid = _state.value.videoId
                if (vid != null && endedDispatchedForId != vid) {
                    endedDispatchedForId = vid
                    onVideoEndedListener?.invoke()
                }
            }
        }

        @JavascriptInterface
        fun onError(errorCode: Int) {
            mainHandler.post {
                Log.w(TAG, "YouTube IFrame error code=$errorCode")
                // 101 & 150 mean embedding disabled; 152 & 153 are embed origin/player config errors.
                val isEmbedBlocked = errorCode == 101 || errorCode == 150 || errorCode == 152 || errorCode == 153
                if (isEmbedBlocked && !_state.value.isFallbackWebMode) {
                    if (suppressOwnNotification) {
                        // In continuous playlist mode, try mobile web fallback for audio-only playback first;
                        // if user hits retry or it fails later, queue can still skip.
                        openFallbackMobilePage()
                    } else {
                        openFallbackMobilePage()
                    }
                } else {
                    val msg = "No se pudo reproducir este vídeo (código $errorCode)."
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = msg
                    )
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
