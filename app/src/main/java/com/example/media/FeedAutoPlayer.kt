package com.example.media

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.example.data.model.FeedArticle
import com.example.data.model.FeedSourceKind
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Lightweight Media3 [SimpleBasePlayer] adapter exposing [FeedPlaylistController] to
 * [RadioPlaybackService] and Android Auto so steering-wheel and dashboard transport controls
 * (play/pause, next, previous, stop) control both news TTS audio and audio-only YouTube items
 * seamlessly without ever showing video on the car screen.
 */
@OptIn(UnstableApi::class)
class FeedAutoPlayer(
    private val appContext: Context,
    looper: Looper,
    private val defaultArtworkUriProvider: () -> android.net.Uri
) : SimpleBasePlayer(looper) {

    fun notifyStateUpdated() {
        invalidateState()
    }

    override fun getState(): State {
        val feedState = FeedPlaylistController.state.value
        val availableCommands = Player.Commands.Builder()
            .add(Player.COMMAND_PLAY_PAUSE)
            .add(Player.COMMAND_STOP)
            .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
            .add(Player.COMMAND_GET_TIMELINE)
            .add(Player.COMMAND_GET_METADATA)
            .add(Player.COMMAND_SEEK_TO_NEXT)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS)
            .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_TO_MEDIA_ITEM)
            .build()

        val itemsData = feedState.queue.mapIndexed { idx, article ->
            MediaItemData.Builder("feed_${article.idHash}_$idx")
                .setMediaItem(article.toAutoMediaItem())
                .setMediaMetadata(article.toAutoMetadata())
                .setIsSeekable(false)
                .build()
        }

        val playbackState = when {
            !feedState.isActive -> Player.STATE_IDLE
            feedState.phase == FeedPlayPhase.LOADING_TEXT -> Player.STATE_BUFFERING
            else -> Player.STATE_READY
        }

        val safeIndex = if (itemsData.isEmpty()) 0 else feedState.currentIndex.coerceIn(0, itemsData.lastIndex)

        return State.Builder()
            .setAvailableCommands(availableCommands)
            .setPlayWhenReady(
                feedState.isActive && feedState.isPlaying,
                Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
            )
            .setPlaybackState(playbackState)
            .setPlaylist(itemsData)
            .setCurrentMediaItemIndex(safeIndex)
            .setContentPositionMs(0L)
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) {
            FeedPlaylistController.resume(appContext)
        } else {
            FeedPlaylistController.pause(appContext)
        }
        invalidateState()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int
    ): ListenableFuture<*> {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> FeedPlaylistController.skipNext()
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> FeedPlaylistController.skipPrevious()
            Player.COMMAND_SEEK_TO_MEDIA_ITEM -> {
                if (mediaItemIndex != C.INDEX_UNSET) {
                    FeedPlaylistController.jumpToIndex(mediaItemIndex)
                }
            }
        }
        invalidateState()
        return Futures.immediateVoidFuture()
    }

    override fun handleStop(): ListenableFuture<*> {
        FeedPlaylistController.stop(appContext)
        invalidateState()
        return Futures.immediateVoidFuture()
    }

    private fun FeedArticle.toAutoMediaItem(): MediaItem {
        return MediaItem.Builder()
            .setMediaId("feed_item_$idHash")
            .setMediaMetadata(toAutoMetadata())
            .build()
    }

    private fun FeedArticle.toAutoMetadata(): MediaMetadata {
        val kindLabel = if (sourceKind == FeedSourceKind.YOUTUBE) {
            "YouTube (solo audio)"
        } else {
            "Prensa (audio)"
        }
        val artwork = imageUrl
            ?.takeIf { it.startsWith("http", ignoreCase = true) }
            ?.toUri()
            ?: defaultArtworkUriProvider()

        return MediaMetadata.Builder()
            .setTitle(title)
            .setArtist("$sourceName · $kindLabel")
            .setAlbumTitle("Feed de noticias · Zapping")
            .setSubtitle("$sourceName · $kindLabel")
            .setArtworkUri(artwork)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
            .build()
    }
}
