package com.example.ui.components

import android.content.Intent
import android.view.ViewGroup
import android.widget.FrameLayout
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
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.example.R
import com.example.media.YouTubePlaybackState
import com.example.media.YouTubePlayerHolder

/**
 * Reparentable surface that attaches the single persistent [YouTubePlayerHolder] WebView
 * without reloading so playback survives tab switches, fullscreen rotation, PiP, and screen lock.
 */
@Composable
fun YouTubeVideoSurface(
    youtubeState: YouTubePlaybackState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hostRef by remember { mutableStateOf<FrameLayout?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            hostRef?.let { YouTubePlayerHolder.detachFrom(it) }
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
                YouTubePlayerHolder.attachTo(ctx, this)
            }
        },
        update = { host ->
            hostRef = host
            YouTubePlayerHolder.attachTo(context, host)
        },
        modifier = modifier
    )
}

/**
 * Pinned inline 16:9 YouTube player card shown inside PressScreen when a video is active.
 */
@Composable
fun YouTubeInlinePlayerCard(
    youtubeState: YouTubePlaybackState,
    isAttachedHere: Boolean,
    showSkipControls: Boolean,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onSwitchAudioOnly: () -> Unit,
    onReload: () -> Unit,
    onClose: () -> Unit,
    onSkipPrev: () -> Unit = {},
    onSkipNext: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val article = youtubeState.activeArticle ?: return

    Surface(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("youtube_inline_player_card")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                if (isAttachedHere && youtubeState.errorMessage == null) {
                    YouTubeVideoSurface(
                        youtubeState = youtubeState,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (youtubeState.isBuffering && youtubeState.errorMessage == null) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                if (!youtubeState.errorMessage.isNullOrBlank()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            text = youtubeState.errorMessage,
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { YouTubePlayerHolder.openFallbackMobilePage() }) {
                                Text("Abrir web", color = Color.White)
                            }
                            OutlinedButton(onClick = onReload) {
                                Text(stringResource(R.string.tv_retry), color = Color.White)
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)
            ) {
                SourceMicroBadge(article.sourceShortBadge, article.sourceAccentHex)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${article.sourceName} · YouTube en segundo plano",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("youtube_inline_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.yt_close_player),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showSkipControls) {
                        IconButton(onClick = onSkipPrev) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = stringResource(R.string.playlist_previous)
                            )
                        }
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("youtube_inline_play_pause")
                    ) {
                        Icon(
                            imageVector = if (youtubeState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (youtubeState.isPlaying) stringResource(R.string.radio_pause)
                            else stringResource(R.string.radio_play),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (showSkipControls) {
                        IconButton(onClick = onSkipNext) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.playlist_next)
                            )
                        }
                    }
                    TextButton(
                        onClick = onSwitchAudioOnly,
                        modifier = Modifier.testTag("youtube_audio_only_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Headphones,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.yt_audio_only_short),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleMute) {
                        Icon(
                            imageVector = if (youtubeState.isMuted) Icons.AutoMirrored.Outlined.VolumeOff
                            else Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = if (youtubeState.isMuted) stringResource(R.string.tv_unmute)
                            else stringResource(R.string.tv_mute),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, article.link.toUri()))
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = stringResource(R.string.reader_open_external),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onEnterFullscreen,
                        modifier = Modifier.testTag("youtube_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fullscreen,
                            contentDescription = stringResource(R.string.tv_fullscreen)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Edge-to-edge fullscreen YouTube player mirroring [TvFullscreenPlayer].
 */
@Composable
fun YouTubeFullscreenPlayer(
    youtubeState: YouTubePlaybackState,
    showSkipControls: Boolean,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onReload: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val article = youtubeState.activeArticle
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("youtube_fullscreen_root")
    ) {
        YouTubeVideoSurface(
            youtubeState = youtubeState,
            modifier = Modifier.fillMaxSize()
        )

        if (youtubeState.isBuffering && youtubeState.errorMessage == null) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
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
                if (article != null) {
                    SourceMicroBadge(article.sourceShortBadge, article.sourceAccentHex)
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = article?.title ?: "YouTube",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    article?.sourceName?.let {
                        Text(
                            text = it,
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showSkipControls) {
                    IconButton(onClick = onSkipPrev) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = stringResource(R.string.playlist_previous),
                            tint = Color.White
                        )
                    }
                }
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (youtubeState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (youtubeState.isPlaying) stringResource(R.string.radio_pause)
                        else stringResource(R.string.radio_play),
                        tint = Color.White
                    )
                }
                if (showSkipControls) {
                    IconButton(onClick = onSkipNext) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = stringResource(R.string.playlist_next),
                            tint = Color.White
                        )
                    }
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
                    modifier = Modifier.testTag("youtube_fullscreen_mute")
                ) {
                    Icon(
                        imageVector = if (youtubeState.isMuted) Icons.AutoMirrored.Outlined.VolumeOff
                        else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = if (youtubeState.isMuted) stringResource(R.string.tv_unmute)
                        else stringResource(R.string.tv_mute),
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onExitFullscreen,
                    modifier = Modifier.testTag("youtube_exit_fullscreen_button")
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
 * In-app bottom-right floating mini-player popup shown when browsing other tabs
 * while a YouTube video plays (mirroring [FloatingTvMiniPopup]).
 */
@Composable
fun FloatingYouTubeMiniPopup(
    youtubeState: YouTubePlaybackState,
    onTapReturnToPress: () -> Unit,
    onExpandFullscreen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val article = youtubeState.activeArticle ?: return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Black,
        shadowElevation = 10.dp,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
        modifier = modifier
            .width(196.dp)
            .aspectRatio(16f / 9f)
            .clickable(onClick = onTapReturnToPress)
            .testTag("youtube_mini_popup")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            YouTubeVideoSurface(
                youtubeState = youtubeState,
                modifier = Modifier.fillMaxSize()
            )

            if (youtubeState.isBuffering && youtubeState.errorMessage == null) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .size(22.dp)
                        .align(Alignment.Center)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = article.title,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
            }

            IconButton(
                onClick = onExpandFullscreen,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .testTag("youtube_mini_popup_expand")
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

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("youtube_mini_popup_close")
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
                        contentDescription = stringResource(R.string.yt_close_player),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
