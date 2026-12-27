package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import com.example.data.model.MediaChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WebTvState(
    val activeChannel: MediaChannel? = null,
    val hasActiveSession: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val isMuted: Boolean = false,
    val isFullscreenRequested: Boolean = false,
    val isVideoFocused: Boolean = false,
    val hasVideoDetected: Boolean = false,
    val canGoBack: Boolean = false,
    val currentUrl: String? = null,
    val customFullscreenView: View? = null
)

/**
 * Custom WebView that keeps Chromium timers/media running when the screen locks or the app
 * enters background while a web-TV session is kept alive by [WebTvKeepAliveService].
 */
class BackgroundFriendlyWebView(context: Context) : WebView(context) {
    @Volatile
    var keepAliveInBackground: Boolean = false

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (keepAliveInBackground && visibility != View.VISIBLE) {
            super.onWindowVisibilityChanged(View.VISIBLE)
        } else {
            super.onWindowVisibilityChanged(visibility)
        }
    }
}

/**
 * Holds a single persistent WebView for official broadcaster players (Atresplayer, Mediaset
 * Infinity, DMAX, DKISS, TEN, Aragón TV) so the exact same live session survives switching
 * between the inline TV card, fullscreen/landscape, in-app floating mini-popup, Android PiP,
 * and locked-screen background playback — with cookies stored strictly locally on device.
 */
object WebTvPlayerHolder {

    private val TRUSTED_DRM_HOSTS = listOf(
        "atresplayer.com",
        "atresmedia.com",
        "mediasetinfinity.es",
        "mitele.es",
        "mediaset.es",
        "marca.com",
        "dmax.com",
        "dkiss.es",
        "tentv.es",
        "aragonplay.es",
        "cartv.es"
    )

    private val LOGIN_URL_HINTS = listOf(
        "/login", "/iniciar", "/registro", "/register", "/signin",
        "/sign-in", "/auth", "/cuenta", "/account", "/sso", "/perfil", "/acceso"
    )

    private var webView: BackgroundFriendlyWebView? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var appContextRef: Context? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastAppliedFocus: Boolean = false
    private var videoProbeRunnable: Runnable? = null

    private val _state = MutableStateFlow(WebTvState())
    val state: StateFlow<WebTvState> = _state.asStateFlow()

    private fun isTrustedBroadcasterOrigin(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val lower = host.lowercase()
        return TRUSTED_DRM_HOSTS.any { lower == it || lower.endsWith(".$it") }
    }

    private fun isLikelyLoginUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return LOGIN_URL_HINTS.any { lower.contains(it) }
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
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = userAgentString.replace("; wv", "")
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val scheme = request?.url?.scheme?.lowercase()
                    return scheme != "http" && scheme != "https"
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    _state.value = _state.value.copy(
                        isLoading = true,
                        currentUrl = url,
                        canGoBack = view?.canGoBack() == true,
                        hasVideoDetected = false
                    )
                    if (isLikelyLoginUrl(url) && _state.value.isVideoFocused) {
                        _state.value = _state.value.copy(isVideoFocused = false)
                        lastAppliedFocus = false
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    CookieManager.getInstance().flush()
                    _state.value = _state.value.copy(
                        isLoading = false,
                        progress = 100,
                        currentUrl = url,
                        canGoBack = view?.canGoBack() == true
                    )
                    if (isLikelyLoginUrl(url)) {
                        applyVideoFocusJs(false)
                    } else {
                        if (_state.value.isMuted) {
                            applyMuteJs(true)
                        }
                        if (_state.value.isVideoFocused) {
                            applyVideoFocusJs(true)
                        }
                        probeForVideo()
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    _state.value = _state.value.copy(
                        progress = newProgress,
                        isLoading = newProgress in 1..99,
                        canGoBack = view?.canGoBack() == true
                    )
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    if (request == null) return
                    val host = request.origin?.host
                    val scheme = request.origin?.scheme?.lowercase()
                    val hasDrm = request.resources.contains(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)
                    if (hasDrm && scheme == "https" && isTrustedBroadcasterOrigin(host)) {
                        request.grant(arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))
                    } else {
                        request.deny()
                    }
                }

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

    fun playChannel(context: Context, channel: MediaChannel) {
        val appContext = context.applicationContext
        appContextRef = appContext
        // Ensure radio, HLS TV, and news/YouTube stop so audio never overlaps.
        PlaybackControllerHolder.pauseForTv()
        TvPlaybackHolder.stopAndClose()
        FeedPlaylistController.stop(appContext)
        YouTubePlayerHolder.stopAndClose(appContext)

        val current = _state.value
        val wv = ensureWebView(appContext)
        wv.keepAliveInBackground = true
        wv.resumeTimers()

        if (current.hasActiveSession && current.activeChannel?.id == channel.id) {
            WebTvKeepAliveService.start(appContext, channel.name, current.isMuted)
            return
        }

        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        lastAppliedFocus = false

        _state.value = WebTvState(
            activeChannel = channel,
            hasActiveSession = true,
            isLoading = true,
            progress = 5,
            isMuted = current.isMuted,
            isFullscreenRequested = current.isFullscreenRequested,
            isVideoFocused = false,
            hasVideoDetected = false,
            currentUrl = channel.streamUrl
        )
        wv.loadUrl(channel.streamUrl)
        startVideoProbeLoop()
        WebTvKeepAliveService.start(appContext, channel.name, current.isMuted)
    }

