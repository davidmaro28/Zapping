package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FeedArticle
import com.example.data.model.FeedSourceKind
import com.example.media.FeedPlayPhase
import com.example.media.FeedPlaylistScope
import com.example.media.FeedPlaylistState

/**
 * Persistent music-style mini-player bar shown above the bottom navigation bar whenever a
 * news article is being read aloud or the continuous Feed+YouTube playlist is active.
 */
@Composable
fun FeedPlaylistMiniBar(
    state: FeedPlaylistState,
    visible: Boolean,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    onTapOpenQueue: () -> Unit,
    onShowVideo: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val item = state.currentItem
    AnimatedVisibility(
        visible = visible && state.isActive && item != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        if (item != null) {
            val phaseLabel = when (state.phase) {
                FeedPlayPhase.INTRODUCING -> "Presentando…"
                FeedPlayPhase.LOADING_TEXT -> "Preparando lectura…"
                FeedPlayPhase.READING_ARTICLE -> "Leyendo noticia"
                FeedPlayPhase.PLAYING_YOUTUBE -> if (state.audioOnly) "YouTube (solo audio)" else "Vídeo de YouTube"
                FeedPlayPhase.PAUSED -> "En pausa"
                FeedPlayPhase.ERROR_SKIPPING -> state.statusMessage ?: "Saltando…"
                FeedPlayPhase.IDLE -> ""
            }
            val queueCounter = if (state.isPlaylistMode && state.queue.size > 1) {
                " · ${state.currentIndex + 1}/${state.queue.size}"
            } else ""

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clickable(onClick = onTapOpenQueue)
                    .testTag("feed_playlist_mini_bar")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    SourceMicroBadge(item.sourceShortBadge, item.sourceAccentHex)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.sourceName} · $phaseLabel$queueCounter",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.isPlaying) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onShowVideo != null && state.audioOnly && item.sourceKind == FeedSourceKind.YOUTUBE) {
                        IconButton(
                            onClick = onShowVideo,
                            modifier = Modifier.testTag("feed_mini_show_video")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SmartDisplay,
                                contentDescription = stringResource(R.string.yt_watch_in_app),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("feed_mini_play_pause")
                    ) {
                        if (state.phase == FeedPlayPhase.LOADING_TEXT) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (state.isPlaying) stringResource(R.string.radio_pause)
                                else stringResource(R.string.radio_play),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (state.isPlaylistMode && state.hasNext) {
                        IconButton(
                            onClick = onNext,
                            modifier = Modifier.testTag("feed_mini_next")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.playlist_next)
                            )
                        }
                    }
                    IconButton(
                        onClick = onStop,
                        modifier = Modifier.testTag("feed_mini_stop")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = stringResource(R.string.radio_stop),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Expandable queue sheet allowing users to control the Press+YouTube playlist like a music queue:
 * switch between All vs Favorites, toggle Audio-only vs Video+Audio, adjust TTS speed, or jump
 * straight to any article or video.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedPlaylistQueueSheet(
    state: FeedPlaylistState,
    hasFavorites: Boolean,
    onSwitchScope: (FeedPlaylistScope) -> Unit,
    onToggleAudioOnly: (Boolean) -> Unit,
    onSelectSpeechRate: (Float) -> Unit,
    onJumpToIndex: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    onReadArticle: (FeedArticle) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val current = state.currentItem

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.playlist_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Cerrar")
                }
            }

            // Playback controls card for active item
            if (current != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SourceMicroBadge(current.sourceShortBadge, current.sourceAccentHex)
                            Text(
                                text = current.sourceName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (current.sourceKind == FeedSourceKind.NEWSPAPER) {
                                IconButton(onClick = { onReadArticle(current) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Article,
                                        contentDescription = stringResource(R.string.playlist_open_reader),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            IconButton(onClick = onPrev, enabled = state.hasPrevious) {
                                Icon(
                                    imageVector = Icons.Filled.SkipPrevious,
                                    contentDescription = stringResource(R.string.playlist_previous)
                                )
                            }
                            IconButton(onClick = onTogglePlayPause) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (state.isPlaying) stringResource(R.string.radio_pause)
                                    else stringResource(R.string.radio_play),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            IconButton(onClick = onNext, enabled = state.hasNext) {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = stringResource(R.string.playlist_next)
                                )
                            }
                            IconButton(onClick = {
                                onStop()
                                onDismiss()
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = stringResource(R.string.radio_stop),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Scope & Audio-only toggles
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = state.scope == FeedPlaylistScope.ALL,
                    onClick = { onSwitchScope(FeedPlaylistScope.ALL) },
                    label = { Text("Todo el feed") }
                )
                FilterChip(
                    selected = state.scope == FeedPlaylistScope.FAVORITES,
                    onClick = { onSwitchScope(FeedPlaylistScope.FAVORITES) },
                    enabled = hasFavorites,
                    label = { Text("Solo favoritas") }
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = !state.audioOnly,
                    onClick = { onToggleAudioOnly(false) },
                    leadingIcon = {
                        Icon(Icons.Outlined.SmartDisplay, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Vídeo y audio") }
                )
                FilterChip(
                    selected = state.audioOnly,
                    onClick = { onToggleAudioOnly(true) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Headphones, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("Solo audio") }
                )
            }

            // Reading speed
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Velocidad:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(0.9f to "0.9×", 1.0f to "1×", 1.25f to "1.25×", 1.5f to "1.5×").forEach { (rate, label) ->
                    FilterChip(
                        selected = kotlin.math.abs(state.speechRate - rate) < 0.05f,
                        onClick = { onSelectSpeechRate(rate) },
                        label = { Text(label) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Cola de reproducción (${state.queue.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(state.queue, key = { idx, it -> "${it.idHash}_$idx" }) { idx, article ->
                    val isCurrent = idx == state.currentIndex
                    Surface(
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onJumpToIndex(idx) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isCurrent -> Icons.Outlined.GraphicEq
                                    article.sourceKind == FeedSourceKind.YOUTUBE -> Icons.Outlined.PlayCircle
                                    else -> Icons.AutoMirrored.Outlined.Article
                                },
                                contentDescription = null,
                                tint = if (isCurrent) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = article.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${article.sourceName} · ${if (article.sourceKind == FeedSourceKind.YOUTUBE) "YouTube" else "Prensa"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
