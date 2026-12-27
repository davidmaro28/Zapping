package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.FeedArticle
import com.example.data.model.FeedSource
import com.example.data.model.FeedSourceKind
import com.example.data.model.PressUiState
import com.example.media.FeedPlaylistScope
import com.example.media.FeedPlaylistState
import com.example.media.YouTubePlaybackState
import com.example.ui.components.EmailQuickLaunchRow
import com.example.ui.components.SourceMicroBadge
import com.example.ui.components.YouTubeInlinePlayerCard

@Composable
fun PressScreen(
    sources: List<FeedSource>,
    favoriteFeedIds: List<String>,
    uiState: PressUiState,
    isRefreshing: Boolean,
    readArticleIds: Set<String>,
    dailyLimit: Int,
    youtubeState: YouTubePlaybackState,
    feedPlaylistState: FeedPlaylistState,
    isTabActive: Boolean,
    onRefresh: () -> Unit,
    onMarkRead: (FeedArticle) -> Unit,
    onOpenArticle: (FeedArticle) -> Unit,
    onPlayYouTube: (FeedArticle) -> Unit,
    onListenArticle: (FeedArticle) -> Unit,
    onStartFeedPlaylist: (List<FeedArticle>, FeedPlaylistScope) -> Unit,
    onYouTubeTogglePlayPause: () -> Unit,
    onYouTubeToggleMute: () -> Unit,
    onYouTubeEnterFullscreen: () -> Unit,
    onYouTubeSwitchAudioOnly: () -> Unit,
    onYouTubeReload: () -> Unit,
    onYouTubeClose: () -> Unit,
    onPlaylistSkipPrev: () -> Unit,
    onPlaylistSkipNext: () -> Unit,
    onOpenDigest: () -> Unit,
    onAddSource: () -> Unit,
    onManageSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedSourceId by remember { mutableStateOf("ALL") }
    var extraShown by remember { mutableIntStateOf(0) }

    val activeSourceIds = remember(sources) { sources.map { it.id }.toSet() }
    if (selectedSourceId !in setOf("ALL", "FAVORITES", "YOUTUBE", "NEWS") && selectedSourceId !in activeSourceIds) {
        selectedSourceId = "ALL"
    }

    val activeFavSourceIds = remember(sources, favoriteFeedIds) {
        favoriteFeedIds.filter { it in activeSourceIds }.toSet()
    }

    val activeArticles = (uiState as? PressUiState.Success)?.articles.orEmpty()
    val filteredArticles = remember(activeArticles, selectedSourceId, activeFavSourceIds) {
        when (selectedSourceId) {
            "ALL" -> activeArticles
            "FAVORITES" -> activeArticles.filter { it.sourceId in activeFavSourceIds }
            "YOUTUBE" -> activeArticles.filter { it.sourceKind == FeedSourceKind.YOUTUBE }
            "NEWS" -> activeArticles.filter { it.sourceKind == FeedSourceKind.NEWSPAPER }
            else -> activeArticles.filter { it.sourceId == selectedSourceId }
        }
    }

    val effectiveCap = dailyLimit + extraShown
    val boundedArticles = remember(filteredArticles, effectiveCap) {
        filteredArticles.take(effectiveCap)
    }
    val readInEdition = boundedArticles.count { it.idHash in readArticleIds }
    val allReadOrCapped = boundedArticles.isNotEmpty() &&
        (readInEdition >= boundedArticles.size || filteredArticles.size > boundedArticles.size)

    val allFavArticles = remember(activeArticles, activeFavSourceIds) {
        activeArticles.filter { it.sourceId in activeFavSourceIds }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Pinned in-app YouTube player card when a video is playing in video mode
        if (youtubeState.hasActiveSession && !youtubeState.isAudioOnly) {
            YouTubeInlinePlayerCard(
                youtubeState = youtubeState,
                isAttachedHere = isTabActive,
                showSkipControls = feedPlaylistState.isActive && feedPlaylistState.isPlaylistMode,
                onTogglePlayPause = onYouTubeTogglePlayPause,
                onToggleMute = onYouTubeToggleMute,
                onEnterFullscreen = onYouTubeEnterFullscreen,
                onSwitchAudioOnly = onYouTubeSwitchAudioOnly,
                onReload = onYouTubeReload,
                onClose = onYouTubeClose,
                onSkipPrev = onPlaylistSkipPrev,
                onSkipNext = onPlaylistSkipNext,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        // AI Daily Digest Hero Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenDigest)
                    .testTag("open_daily_digest_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "EDICIÓN EJECUTIVA",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = stringResource(R.string.press_digest_cta),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val favCount = activeFavSourceIds.size
                        Text(
                            text = if (favCount > 0) {
                                "Síntesis sobre tus $favCount fuentes favoritas y el tiempo."
                            } else {
                                "Elige tus favoritas con el icono de ajustes para enfocar tu resumen."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onOpenDigest,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("open_daily_digest_button")
                    ) {
                        Text("Abrir")
                    }
                }
            }
        }

        // Gmail & Outlook quick shortcuts
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.press_mail_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                EmailQuickLaunchRow(context = context)
            }
        }

        // Continuous Feed Playlist Card (Newspaper Audio + YouTube Video/Audio)
        if (activeArticles.isNotEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feed_playlist_hero_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.QueueMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.playlist_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Escucha prensa y YouTube en cola continua con anuncio del medio y título.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onStartFeedPlaylist(activeArticles, FeedPlaylistScope.ALL) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("playlist_play_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.playlist_play_all))
                            }
                            OutlinedButton(
                                onClick = { onStartFeedPlaylist(allFavArticles, FeedPlaylistScope.FAVORITES) },
                                enabled = allFavArticles.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("playlist_play_favorites_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (allFavArticles.isNotEmpty()) "${stringResource(R.string.playlist_play_favorites)} (${allFavArticles.size})"
                                    else stringResource(R.string.playlist_play_favorites)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Header row + add source + refresh
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Prensa y YouTube",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Edición de hoy · $readInEdition de ${boundedArticles.size} leídas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_press_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.press_refresh)
                        )
                    }
                }
                IconButton(
                    onClick = onManageSources,
                    modifier = Modifier.testTag("manage_feeds_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Gestionar fuentes y favoritas"
                    )
                }
                OutlinedButton(
                    onClick = onAddSource,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("add_feed_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Fuente", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = {
                    if (boundedArticles.isEmpty()) 0f
                    else (readInEdition.toFloat() / boundedArticles.size.toFloat()).coerceIn(0f, 1f)
                },
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
        }

        // Quick platform / outlet filter chips
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedSourceId == "ALL",
                        onClick = { selectedSourceId = "ALL"; extraShown = 0 },
                        label = { Text("Todas") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedSourceId == "FAVORITES",
                        onClick = { selectedSourceId = "FAVORITES"; extraShown = 0 },
                        label = {
                            Text(
                                if (activeFavSourceIds.isEmpty()) "Favoritas"
                                else "Favoritas (${activeFavSourceIds.size})"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (activeFavSourceIds.isNotEmpty()) Icons.Filled.Star
                                else Icons.Outlined.StarBorder,
                                contentDescription = null,
                                tint = if (activeFavSourceIds.isNotEmpty()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedSourceId == "YOUTUBE",
                        onClick = { selectedSourceId = "YOUTUBE"; extraShown = 0 },
                        label = { Text("YouTube") },
                        leadingIcon = {
                            SourceMicroBadge("YT", 0xFFCC2B24)
                        }
                    )
                }
                items(sources.filter { it.kind == FeedSourceKind.NEWSPAPER }, key = { it.id }) { source ->
                    val isFav = source.id in activeFavSourceIds
                    FilterChip(
                        selected = selectedSourceId == source.id,
                        onClick = { selectedSourceId = source.id; extraShown = 0 },
                        label = {
                            Text(if (isFav) "${source.name} ★" else source.name)
                        },
                        leadingIcon = {
                            SourceMicroBadge(source.shortBadge, source.accentColorHex)
                        }
                    )
                }
            }
        }

        when (uiState) {
            is PressUiState.Loading -> {
                item {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Cargando titulares reales…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            is PressUiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = uiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            OutlinedButton(onClick = onRefresh) {
                                Text("Reintentar")
                            }
                        }
                    }
                }
            }
            is PressUiState.Success -> {
                if (!uiState.partialError.isNullOrBlank()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.partialError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                if (boundedArticles.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (selectedSourceId == "FAVORITES" && activeFavSourceIds.isEmpty()) {
                                    "Aún no has marcado fuentes favoritas. Pulsa el icono de ajustes de fuentes arriba para elegir tus periódicos o canales."
                                } else {
                                    stringResource(R.string.press_empty_feed)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                } else {
                    items(boundedArticles, key = { it.idHash }) { article ->
                        val isRead = article.idHash in readArticleIds
                        val isSpeakingThis = feedPlaylistState.isActive &&
                            feedPlaylistState.currentItem?.idHash == article.idHash &&
                            feedPlaylistState.isPlaying
                        val isPlayingYtThis = youtubeState.hasActiveSession &&
                            youtubeState.activeArticle?.idHash == article.idHash &&
                            youtubeState.isPlaying
                        EditorialArticleCard(
                            article = article,
                            isRead = isRead,
                            isActiveAudio = isSpeakingThis,
                            isActiveVideo = isPlayingYtThis,
                            onOpen = {
                                onMarkRead(article)
                                if (article.sourceKind == FeedSourceKind.YOUTUBE) {
                                    onPlayYouTube(article)
                                } else {
                                    onOpenArticle(article)
                                }
                            },
                            onListen = { onListenArticle(article) },
                            onMarkRead = { onMarkRead(article) }
                        )
                    }

                    // Anti-doomscroll closing card
                    item {
                        AllCaughtUpCard(
                            hasMoreHidden = filteredArticles.size > boundedArticles.size,
                            allCompleted = readInEdition >= boundedArticles.size && boundedArticles.isNotEmpty(),
                            hiddenCount = (filteredArticles.size - boundedArticles.size).coerceAtLeast(0),
                            onShowFiveMore = { extraShown += 5 }
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun EditorialArticleCard(
    article: FeedArticle,
    isRead: Boolean,
    isActiveAudio: Boolean,
    isActiveVideo: Boolean,
    onOpen: () -> Unit,
    onListen: () -> Unit,
    onMarkRead: () -> Unit
) {
    val isHighlighted = isActiveAudio || isActiveVideo
    Surface(
        color = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        else MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isHighlighted) 1.5.dp else 1.dp,
            color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isRead && !isHighlighted) 0.68f else 1f)
            .clickable(onClick = onOpen)
            .testTag("article_card_${article.idHash.take(8)}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SourceMicroBadge(article.sourceShortBadge, article.sourceAccentHex)
                    Text(
                        text = article.sourceName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (article.sourceKind == FeedSourceKind.YOUTUBE) {
                        Icon(
                            imageVector = Icons.Outlined.PlayCircle,
                            contentDescription = "Vídeo de YouTube",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = article.publishedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (article.summary.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = article.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!article.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 92.dp, height = 74.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (article.sourceKind == FeedSourceKind.NEWSPAPER) {
                    TextButton(
                        onClick = onListen,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("listen_article_${article.idHash.take(8)}")
                    ) {
                        Icon(
                            imageVector = if (isActiveAudio) Icons.Filled.Pause else Icons.Outlined.Headphones,
                            contentDescription = null,
                            tint = if (isActiveAudio) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isActiveAudio) stringResource(R.string.press_pause_article)
                            else stringResource(R.string.press_listen_article),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isActiveAudio) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.secondary
                        )
                    }
                } else {
                    TextButton(
                        onClick = onOpen,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("watch_youtube_${article.idHash.take(8)}")
                    ) {
                        Icon(
                            imageVector = if (isActiveVideo) Icons.Filled.Pause else Icons.Outlined.PlayCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isActiveVideo) "Reproduciendo" else stringResource(R.string.yt_watch_in_app),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                TextButton(
                    onClick = onMarkRead,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (isRead) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isRead) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isRead) stringResource(R.string.press_marked_read)
                        else stringResource(R.string.press_mark_read),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isRead) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AllCaughtUpCard(
    hasMoreHidden: Boolean,
    allCompleted: Boolean,
    hiddenCount: Int,
    onShowFiveMore: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("all_caught_up_card")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_all_caught_up_1798039564852),
                contentDescription = "Ilustración editorial de edición completada",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = if (allCompleted) stringResource(R.string.press_all_caught_up_title)
                else "Fin de tu edición limitada",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.press_all_caught_up_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            if (hasMoreHidden) {
                OutlinedButton(
                    onClick = onShowFiveMore,
                    modifier = Modifier.testTag("show_more_news_button")
                ) {
                    Text("${stringResource(R.string.press_show_more)} ($hiddenCount disp.)")
                }
            }
        }
    }
}