    fun attachTo(context: Context, container: FrameLayout, forceVideoFocus: Boolean) {
        val customView = _state.value.customFullscreenView
        val target: View = customView ?: ensureWebView(context).also { wv ->
            wv.keepAliveInBackground = _state.value.hasActiveSession
            if (customView == null && forceVideoFocus != lastAppliedFocus && _state.value.hasActiveSession) {
                val shouldFocus = forceVideoFocus && !isLikelyLoginUrl(_state.value.currentUrl)
                applyVideoFocusJs(shouldFocus)
                lastAppliedFocus = shouldFocus
            }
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

    fun setFullscreenRequested(requested: Boolean) {
        _state.value = _state.value.copy(isFullscreenRequested = requested)
    }

    fun toggleVideoFocus() {
        val next = !_state.value.isVideoFocused
        _state.value = _state.value.copy(isVideoFocused = next)
        applyVideoFocusJs(next)
        lastAppliedFocus = next
    }

    fun setVideoFocus(focused: Boolean) {
        if (_state.value.isVideoFocused == focused) return
        _state.value = _state.value.copy(isVideoFocused = focused)
        applyVideoFocusJs(focused)
        lastAppliedFocus = focused
    }

    fun toggleMute() {
        val next = !_state.value.isMuted
        _state.value = _state.value.copy(isMuted = next)
        applyMuteJs(next)
        val channelName = _state.value.activeChannel?.name
        val ctx = appContextRef
        if (ctx != null && channelName != null && _state.value.hasActiveSession) {
            WebTvKeepAliveService.start(ctx, channelName, next)
        }
    }

    fun reload() {
        webView?.reload()
    }

    fun goBackInWebView(): Boolean {
        if (_state.value.customFullscreenView != null) {
            customViewCallback?.onCustomViewHidden()
            return true
        }
        val wv = webView
        return if (wv != null && wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            false
        }
    }

    fun clearAllSessions(context: Context? = null) {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        webView?.clearCache(true)
        _state.value.activeChannel?.let { channel ->
            webView?.loadUrl(channel.streamUrl)
        }
        appContextRef = appContextRef ?: context?.applicationContext
    }

    fun stopAndClose(context: Context? = null) {
        stopVideoProbeLoop()
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        CookieManager.getInstance().flush()
        webView?.apply {
            keepAliveInBackground = false
            stopLoading()
            (parent as? ViewGroup)?.removeView(this)
            loadUrl("about:blank")
        }
        lastAppliedFocus = false
        _state.value = WebTvState(isMuted = _state.value.isMuted)
        val ctx = context?.applicationContext ?: appContextRef
        if (ctx != null) {
            WebTvKeepAliveService.stop(ctx)
        }
    }

    fun release(context: Context? = null) {
        stopAndClose(context)
        webView?.destroy()
        webView = null
    }

    private fun startVideoProbeLoop() {
        stopVideoProbeLoop()
        val runnable = object : Runnable {
            override fun run() {
                if (!_state.value.hasActiveSession) return
                probeForVideo()
                mainHandler.postDelayed(this, 3_500L)
            }
        }
        videoProbeRunnable = runnable
        mainHandler.postDelayed(runnable, 2_000L)
    }

    private fun stopVideoProbeLoop() {
        videoProbeRunnable?.let { mainHandler.removeCallbacks(it) }
        videoProbeRunnable = null
    }

    private fun probeForVideo() {
        val wv = webView ?: return
        val script = """
            (function(){
              var vids = Array.from(document.querySelectorAll('video'));
              var big = vids.find(function(v){
                var r = v.getBoundingClientRect();
                return (r.width >= 100 && r.height >= 60) || v.readyState >= 2;
              });
              return big ? '1' : '0';
            })();
        """.trimIndent()
        wv.evaluateJavascript(script) { result ->
            val found = result?.contains("1") == true
            if (found != _state.value.hasVideoDetected) {
                _state.value = _state.value.copy(hasVideoDetected = found)
            }
            if (found && _state.value.isMuted) {
                applyMuteJs(true)
            }
        }
    }

    private fun applyMuteJs(muted: Boolean) {
        val wv = webView ?: return
        val js = """
            (function(){
              document.querySelectorAll('video, audio').forEach(function(m){
                try { m.muted = $muted; } catch(e){}
              });
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
    }

    /**
     * Cleanly enlarges the broadcaster's <video> element inside the WebView container so it
     * behaves like a native player in the 16:9 box, fullscreen, mini-popup, or PiP — and
     * restores all original styles immediately when toggling back to normal login/web mode.
     */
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
}
