package com.example.media

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.data.model.MediaChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TvPlaybackState(
    val activeChannel: MediaChannel? = null,
    val hasActiveSession: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isMuted: Boolean = false,
    val isFullscreenRequested: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Shared live TV ExoPlayer holder so playback survives tab switches (in-app floating mini-popup),
 * device rotation (true fullscreen), and Android Picture-in-Picture (leaving the app).
 */
@OptIn(UnstableApi::class)
object TvPlaybackHolder {

    private var player: ExoPlayer? = null

    private val _state = MutableStateFlow(TvPlaybackState())
    val state: StateFlow<TvPlaybackState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val p = player ?: return
            _state.value = _state.value.copy(
                isBuffering = playbackState == Player.STATE_BUFFERING,
                isPlaying = p.isPlaying,
                errorMessage = if (playbackState == Player.STATE_READY) null else _state.value.errorMessage
            )
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.value = _state.value.copy(isPlaying = isPlaying)
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.value = _state.value.copy(
                isBuffering = false,
                isPlaying = false,
                errorMessage = "Señal no disponible ahora (${error.errorCodeName})."
            )
        }
    }

    fun ensurePlayer(context: Context): ExoPlayer {
        player?.let { return it }
        val appContext = context.applicationContext
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) Zapping/2.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        return ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { exo ->
                exo.addListener(playerListener)
                exo.volume = if (_state.value.isMuted) 0f else 1f
                player = exo
            }
    }

    fun currentPlayer(): ExoPlayer? = player

    fun playChannel(context: Context, channel: MediaChannel) {
        val current = _state.value
        if (current.hasActiveSession && current.activeChannel?.id == channel.id && current.errorMessage == null) {
            val exo = ensurePlayer(context)
            PlaybackControllerHolder.pauseForTv()
            if (!exo.isPlaying && exo.playbackState != Player.STATE_BUFFERING) {
                exo.playWhenReady = true
            }
            return
        }
        startStream(context, channel)
    }

    fun retry(context: Context) {
        val channel = _state.value.activeChannel ?: return
        startStream(context, channel)
    }

    private fun startStream(context: Context, channel: MediaChannel) {
        // Pause background radio and news/YouTube playback automatically so audio never overlaps.
        PlaybackControllerHolder.pauseForTv()
        FeedPlaylistController.stop(context)
        YouTubePlayerHolder.stopAndClose(context)
        val exo = ensurePlayer(context)
        val builder = MediaItem.Builder().setUri(channel.streamUrl.toUri())
        if (channel.streamUrl.contains(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        _state.value = _state.value.copy(
            activeChannel = channel,
            hasActiveSession = true,
            isBuffering = true,
            errorMessage = null
        )
        exo.volume = if (_state.value.isMuted) 0f else 1f
        exo.setMediaItem(builder.build())
        exo.prepare()
        exo.playWhenReady = true
    }

    fun toggleMute() {
        val next = !_state.value.isMuted
        player?.volume = if (next) 0f else 1f
        _state.value = _state.value.copy(isMuted = next)
    }

    fun togglePlayPause() {
        val exo = player ?: return
        if (exo.isPlaying) {
            exo.pause()
        } else {
            PlaybackControllerHolder.pauseForTv()
            if (exo.playbackState == Player.STATE_IDLE && exo.mediaItemCount > 0) {
                exo.prepare()
            }
            exo.play()
        }
    }

    fun setFullscreenRequested(requested: Boolean) {
        _state.value = _state.value.copy(isFullscreenRequested = requested)
    }

    fun stopAndClose() {
        player?.let { exo ->
            exo.stop()
            exo.clearMediaItems()
        }
        _state.value = TvPlaybackState(isMuted = _state.value.isMuted)
    }

    fun release() {
        player?.let { exo ->
            exo.removeListener(playerListener)
            exo.release()
        }
        player = null
        _state.value = TvPlaybackState()
    }
}
