package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.MediaChannel
import com.example.media.RadioPlaybackState
import com.example.ui.components.ChannelLogoBadge
import com.example.ui.components.LivePulseBadge

import java.text.Collator
import java.util.Locale

private enum class RadioFilter(val label: String) {
    ALL("Todas"),
    FAVORITES("Favoritas"),
    NEWS("Noticias"),
    MUSIC("Música"),
    SPORTS("Deportes"),
    CULTURE("Cultura"),
    REGIONAL("Autonómicas"),
    CUSTOM("Propias")
}

private fun matchesFilter(station: MediaChannel, filter: RadioFilter, favoriteIds: List<String>): Boolean {
    return when (filter) {
        RadioFilter.ALL -> true
        RadioFilter.FAVORITES -> station.id in favoriteIds
        RadioFilter.NEWS -> station.category.equals("Noticias", ignoreCase = true) ||
            station.category.contains("Info", ignoreCase = true)
        RadioFilter.MUSIC -> station.category.contains("Músic", ignoreCase = true)
        RadioFilter.SPORTS -> station.category.contains("Deport", ignoreCase = true)
        RadioFilter.CULTURE -> station.category.contains("Cultur", ignoreCase = true)
        RadioFilter.REGIONAL -> station.category.contains("Auton", ignoreCase = true)
        RadioFilter.CUSTOM -> station.customDocId != null
    }
}

