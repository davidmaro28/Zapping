package com.example.ui.components

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import com.example.R
import com.example.media.WebTvPlayerHolder
import com.example.media.WebTvState

/**
 * Reparentable surface that attaches the single persistent [WebTvPlayerHolder] WebView
 * (or active HTML5 fullscreen view) without reloading or losing the local broadcaster session.
 */
@Composable
fun WebTvSurface(
    webTvState: WebTvState,
    forceVideoFocus: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hostRef by remember { mutableStateOf<FrameLayout?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            hostRef?.let { WebTvPlayerHolder.detachFrom(it) }
        }
    }

    AndroidView(
        factory = { ctx ->
            FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.BLACK)
                hostRef = this
                WebTvPlayerHolder.attachTo(ctx, this, forceVideoFocus = forceVideoFocus)
            }
        },
        update = { host ->
            hostRef = host
            WebTvPlayerHolder.attachTo(context, host, forceVideoFocus = forceVideoFocus)
        },
        modifier = modifier
    )
}

/**
 * Edge-to-edge fullscreen Web TV player mirroring [TvFullscreenPlayer] so official
 * broadcaster players (Atresplayer, Mediaset Infinity, etc.) look and behave like the
 * built-in TV player, with optional toggle back to full web mode for logging in.
 */
@OptIn(UnstableApi::class)
@Composable
fun WebTvFullscreenPlayer(
    webTvState: WebTvState,
    onToggleMute: () -> Unit,
    onToggleVideoFocus: () -> Unit,
    onReload: () -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val channel = webTvState.activeChannel
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("web_tv_fullscreen_root")
    ) {
        WebTvSurface(
            webTvState = webTvState,
            forceVideoFocus = webTvState.isVideoFocused,
            modifier = Modifier.fillMaxSize()
        )

        if (webTvState.progress in 1..99) {
            LinearProgressIndicator(
                progress = { webTvState.progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            )
        }

        // Translucent top overlay matching TvFullscreenPlayer
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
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
                if (channel != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    LivePulseBadge("VIVO")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleVideoFocus,
                    modifier = Modifier.testTag("web_tv_fullscreen_focus_toggle")
                ) {
                    Icon(
                        imageVector = if (webTvState.isVideoFocused) Icons.Outlined.Language else Icons.Outlined.AspectRatio,
                        contentDescription = if (webTvState.isVideoFocused) "Ver página web" else "Ajustar vídeo",
                        tint = Color.White
                    )
                }
                IconButton(onClick = onReload) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Recargar",
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("web_tv_fullscreen_mute")
                ) {
                    Icon(
                        imageVector = if (webTvState.isMuted) Icons.AutoMirrored.Outlined.VolumeOff
                        else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = if (webTvState.isMuted) stringResource(R.string.tv_unmute)
                        else stringResource(R.string.tv_mute),
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onExitFullscreen,
                    modifier = Modifier.testTag("web_tv_exit_fullscreen_button")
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
