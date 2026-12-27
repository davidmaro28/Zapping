package com.example.media

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.data.model.MediaChannel
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RadioPlaybackState(
    val activeStationId: String? = null,
    val stationName: String = "",
    val stationSubtitle: String = "",
    val badgeShort: String = "",
    val accentColorHex: Long = 0xFFB84A39,
    val logoUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasActiveSession: Boolean = false,
    val errorMessage: String? = null
)

object PlaybackControllerHolder {

    private const val TAG = "RadioController"

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var appContextRef: Context? = null
    private var currentStation: MediaChannel? = null
    private var pendingStation: MediaChannel? = null

    private val _state = MutableStateFlow(RadioPlaybackState())
    val state: StateFlow<RadioPlaybackState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            syncState()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncState()
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "Radio playback error for ${currentStation?.name}: ${error.errorCodeName}", error)
            val name = currentStation?.name
            _state.value = _state.value.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = if (name.isNullOrBlank()) {
                    "No se pudo conectar con la emisión. Comprueba tu red o prueba otra emisora."
                } else {
                    "No se pudo conectar con $name (${error.errorCodeName}). Comprueba tu red o prueba otra emisora."
                }
            )
        }
    }

    fun connect(context: Context) {
        if (controller != null || controllerFuture != null) return
        val appContext = context.applicationContext
        appContextRef = appContext
        val token = SessionToken(appContext, ComponentName(appContext, RadioPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(listener)
                val queued = pendingStation
                pendingStation = null
                if (queued != null) {
                    startMediaItem(c, queued)
                } else {
                    syncState()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect MediaController", e)
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun playStation(context: Context, station: MediaChannel) {
        FeedPlaylistController.stop(context)
        YouTubePlayerHolder.stopAndClose(context)
        currentStation = station
        val c = controller
        if (c == null) {
            pendingStation = station
            _state.value = RadioPlaybackState(
                activeStationId = station.id,
                stationName = station.name,
                stationSubtitle = station.subtitle,
                badgeShort = station.badgeShort,
                accentColorHex = station.accentColorHex,
                logoUrl = station.logoUrl,
                isBuffering = true,
                hasActiveSession = true,
                errorMessage = null
            )
            connect(context)
            return
        }
        startMediaItem(c, station)
    }

    private fun startMediaItem(c: MediaController, station: MediaChannel) {
        val args = Bundle().apply {
            putString(RadioPlaybackService.EXTRA_CHANNEL_ID, station.id)
        }
        val future = c.sendCustomCommand(
            SessionCommand(RadioPlaybackService.CMD_PLAY_STATION, Bundle.EMPTY),
            args
        )
        _state.value = RadioPlaybackState(
            activeStationId = station.id,
            stationName = station.name,
            stationSubtitle = station.subtitle,
            badgeShort = station.badgeShort,
            accentColorHex = station.accentColorHex,
            logoUrl = station.logoUrl,
            isPlaying = false,
            isBuffering = true,
            hasActiveSession = true,
            errorMessage = null
        )
        val mainExecutor = appContextRef?.let { ContextCompat.getMainExecutor(it) }
        if (mainExecutor != null) {
            future.addListener({ syncState() }, mainExecutor)
        } else {
            future.addListener({ syncState() }, { runnable -> runnable.run() })
        }
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_IDLE && c.mediaItemCount > 0) {
                c.prepare()
            }
            c.play()
        }
        syncState()
    }

    fun pauseForTv() {
        controller?.let { c ->
            c.sendCustomCommand(
                SessionCommand(RadioPlaybackService.CMD_RELEASE_WARM_POOL, Bundle.EMPTY),
                Bundle.EMPTY
            )
            if (c.isPlaying) {
                c.pause()
            }
            syncState()
        }
    }

    fun stop() {
        controller?.let { c ->
            c.sendCustomCommand(
                SessionCommand(RadioPlaybackService.CMD_RELEASE_WARM_POOL, Bundle.EMPTY),
                Bundle.EMPTY
            )
            c.stop()
            c.clearMediaItems()
        }
        currentStation = null
        _state.value = RadioPlaybackState()
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    private fun syncState() {
        val c = controller ?: return
        val hasItem = c.mediaItemCount > 0 && c.playbackState != Player.STATE_IDLE
        val station = currentStation
        val meta = c.currentMediaItem?.mediaMetadata
        _state.value = _state.value.copy(
            activeStationId = c.currentMediaItem?.mediaId ?: station?.id,
            stationName = station?.name ?: meta?.title?.toString().orEmpty(),
            stationSubtitle = station?.subtitle ?: meta?.artist?.toString().orEmpty(),
            badgeShort = station?.badgeShort ?: "RD",
            accentColorHex = station?.accentColorHex ?: 0xFFB84A39,
            logoUrl = station?.logoUrl ?: meta?.artworkUri?.toString(),
            isPlaying = c.isPlaying,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            hasActiveSession = hasItem,
            errorMessage = if (c.isPlaying || c.playbackState == Player.STATE_BUFFERING) null else _state.value.errorMessage
        )
    }
}
