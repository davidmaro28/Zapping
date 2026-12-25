package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val EditorialLightColorScheme = lightColorScheme(
    primary = VermilionPrimary,
    onPrimary = Color.White,
    primaryContainer = VermilionContainer,
    onPrimaryContainer = VermilionOnContainer,
    secondary = SageSecondary,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = SageOnContainer,
    tertiary = SlateTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = SlateOnContainer,
    background = IvoryPaper,
    onBackground = CharcoalInk,
    surface = IvoryPaper,
    onSurface = CharcoalInk,
    surfaceVariant = CreamSurface,
    onSurfaceVariant = WarmGraphite,
    surfaceContainerLowest = PureBone,
    surfaceContainerLow = Color(0xFFF7F2EA),
    surfaceContainer = CreamSurface,
    surfaceContainerHigh = CreamVariant,
    surfaceContainerHighest = Color(0xFFE3DACB),
    outline = HairlineWarm,
    outlineVariant = Color(0xFFEDE6D9),
    error = EditorialError,
    onError = Color.White,
    errorContainer = EditorialErrorContainer,
    onErrorContainer = Color(0xFF410002)
)

private val EditorialDarkColorScheme = darkColorScheme(
    primary = VermilionDark,
    onPrimary = Color(0xFF3E0F09),
    primaryContainer = VermilionContainerDark,
    onPrimaryContainer = VermilionContainer,
    secondary = SageDark,
    onSecondary = Color(0xFF0A2A25),
    secondaryContainer = SageContainerDark,
    onSecondaryContainer = SageContainer,
    tertiary = SlateDark,
    onTertiary = Color(0xFF0D2338),
    tertiaryContainer = SlateContainerDark,
    onTertiaryContainer = SlateContainer,
    background = InkBackgroundDark,
    onBackground = PaperLightText,
    surface = InkSurfaceDark,
    onSurface = PaperLightText,
    surfaceVariant = InkSurfaceVariantDark,
    onSurfaceVariant = WarmMutedTextDark,
    surfaceContainerLowest = Color(0xFF0F0F0C),
    surfaceContainerLow = InkSurfaceDark,
    surfaceContainer = InkSurfaceVariantDark,
    surfaceContainerHigh = Color(0xFF302F28),
    surfaceContainerHighest = Color(0xFF3A3930),
    outline = HairlineDark,
    outlineVariant = Color(0xFF282721)
)

private val EditorialShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PulsoDiarioTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) EditorialDarkColorScheme else EditorialLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = EditorialShapes,
        content = content
    )
}
