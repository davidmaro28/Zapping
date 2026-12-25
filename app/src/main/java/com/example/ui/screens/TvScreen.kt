package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.LiveTv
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.MediaChannel
import com.example.media.PlaybackControllerHolder
import com.example.ui.components.ChannelLogoBadge
import com.example.ui.components.LivePulseBadge
import java.text.Collator
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun TvScreen(
    channels: List<MediaChannel>,
    favoriteIds: List<String>,
    isLoadingList: Boolean,
    onRefreshList: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onReorderFavorites: (List<String>) -> Unit,
    onAddCustomTv: () -> Unit,
    onDeleteCustomTv: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var selectedCategory by remember { mutableStateOf("Todos") }
    var activeChannel by remember { mutableStateOf<MediaChannel?>(channels.firstOrNull()) }
    var isMuted by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }

    val exoPlayer = remember(context) {
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) PulsoDiario/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSourceFactory))
            .build()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playerError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = "Señal no disponible ahora (${error.errorCodeName})."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(activeChannel) {
        val ch = activeChannel ?: return@LaunchedEffect
        // Pause background radio automatically so audio never overlaps with live TV.
        PlaybackControllerHolder.pauseForTv()
        playerError = null
        isBuffering = true
        val builder = MediaItem.Builder().setUri(ch.streamUrl.toUri())
        if (ch.streamUrl.contains(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        exoPlayer.setMediaItem(builder.build())
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(isFullscreen) {
        activity?.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
    }

    val spanishCollator = remember {
        Collator.getInstance(Locale("es", "ES")).apply { strength = Collator.PRIMARY }
    }
    val nameComparator = remember(spanishCollator) {
        Comparator<MediaChannel> { a, b -> spanishCollator.compare(a.name, b.name) }
    }

    val categories = remember(channels) {
        val preferredOrder = listOf("Generalistas", "Informativos", "Deportes", "Infantil", "Autonómicas", "IPTV")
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

    if (isFullscreen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = { isFullscreen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FullscreenExit,
                    contentDescription = stringResource(R.string.tv_exit_fullscreen),
                    tint = Color.White
                )
            }
        }
        return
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
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = true
                                }
                            },
                            update = { view ->
                                if (view.player !== exoPlayer) view.player = exoPlayer
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (isBuffering && playerError == null) {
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
                                    text = playerError.orEmpty(),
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
                                OutlinedButton(
                                    onClick = {
                                        activeChannel?.let { ch ->
                                            playerError = null
                                            isBuffering = true
                                            val retryBuilder = MediaItem.Builder().setUri(ch.streamUrl.toUri())
                                            if (ch.streamUrl.contains(".m3u8", ignoreCase = true)) {
                                                retryBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                                            }
                                            exoPlayer.setMediaItem(retryBuilder.build())
                                            exoPlayer.prepare()
                                            exoPlayer.playWhenReady = true
                                        }
                                    }
                                ) {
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
                        IconButton(onClick = { isMuted = !isMuted }) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Outlined.VolumeOff
                                else Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = if (isMuted) stringResource(R.string.tv_unmute)
                                else stringResource(R.string.tv_mute)
                            )
                        }
                        IconButton(
                            onClick = { isFullscreen = true },
                            modifier = Modifier.testTag("tv_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fullscreen,
                                contentDescription = stringResource(R.string.tv_fullscreen)
                            )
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
        // Channel directory header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Canales en abierto",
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
                val accent = Color(channel.accentColorHex)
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
                        .clickable { activeChannel = channel }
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
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
