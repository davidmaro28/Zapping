package com.example.ui.components

import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.media.TvPlaybackState
import com.example.media.WebTvState

@OptIn(UnstableApi::class)
@Composable
fun TvVideoSurface(
    exoPlayer: ExoPlayer,
    showController: Boolean,
    modifier: Modifier = Modifier,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT
) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = exoPlayer
                useController = showController
                this.resizeMode = resizeMode
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                keepScreenOn = true
            }
        },
        update = { view ->
            if (view.player !== exoPlayer) view.player = exoPlayer
            if (view.useController != showController) view.useController = showController
            if (view.resizeMode != resizeMode) view.resizeMode = resizeMode
        },
        modifier = modifier
    )
}

/**
 * True edge-to-edge fullscreen TV player used both when tapping the expand button
 * and when rotating the phone into landscape.
 */
@OptIn(UnstableApi::class)
@Composable
fun TvFullscreenPlayer(
    exoPlayer: ExoPlayer,
    tvState: TvPlaybackState,
    onToggleMute: () -> Unit,
    onRetry: () -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val channel = tvState.activeChannel
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("tv_fullscreen_root")
    ) {
        TvVideoSurface(
            exoPlayer = exoPlayer,
            showController = true,
            modifier = Modifier.fillMaxSize()
        )

        if (tvState.isBuffering && tvState.errorMessage == null) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (!tvState.errorMessage.isNullOrBlank()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
                    .padding(18.dp)
            ) {
                Text(
                    text = tvState.errorMessage,
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                OutlinedButton(onClick = onRetry) {
                    Text(stringResource(R.string.tv_retry), color = Color.White)
                }
            }
        }

        // Translucent top overlay with channel info, mute, and exit fullscreen
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                    )
                )
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (channel != null) {
                    ChannelLogoBadge(
                        channelId = channel.id,
                        name = channel.name,
                        badgeShort = channel.badgeShort,
                        accentColorHex = channel.accentColorHex,
                        logoUrl = channel.logoUrl,
                        size = 34.dp,
                        cornerRadius = 9.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = channel?.name ?: stringResource(R.string.tv_title),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (channel != null && tvState.errorMessage == null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    LivePulseBadge("VIVO")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("tv_fullscreen_mute")
                ) {
                    Icon(
                        imageVector = if (tvState.isMuted) Icons.AutoMirrored.Outlined.VolumeOff
                        else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = if (tvState.isMuted) stringResource(R.string.tv_unmute)
                        else stringResource(R.string.tv_mute),
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onExitFullscreen,
                    modifier = Modifier.testTag("tv_exit_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FullscreenExit,
                        contentDescription = stringResource(R.string.tv_exit_fullscreen),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

/**
 * In-app bottom-right floating mini-TV popup shown while navigating other tabs
 * (Radio, Prensa, Tiempo) with an active TV channel.
 */
@OptIn(UnstableApi::class)
@Composable
fun FloatingTvMiniPopup(
    exoPlayer: ExoPlayer,
    tvState: TvPlaybackState,
    onTapReturnToTv: () -> Unit,
    onExpandFullscreen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val channel = tvState.activeChannel ?: return
    FloatingMiniPopupFrame(
        channelName = channel.name,
        isBuffering = tvState.isBuffering && tvState.errorMessage == null,
        onTapReturnToTv = onTapReturnToTv,
        onExpandFullscreen = onExpandFullscreen,
        onClose = onClose,
        modifier = modifier
    ) {
        TvVideoSurface(
            exoPlayer = exoPlayer,
            showController = false,
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun FloatingWebTvMiniPopup(
    webTvState: WebTvState,
    onTapReturnToTv: () -> Unit,
    onExpandFullscreen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val channel = webTvState.activeChannel ?: return
    FloatingMiniPopupFrame(
        channelName = channel.name,
        isBuffering = webTvState.isLoading,
        onTapReturnToTv = onTapReturnToTv,
        onExpandFullscreen = onExpandFullscreen,
        onClose = onClose,
        modifier = modifier
    ) {
        WebTvSurface(
            webTvState = webTvState,
            forceVideoFocus = true,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun FloatingMiniPopupFrame(
    channelName: String,
    isBuffering: Boolean,
    onTapReturnToTv: () -> Unit,
    onExpandFullscreen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Black,
        shadowElevation = 10.dp,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
        modifier = modifier
            .width(196.dp)
            .aspectRatio(16f / 9f)
            .clickable(onClick = onTapReturnToTv)
            .testTag("tv_mini_popup")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()

            if (isBuffering) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .size(22.dp)
                        .align(Alignment.Center)
                )
            }

            // Subtle bottom scrim for channel label
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = channelName,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
            }

            // Top-left expand to fullscreen button (48.dp touch target, compact visual pill)
            IconButton(
                onClick = onExpandFullscreen,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .testTag("tv_mini_popup_expand")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInFull,
                        contentDescription = stringResource(R.string.tv_fullscreen),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Top-right close button (48.dp touch target, compact visual pill)
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("tv_mini_popup_close")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Cerrar ventana de TV",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
