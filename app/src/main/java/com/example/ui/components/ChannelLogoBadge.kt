package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest

private data class BrandReplicaStyle(
    val bgStart: Color,
    val bgEnd: Color,
    val contentColor: Color,
    val label: String,
    val fontSizeSp: Float,
    val isCircleInner: Boolean = false,
    val isItalic: Boolean = false,
    val useWhiteBackdrop: Boolean = false
)

/**
 * Displays the broadcaster's real official raster logo loaded via Coil when available,
 * seamlessly backed by a faithful brand-colored stylized emblem replica while loading,
 * offline, or when a station has no remote logo URL.
 */
@Composable
fun ChannelLogoBadge(
    channelId: String?,
    name: String,
    badgeShort: String,
    accentColorHex: Long,
    logoUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    cornerRadius: Dp = 13.dp
) {
    val isPreview = LocalInspectionMode.current
    val validUrl = logoUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
    var imageLoaded by remember(validUrl) { mutableStateOf(false) }

    val shape = RoundedCornerShape(cornerRadius)
    val replica = remember(channelId, badgeShort, accentColorHex) {
        buildBrandReplica(channelId, badgeShort, accentColorHex)
    }

    val containerColor = if (imageLoaded && validUrl != null) {
        Color.White
    } else if (replica.useWhiteBackdrop) {
        Color.White
    } else {
        Color.Transparent
    }

    val borderStroke = if (imageLoaded && validUrl != null) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    } else if (replica.useWhiteBackdrop) {
        BorderStroke(1.dp, replica.bgStart.copy(alpha = 0.25f))
    } else {
        null
    }

    Surface(
        color = containerColor,
        shape = shape,
        border = borderStroke,
        modifier = modifier.size(size)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            if (!imageLoaded || validUrl == null || isPreview) {
                BrandReplicaEmblem(replica = replica, shape = shape)
            }

            if (!isPreview && validUrl != null) {
                val context = LocalContext.current
                val imageRequest = remember(context, validUrl) {
                    ImageRequest.Builder(context)
                        .data(validUrl)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = "Logo de $name",
                    contentScale = ContentScale.Fit,
                    onSuccess = { imageLoaded = true },
                    onError = { imageLoaded = false },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (imageLoaded) 2.dp else 0.dp)
                        .clip(RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(4.dp)))
                )
            }
        }
    }
}

@Composable
private fun BrandReplicaEmblem(
    replica: BrandReplicaStyle,
    shape: RoundedCornerShape
) {
    val brush = Brush.linearGradient(listOf(replica.bgStart, replica.bgEnd))
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = if (replica.useWhiteBackdrop) {
                    Brush.linearGradient(listOf(Color.White, Color.White))
                } else {
                    brush
                },
                shape = shape
            )
    ) {
        if (replica.isCircleInner) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize(0.76f)
                    .clip(CircleShape)
                    .background(brush)
            ) {
                Text(
                    text = replica.label,
                    color = replica.contentColor,
                    fontSize = replica.fontSizeSp.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontStyle = if (replica.isItalic) FontStyle.Italic else FontStyle.Normal,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    lineHeight = (replica.fontSizeSp + 2f).sp
                )
            }
        } else {
            Text(
                text = replica.label,
                color = replica.contentColor,
                fontSize = replica.fontSizeSp.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = if (replica.isItalic) FontStyle.Italic else FontStyle.Normal,
                maxLines = 1,
                textAlign = TextAlign.Center,
                letterSpacing = if (replica.label.length >= 4) (-0.5).sp else 0.sp,
                lineHeight = (replica.fontSizeSp + 2f).sp
            )
        }
    }
}

