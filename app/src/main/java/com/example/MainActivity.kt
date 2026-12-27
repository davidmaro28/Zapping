package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.configureAppCheck
import com.example.data.local.LocalUserDataStore
import com.example.media.PlaybackControllerHolder
import com.example.media.RadioPlaybackService
import com.example.media.TvPlaybackHolder
import com.example.media.WebTvPlayerHolder
import com.example.media.YouTubePlayerHolder
import com.example.media.FeedPlaylistController
import com.example.ui.screens.MainShellScreen
import com.example.ui.theme.PulsoDiarioTheme

class MainActivity : ComponentActivity() {

    private var isInPipMode by mutableStateOf(false)
    private var wasInPipBeforeStop = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check for the optional AI Daily Digest (no login or personal data).
        configureAppCheck(this, intent)

        // Enable edge-to-edge editorial layout.
        enableEdgeToEdge()

        val localStore = LocalUserDataStore.getInstance(this)
        setContent {
            val prefs by localStore.preferences.collectAsStateWithLifecycle()
            val tvState by TvPlaybackHolder.state.collectAsStateWithLifecycle()
            val webTvState by WebTvPlayerHolder.state.collectAsStateWithLifecycle()
            val youtubeState by YouTubePlayerHolder.state.collectAsStateWithLifecycle()
            val isDark = prefs.darkMode
            val view = LocalView.current

            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }

            // Keep Android 12+ auto-enter PiP synchronized with active HLS TV, Web TV, or YouTube video playback.
            val shouldAutoEnterPip = (tvState.hasActiveSession && tvState.errorMessage == null) ||
                webTvState.hasActiveSession ||
                (youtubeState.hasActiveSession && !youtubeState.isAudioOnly && youtubeState.errorMessage == null)
            LaunchedEffect(shouldAutoEnterPip) {
                updatePipParams(shouldAutoEnter = shouldAutoEnterPip)
            }

            PulsoDiarioTheme(darkTheme = isDark) {
                MainShellScreen(isInPipMode = isInPipMode)
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val tvState = TvPlaybackHolder.state.value
        val webTvState = WebTvPlayerHolder.state.value
        val youtubeState = YouTubePlayerHolder.state.value
        val shouldEnterPip = (tvState.hasActiveSession && tvState.errorMessage == null) ||
            webTvState.hasActiveSession ||
            (youtubeState.hasActiveSession && !youtubeState.isAudioOnly && youtubeState.errorMessage == null)
        if (shouldEnterPip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            try {
                enterPictureInPictureMode(buildPipParams(autoEnter = false))
            } catch (_: IllegalStateException) {
                // Device may temporarily disallow PiP transitions (e.g. locked screen).
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (isInPictureInPictureMode) {
            wasInPipBeforeStop = true
            isInPipMode = true
        } else {
            isInPipMode = false
            // Handle devices that dispatch onStop() before onPictureInPictureModeChanged(false) on PiP close.
            if (wasInPipBeforeStop &&
                !isChangingConfigurations &&
                lifecycle.currentState == Lifecycle.State.CREATED
            ) {
                closeAppAfterPipDismiss()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // If user dismissed the PiP window (X button / swipe away) after leaving the app, close the app completely.
        if (wasInPipBeforeStop && !isInPipMode && !isChangingConfigurations) {
            closeAppAfterPipDismiss()
        }
    }

    override fun onResume() {
        super.onResume()
        wasInPipBeforeStop = false
    }

    private fun closeAppAfterPipDismiss() {
        wasInPipBeforeStop = false
        TvPlaybackHolder.stopAndClose()
        WebTvPlayerHolder.stopAndClose(this)
        YouTubePlayerHolder.stopAndClose(this)
        FeedPlaylistController.stop(this)
        PlaybackControllerHolder.stop()
        runCatching { stopService(Intent(this, RadioPlaybackService::class.java)) }
        if (!isFinishing && !isDestroyed) {
            finishAndRemoveTask()
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            TvPlaybackHolder.release()
            WebTvPlayerHolder.release(this)
            YouTubePlayerHolder.release(this)
        }
        super.onDestroy()
    }

    private fun updatePipParams(shouldAutoEnter: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                setPictureInPictureParams(buildPipParams(autoEnter = shouldAutoEnter))
            } catch (_: IllegalStateException) {
                // Safe no-op if activity does not support PiP on this device.
            }
        }
    }

    private fun buildPipParams(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }
}
