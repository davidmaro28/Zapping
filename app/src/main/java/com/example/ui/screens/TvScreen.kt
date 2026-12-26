package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.Intent
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.core.net.toUri
import com.example.R
import com.example.data.model.MediaChannel
import com.example.media.TvPlaybackHolder
import com.example.media.TvPlaybackState
import com.example.media.WebTvState
import com.example.ui.components.ChannelLogoBadge
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.TvVideoSurface
import com.example.ui.components.WebTvSurface
import java.text.Collator
import java.util.Locale

@Composable
fun TvScreen(
    channels: List<MediaChannel>,
    favoriteIds: List<String>,
    tvState: TvPlaybackState,
    webTvState: WebTvState,
    isTabActive: Boolean,
    isLoadingList: Boolean,
    onSelectChannel: (MediaChannel) -> Unit,
    onRetry: () -> Unit,
    onToggleMute: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onWebToggleVideoFocus: () -> Unit,
    onWebReload: () -> Unit,
    onWebClearSession: () -> Unit,
    onRefreshList: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onReorderFavorites: (List<String>) -> Unit,
    onAddCustomTv: () -> Unit,
    onDeleteCustomTv: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val exoPlayer = remember(context) { TvPlaybackHolder.ensurePlayer(context) }
    var selectedCategory by remember { mutableStateOf("Todos") }

    // Auto-start first favorite open-air HLS channel when entering TV with no active stream.
    LaunchedEffect(channels, isTabActive) {
        if (isTabActive && !tvState.hasActiveSession && !webTvState.hasActiveSession && channels.isNotEmpty()) {
            val openAir = channels.filterNot { it.isWebChannel }
            val byId = openAir.associateBy { it.id }
            val initial = favoriteIds.firstNotNullOfOrNull { byId[it] } ?: openAir.firstOrNull()
            if (initial != null) {
                onSelectChannel(initial)
            }
        }
    }

    val isWebActive = webTvState.hasActiveSession
    val activeChannel = if (isWebActive) webTvState.activeChannel else tvState.activeChannel
    val isBuffering = if (isWebActive) webTvState.isLoading else tvState.isBuffering
    val playerError = if (isWebActive) null else tvState.errorMessage
    val isMuted = if (isWebActive) webTvState.isMuted else tvState.isMuted

    val spanishCollator = remember {
        Collator.getInstance(Locale("es", "ES")).apply { strength = Collator.PRIMARY }
    }
    val nameComparator = remember(spanishCollator) {
        Comparator<MediaChannel> { a, b -> spanishCollator.compare(a.name, b.name) }
    }

    val categories = remember(channels) {
        val preferredOrder = listOf(
            "Generalistas",
            "Con sesión",
            "Informativos",
            "Deportes",
            "Entretenimiento",
            "Infantil",
            "Autonómicas",
            "IPTV"
        )
        val dynamic = channels.map { it.category }.distinct().sortedWith { a, b ->
            val ia = preferredOrder.indexOf(a).let { if (it == -1) Int.MAX_VALUE else it }
            val ib = preferredOrder.indexOf(b).let { if (it == -1) Int.MAX_VALUE else it }
            if (ia != ib) ia.compareTo(ib) else spanishCollator.compare(a, b)
        }
        listOf("Todos", "Favoritos") + dynamic
    }

    val categoryCounts = remember(channels, favoriteIds, categories) {
        categories.associateWith { cat ->
            when (cat) {
                "Todos" -> channels.size
                "Favoritos" -> channels.count { it.id in favoriteIds }
                else -> channels.count { it.category == cat }
            }
        }
    }

    val filteredChannels = remember(channels, favoriteIds, selectedCategory, nameComparator) {
        when (selectedCategory) {
            "Todos" -> channels.sortedWith(nameComparator)
            "Favoritos" -> {
                val byId = channels.associateBy { it.id }
                favoriteIds.mapNotNull { byId[it] }
            }
            else -> channels.filter { it.category == selectedCategory }.sortedWith(nameComparator)
        }
    }

    val orderedFavoriteIds = remember(channels, favoriteIds) {
        val byId = channels.associateBy { it.id }
        favoriteIds.mapNotNull { id -> byId[id]?.id }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Pinned live TV player card (stays visible while scrolling channels)
        Surface(
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp)
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black)
                ) {
                    if (isTabActive) {
                        if (isWebActive) {
                            WebTvSurface(
                                webTvState = webTvState,
                                forceVideoFocus = webTvState.isVideoFocused,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            TvVideoSurface(
                                exoPlayer = exoPlayer,
                                showController = true,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    if (isWebActive && webTvState.progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { webTvState.progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        )
                    } else if (!isWebActive && isBuffering && playerError == null) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    if (!playerError.isNullOrBlank()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                                .padding(16.dp)
                        ) {
                            Text(
                                text = playerError,
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.tv_error_hint),
                                color = Color.White.copy(alpha = 0.75f),
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(onClick = onRetry) {
                                Text(stringResource(R.string.tv_retry), color = Color.White)
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    activeChannel?.let { current ->
                        ChannelLogoBadge(
                            channelId = current.id,
                            name = current.name,
                            badgeShort = current.badgeShort,
                            accentColorHex = current.accentColorHex,
                            logoUrl = current.logoUrl,
                            size = 38.dp,
                            cornerRadius = 10.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = activeChannel?.name ?: stringResource(R.string.tv_title),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (activeChannel != null && playerError == null) {
                                LivePulseBadge("VIVO")
                            }
                        }
                        Text(
                            text = activeChannel?.subtitle ?: stringResource(R.string.tv_select_prompt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onToggleMute) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff
                            else Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = if (isMuted) stringResource(R.string.tv_unmute)
                            else stringResource(R.string.tv_mute)
                        )
                    }
                    IconButton(
                        onClick = onEnterFullscreen,
                        modifier = Modifier.testTag("tv_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fullscreen,
                            contentDescription = stringResource(R.string.tv_fullscreen)
                        )
                    }
                }

                if (isWebActive) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        TextButton(
                            onClick = onWebToggleVideoFocus,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("web_tv_focus_button")
                        ) {
                            Icon(
                                imageVector = if (webTvState.isVideoFocused) Icons.Outlined.Language
                                else Icons.Outlined.AspectRatio,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (webTvState.isVideoFocused) "Ver web" else "Ajustar vídeo",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onWebReload) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Recargar",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = onWebClearSession) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = "Borrar sesión local",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            activeChannel?.streamUrl?.let { url ->
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.OpenInBrowser,
                                        contentDescription = "Abrir en navegador",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Scrollable channel directory below pinned player
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Canales de TV",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onRefreshList) {
                            if (isLoadingList) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.tv_refresh_list))
                            }
                        }
                        OutlinedButton(
                            onClick = onAddCustomTv,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("add_tv_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("IPTV", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { category ->
                        val count = categoryCounts[category] ?: 0
                        val label = if (category == "Favoritos" && count == 0) category else "$category ($count)"
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (filteredChannels.isNotEmpty()) {
                item {
                    val summary = when (selectedCategory) {
                        "Todos" -> "${filteredChannels.size} canales · Orden alfabético (A–Z)"
                        "Favoritos" -> "${filteredChannels.size} favoritos · Tu orden"
                        else -> "$selectedCategory · ${filteredChannels.size} canales"
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }

            if (filteredChannels.isEmpty()) {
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
                            Icon(Icons.Outlined.LiveTv, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("No hay canales en este filtro.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            } else {
                items(filteredChannels, key = { it.id }) { channel ->
                    val isSelected = activeChannel?.id == channel.id
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectChannel(channel) }
                            .testTag("tv_channel_${channel.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
                        ) {
                            ChannelLogoBadge(
                                channelId = channel.id,
                                name = channel.name,
                                badgeShort = channel.badgeShort,
                                accentColorHex = channel.accentColorHex,
                                logoUrl = channel.logoUrl,
                                size = 44.dp,
                                cornerRadius = 12.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = channel.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (channel.isWebChannel) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = "Requiere sesión web local",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (selectedCategory == "Todos" || selectedCategory == "Favoritos") {
                                        "${channel.category} · ${channel.subtitle}"
                                    } else {
                                        channel.subtitle
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val favIndex = orderedFavoriteIds.indexOf(channel.id)
                            val showReorder = selectedCategory == "Favoritos" && orderedFavoriteIds.size > 1
                            if (showReorder) {
                                IconButton(
                                    onClick = {
                                        if (favIndex > 0) {
                                            val mutable = orderedFavoriteIds.toMutableList()
                                            val tmp = mutable[favIndex - 1]
                                            mutable[favIndex - 1] = mutable[favIndex]
                                            mutable[favIndex] = tmp
                                            onReorderFavorites(mutable)
                                        }
                                    },
                                    enabled = favIndex > 0,
                                    modifier = Modifier.testTag("tv_move_up_${channel.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowUpward,
                                        contentDescription = "Subir en favoritos",
                                        tint = if (favIndex > 0) MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (favIndex in 0 until orderedFavoriteIds.lastIndex) {
                                            val mutable = orderedFavoriteIds.toMutableList()
                                            val tmp = mutable[favIndex + 1]
                                            mutable[favIndex + 1] = mutable[favIndex]
                                            mutable[favIndex] = tmp
                                            onReorderFavorites(mutable)
                                        }
                                    },
                                    enabled = favIndex in 0 until orderedFavoriteIds.lastIndex,
                                    modifier = Modifier.testTag("tv_move_down_${channel.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowDownward,
                                        contentDescription = "Bajar en favoritos",
                                        tint = if (favIndex in 0 until orderedFavoriteIds.lastIndex) MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { onToggleFavorite(channel.id) }) {
                                Icon(
                                    imageVector = if (channel.id in favoriteIds) Icons.Filled.Favorite
                                    else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Favorito",
                                    tint = if (channel.id in favoriteIds) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            channel.customDocId?.let { docId ->
                                IconButton(onClick = { onDeleteCustomTv(docId) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.dialog_delete),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