@Composable
fun RadioScreen(
    stations: List<MediaChannel>,
    favoriteIds: List<String>,
    playbackState: RadioPlaybackState,
    onPlayStation: (MediaChannel) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onReorderFavorites: (List<String>) -> Unit,
    onAddCustomRadio: () -> Unit,
    onDeleteCustomRadio: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(RadioFilter.ALL) }
    val spanishCollator = remember {
        Collator.getInstance(Locale("es", "ES")).apply { strength = Collator.PRIMARY }
    }
    val nameComparator = remember(spanishCollator) {
        Comparator<MediaChannel> { a, b -> spanishCollator.compare(a.name, b.name) }
    }

    val filterCounts = remember(stations, favoriteIds) {
        RadioFilter.entries.associateWith { filter ->
            stations.count { matchesFilter(it, filter, favoriteIds) }
        }
    }

    val filteredStations = remember(stations, favoriteIds, selectedFilter, nameComparator) {
        if (selectedFilter == RadioFilter.FAVORITES) {
            val byId = stations.associateBy { it.id }
            favoriteIds.mapNotNull { byId[it] }
        } else {
            stations
                .filter { matchesFilter(it, selectedFilter, favoriteIds) }
                .sortedWith(nameComparator)
        }
    }

    val orderedFavoriteIds = remember(stations, favoriteIds) {
        val byId = stations.associateBy { it.id }
        favoriteIds.mapNotNull { id -> byId[id]?.id }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RadioHeroPlayerCard(
                playbackState = playbackState,
                onTogglePlayPause = onTogglePlayPause,
                onStop = onStop,
                onQuickStartFirst = {
                    val byId = stations.associateBy { it.id }
                    favoriteIds.firstNotNullOfOrNull { byId[it] }?.let(onPlayStation)
                        ?: stations.firstOrNull()?.let(onPlayStation)
                }
            )
        }

        if (!playbackState.errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = playbackState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Text(
                    text = "Dial de emisoras",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedButton(
                    onClick = onAddCustomRadio,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("add_radio_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Añadir", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(RadioFilter.entries) { filter ->
                    val count = filterCounts[filter] ?: 0
                    val chipLabel = if (filter == RadioFilter.CUSTOM && count == 0) {
                        filter.label
                    } else {
                        "${filter.label} ($count)"
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(chipLabel) },
                        modifier = Modifier.testTag("radio_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (filteredStations.isNotEmpty()) {
            item {
                val summary = when (selectedFilter) {
                    RadioFilter.ALL -> "${filteredStations.size} emisoras · Orden alfabético (A–Z)"
                    RadioFilter.FAVORITES -> "${filteredStations.size} favoritas · Tu orden (la 1.ª suena al iniciar)"
                    else -> "${selectedFilter.label} · ${filteredStations.size} emisoras"
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }

        if (filteredStations.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Radio,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = when (selectedFilter) {
                                RadioFilter.FAVORITES -> stringResource(R.string.radio_empty_favorites)
                                RadioFilter.CUSTOM -> stringResource(R.string.radio_empty_custom)
                                else -> "No hay emisoras en esta categoría."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredStations, key = { it.id }) { station ->
                val isCurrent = playbackState.activeStationId == station.id && playbackState.hasActiveSession
                val favIndex = orderedFavoriteIds.indexOf(station.id)
                val showReorder = selectedFilter == RadioFilter.FAVORITES && orderedFavoriteIds.size > 1
                RadioStationCard(
                    station = station,
                    isFavorite = station.id in favoriteIds,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && playbackState.isPlaying,
                    isBuffering = isCurrent && playbackState.isBuffering,
                    showCategory = selectedFilter == RadioFilter.ALL || selectedFilter == RadioFilter.FAVORITES,
                    canMoveUp = showReorder && favIndex > 0,
                    canMoveDown = showReorder && favIndex in 0 until orderedFavoriteIds.lastIndex,
                    showReorderControls = showReorder,
                    onMoveUp = {
                        if (favIndex > 0) {
                            val mutable = orderedFavoriteIds.toMutableList()
                            val tmp = mutable[favIndex - 1]
                            mutable[favIndex - 1] = mutable[favIndex]
                            mutable[favIndex] = tmp
                            onReorderFavorites(mutable)
                        }
                    },
                    onMoveDown = {
                        if (favIndex in 0 until orderedFavoriteIds.lastIndex) {
                            val mutable = orderedFavoriteIds.toMutableList()
                            val tmp = mutable[favIndex + 1]
                            mutable[favIndex + 1] = mutable[favIndex]
                            mutable[favIndex] = tmp
                            onReorderFavorites(mutable)
                        }
                    },
                    onClick = {
                        if (isCurrent) onTogglePlayPause() else onPlayStation(station)
                    },
                    onToggleFavorite = { onToggleFavorite(station.id) },
                    onDelete = station.customDocId?.let { docId -> { onDeleteCustomRadio(docId) } }
                )
            }
        }
    }
}

@Composable
private fun RadioHeroPlayerCard(
    playbackState: RadioPlaybackState,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onQuickStartFirst: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 2.dp,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_radio_hero_clean_1798106099283)
                } else {
                    null
                }
                AsyncImage(
                    model = R.drawable.img_radio_hero_clean_1798106099283,
                    contentDescription = "Estudio de radio en directo",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.08f),
                                    Color.Black.copy(alpha = 0.68f)
                                )
                            )
                        )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    if (playbackState.isPlaying || playbackState.isBuffering) {
                        LivePulseBadge(
                            label = if (playbackState.isBuffering) "CONECTANDO"
                            else stringResource(R.string.radio_live_badge)
                        )
                    } else {
                        Surface(
                            color = Color.Black.copy(alpha = 0.48f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "RADIO EN DIRECTO",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    if (playbackState.hasActiveSession) {
                        ChannelLogoBadge(
                            channelId = playbackState.activeStationId,
                            name = playbackState.stationName,
                            badgeShort = playbackState.badgeShort,
                            accentColorHex = playbackState.accentColorHex,
                            logoUrl = playbackState.logoUrl,
                            size = 44.dp,
                            cornerRadius = 12.dp
                        )
                    }
                    Column {
                        Text(
                            text = if (playbackState.hasActiveSession) playbackState.stationName
                            else "Tu radio",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (playbackState.hasActiveSession && playbackState.stationSubtitle.isNotBlank()) {
                            Text(
                                text = playbackState.stationSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            imageVector = Icons.Outlined.LockClock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.radio_background_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (playbackState.hasActiveSession) {
                            IconButton(
                                onClick = onStop,
                                modifier = Modifier.testTag("hero_radio_stop")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = stringResource(R.string.radio_stop),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        FilledIconButton(
                            onClick = {
                                if (playbackState.hasActiveSession) onTogglePlayPause()
                                else onQuickStartFirst()
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("hero_radio_play_pause")
                        ) {
                            if (playbackState.isBuffering) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (playbackState.isPlaying) stringResource(R.string.radio_pause)
                                    else stringResource(R.string.radio_play)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioStationCard(
    station: MediaChannel,
    isFavorite: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    showCategory: Boolean,
    showReorderControls: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val accent = Color(station.accentColorHex)
    Surface(
        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("radio_station_card_${station.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
        ) {
            ChannelLogoBadge(
                channelId = station.id,
                name = station.name,
                badgeShort = station.badgeShort,
                accentColorHex = station.accentColorHex,
                logoUrl = station.logoUrl,
                size = 46.dp,
                cornerRadius = 13.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isCurrent && isPlaying -> "Sonando ahora · ${station.category}"
                        showCategory -> "${station.category} · ${station.subtitle}"
                        else -> station.subtitle
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrent && isPlaying) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showReorderControls) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    modifier = Modifier.testTag("radio_move_up_${station.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowUpward,
                        contentDescription = "Subir en favoritas",
                        tint = if (canMoveUp) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    modifier = Modifier.testTag("radio_move_down_${station.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowDownward,
                        contentDescription = "Bajar en favoritas",
                        tint = if (canMoveDown) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("fav_radio_${station.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isFavorite) "Quitar de favoritas" else "Marcar como favorita",
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.dialog_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrent) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = if (isCurrent) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