private fun buildBrandReplica(
    channelId: String?,
    badgeShort: String,
    accentColorHex: Long
): BrandReplicaStyle {
    return when (channelId) {
        // RTVE family
        "rtve_la1" -> BrandReplicaStyle(
            bgStart = Color(0xFF0055A4), bgEnd = Color(0xFF1D7FE0),
            contentColor = Color.White, label = "1", fontSizeSp = 22f
        )
        "rtve_la2" -> BrandReplicaStyle(
            bgStart = Color(0xFF008E8C), bgEnd = Color(0xFF00B4A2),
            contentColor = Color.White, label = "2", fontSizeSp = 22f
        )
        "rtve_24h" -> BrandReplicaStyle(
            bgStart = Color(0xFFB71C1C), bgEnd = Color(0xFFE53935),
            contentColor = Color.White, label = "24h", fontSizeSp = 13f
        )
        "rtve_tdp" -> BrandReplicaStyle(
            bgStart = Color(0xFFE65100), bgEnd = Color(0xFFFB8C00),
            contentColor = Color.White, label = "tdp", fontSizeSp = 13f, isItalic = true
        )
        "rtve_clan" -> BrandReplicaStyle(
            bgStart = Color(0xFF6A1B9A), bgEnd = Color(0xFFAB47BC),
            contentColor = Color.White, label = "clan", fontSizeSp = 12f
        )
        "rne_1", "rne_accesible_tv" -> BrandReplicaStyle(
            bgStart = Color(0xFFC62828), bgEnd = Color(0xFFEF5350),
            contentColor = Color.White, label = "rne", fontSizeSp = 13f
        )
        "rne_3" -> BrandReplicaStyle(
            bgStart = Color(0xFF141414), bgEnd = Color(0xFF333333),
            contentColor = Color(0xFFFFD600), label = "R3", fontSizeSp = 15f
        )
        "rne_4" -> BrandReplicaStyle(
            bgStart = Color(0xFFD81B60), bgEnd = Color(0xFFAD1457),
            contentColor = Color.White, label = "R4", fontSizeSp = 15f
        )
        "rne_5" -> BrandReplicaStyle(
            bgStart = Color(0xFFE65100), bgEnd = Color(0xFFBF360C),
            contentColor = Color.White, label = "R5", fontSizeSp = 15f
        )
        "rne_exterior" -> BrandReplicaStyle(
            bgStart = Color(0xFF4A148C), bgEnd = Color(0xFF7B1FA2),
            contentColor = Color.White, label = "REE", fontSizeSp = 12f
        )
        "rne_clasica" -> BrandReplicaStyle(
            bgStart = Color(0xFF1F3A5F), bgEnd = Color(0xFF365573),
            contentColor = Color.White, label = "RC", fontSizeSp = 14f
        )

        // Major Spanish radio networks
        "cadena_ser" -> BrandReplicaStyle(
            bgStart = Color(0xFFFBC02D), bgEnd = Color(0xFFFFD54F),
            contentColor = Color(0xFF1A1A1A), label = "SER", fontSizeSp = 13f
        )
        "cope" -> BrandReplicaStyle(
            bgStart = Color(0xFF005DAA), bgEnd = Color(0xFF0288D1),
            contentColor = Color.White, label = "COPE", fontSizeSp = 11f
        )
        "onda_cero" -> BrandReplicaStyle(
            bgStart = Color(0xFF007A33), bgEnd = Color(0xFF2E7D32),
            contentColor = Color.White, label = "O", fontSizeSp = 20f, isCircleInner = true, useWhiteBackdrop = true
        )
        "esradio" -> BrandReplicaStyle(
            bgStart = Color(0xFF0D2D52), bgEnd = Color(0xFF1F4E79),
            contentColor = Color.White, label = "esR", fontSizeSp = 13f
        )
        "los40" -> BrandReplicaStyle(
            bgStart = Color(0xFF1C1C2E), bgEnd = Color(0xFF8E24AA),
            contentColor = Color.White, label = "40", fontSizeSp = 18f, isCircleInner = true
        )
        "los40_classic" -> BrandReplicaStyle(
            bgStart = Color(0xFF311B92), bgEnd = Color(0xFF5E35B1),
            contentColor = Color.White, label = "40C", fontSizeSp = 12f
        )
        "los40_dance" -> BrandReplicaStyle(
            bgStart = Color(0xFF00695C), bgEnd = Color(0xFF00BFA5),
            contentColor = Color.White, label = "40D", fontSizeSp = 12f
        )
        "los40_urban" -> BrandReplicaStyle(
            bgStart = Color(0xFFBF360C), bgEnd = Color(0xFFFF6D00),
            contentColor = Color.White, label = "40U", fontSizeSp = 12f
        )
        "cadena_100" -> BrandReplicaStyle(
            bgStart = Color(0xFF0077B6), bgEnd = Color(0xFF00B4D8),
            contentColor = Color.White, label = "100", fontSizeSp = 13f
        )
        "cadena_dial" -> BrandReplicaStyle(
            bgStart = Color(0xFF1B5E20), bgEnd = Color(0xFF43A047),
            contentColor = Color.White, label = "DIAL", fontSizeSp = 11f
        )
        "kiss_fm" -> BrandReplicaStyle(
            bgStart = Color(0xFFAD1457), bgEnd = Color(0xFFE91E63),
            contentColor = Color.White, label = "KISS", fontSizeSp = 11f
        )
        "hit_fm" -> BrandReplicaStyle(
            bgStart = Color(0xFFC62828), bgEnd = Color(0xFFFF5252),
            contentColor = Color.White, label = "HIT", fontSizeSp = 13f
        )
        "rock_fm" -> BrandReplicaStyle(
            bgStart = Color(0xFF1A1A1A), bgEnd = Color(0xFF424242),
            contentColor = Color(0xFFFFD54F), label = "ROCK", fontSizeSp = 10.5f
        )
        "radio_marca" -> BrandReplicaStyle(
            bgStart = Color(0xFFC62828), bgEnd = Color(0xFFD32F2F),
            contentColor = Color.White, label = "M", fontSizeSp = 20f
        )
        "rac1" -> BrandReplicaStyle(
            bgStart = Color(0xFF0D1B4C), bgEnd = Color(0xFF1A237E),
            contentColor = Color.White, label = "RAC1", fontSizeSp = 10.5f
        )

        // Major TV channels
        "trece" -> BrandReplicaStyle(
            bgStart = Color(0xFF004D40), bgEnd = Color(0xFF00897B),
            contentColor = Color.White, label = "13", fontSizeSp = 18f
        )
        "real_madrid_tv" -> BrandReplicaStyle(
            bgStart = Color(0xFF0D47A1), bgEnd = Color(0xFF1565C0),
            contentColor = Color(0xFFFFD54F), label = "RMTV", fontSizeSp = 10.5f
        )
        "top_barca" -> BrandReplicaStyle(
            bgStart = Color(0xFF004D98), bgEnd = Color(0xFFA50044),
            contentColor = Color(0xFFEDBB00), label = "FCB", fontSizeSp = 13f
        )
        "tv3_cat" -> BrandReplicaStyle(
            bgStart = Color(0xFFD32F2F), bgEnd = Color(0xFFB71C1C),
            contentColor = Color.White, label = "TV3", fontSizeSp = 13f
        )
        "el_pais_tv" -> BrandReplicaStyle(
            bgStart = Color(0xFF0F2D59), bgEnd = Color(0xFF1B4E8A),
            contentColor = Color.White, label = "EP", fontSizeSp = 15f
        )
        "euronews_es" -> BrandReplicaStyle(
            bgStart = Color(0xFF003B71), bgEnd = Color(0xFF0288D1),
            contentColor = Color.White, label = "en", fontSizeSp = 16f
        )
        "web_antena_3" -> BrandReplicaStyle(
            bgStart = Color(0xFFE65100), bgEnd = Color(0xFFFF8F00),
            contentColor = Color.White, label = "A3", fontSizeSp = 16f
        )
        "web_lasexta" -> BrandReplicaStyle(
            bgStart = Color(0xFF1B5E20), bgEnd = Color(0xFF43A047),
            contentColor = Color.White, label = "6", fontSizeSp = 22f
        )
        "web_neox" -> BrandReplicaStyle(
            bgStart = Color(0xFFF9A825), bgEnd = Color(0xFFFFD54F),
            contentColor = Color(0xFF1A1A1A), label = "NEOX", fontSizeSp = 11f
        )
        "web_nova" -> BrandReplicaStyle(
            bgStart = Color(0xFFAD1457), bgEnd = Color(0xFFEC407A),
            contentColor = Color.White, label = "NOVA", fontSizeSp = 11f
        )
        "web_mega" -> BrandReplicaStyle(
            bgStart = Color(0xFF14181D), bgEnd = Color(0xFF37474F),
            contentColor = Color(0xFFFFB300), label = "MEGA", fontSizeSp = 10.5f
        )
        "web_atreseries" -> BrandReplicaStyle(
            bgStart = Color(0xFF1565C0), bgEnd = Color(0xFF42A5F5),
            contentColor = Color.White, label = "A3S", fontSizeSp = 13f
        )
        "web_telecinco" -> BrandReplicaStyle(
            bgStart = Color(0xFF0277BD), bgEnd = Color(0xFF00A8FF),
            contentColor = Color.White, label = "5", fontSizeSp = 22f, isCircleInner = true
        )
        "web_cuatro" -> BrandReplicaStyle(
            bgStart = Color(0xFFB71C1C), bgEnd = Color(0xFFE53935),
            contentColor = Color.White, label = "4", fontSizeSp = 22f, isCircleInner = true
        )
        "web_boing" -> BrandReplicaStyle(
            bgStart = Color(0xFF1976D2), bgEnd = Color(0xFF42A5F5),
            contentColor = Color(0xFFFFEB3B), label = "BOIN", fontSizeSp = 11f
        )
        "web_dmax" -> BrandReplicaStyle(
            bgStart = Color(0xFF1B5E20), bgEnd = Color(0xFF2E7D32),
            contentColor = Color.White, label = "DMAX", fontSizeSp = 10.5f
        )
        "web_dkiss" -> BrandReplicaStyle(
            bgStart = Color(0xFFC2185B), bgEnd = Color(0xFFF06292),
            contentColor = Color.White, label = "DKIS", fontSizeSp = 10.5f
        )
        "web_ten" -> BrandReplicaStyle(
            bgStart = Color(0xFF00695C), bgEnd = Color(0xFF26A69A),
            contentColor = Color.White, label = "TEN", fontSizeSp = 13f
        )

        else -> {
            val base = Color(accentColorHex)
            val short = badgeShort.take(4)
            val fontSize = when {
                short.length <= 2 -> 15f
                short.length == 3 -> 12.5f
                else -> 10.5f
            }
            BrandReplicaStyle(
                bgStart = base,
                bgEnd = base.copy(alpha = 0.78f),
                contentColor = Color.White,
                label = short,
                fontSizeSp = fontSize
            )
        }
    }
}
