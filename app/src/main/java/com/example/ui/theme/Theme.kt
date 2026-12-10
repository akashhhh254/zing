package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object ZingSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object ZingBrushes {
    val champagneGradient = Brush.linearGradient(
        colors = listOf(ZingGoldBright, ZingGold, ZingGoldMuted)
    )
    val studioBackdropGradient = Brush.verticalGradient(
        colors = listOf(Color(0xFF161B24), ZingObsidian, ZingObsidian)
    )
    val heroCardGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF241D12), ZingSurfaceElevated, ZingSurface)
    )
}

private val ZingDarkColorScheme = darkColorScheme(
    primary = ZingGold,
    onPrimary = ZingObsidian,
    primaryContainer = ZingGoldContainer,
    onPrimaryContainer = ZingGoldBright,
    secondary = ZingSky,
    onSecondary = ZingObsidian,
    secondaryContainer = ZingSurfaceHighest,
    onSecondaryContainer = ZingIvory,
    tertiary = ZingEmerald,
    onTertiary = ZingObsidian,
    background = ZingObsidian,
    onBackground = ZingIvory,
    surface = ZingSurface,
    onSurface = ZingIvory,
    surfaceVariant = ZingSurfaceElevated,
    onSurfaceVariant = ZingSilver,
    surfaceContainerLow = ZingSurface,
    surfaceContainer = ZingSurfaceElevated,
    surfaceContainerHigh = ZingSurfaceHighest,
    outline = ZingBorderSubtle,
    outlineVariant = Color(0xFF1C222F),
    error = ZingCrimson,
    onError = Color.White
)

private val ZingLightColorScheme = lightColorScheme(
    primary = ZingGoldDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFDF0D5),
    onPrimaryContainer = Color(0xFF3E2800),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = ZingLightBackground,
    onBackground = ZingLightInk,
    surface = ZingLightSurface,
    onSurface = ZingLightInk,
    surfaceVariant = ZingLightSurfaceVariant,
    onSurfaceVariant = ZingLightMuted,
    surfaceContainerLow = ZingLightSurface,
    surfaceContainer = ZingLightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE3E7F0),
    outline = Color(0xFFD0D7E5),
    outlineVariant = Color(0xFFE4E8F1),
    error = ZingCrimson,
    onError = Color.White
)

val ZingShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun ZingMusicTheme(
    darkTheme: Boolean = true,
    followSystem: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = if (followSystem) isSystemInDarkTheme() else darkTheme
    val colorScheme = if (useDark) ZingDarkColorScheme else ZingLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZingTypography,
        shapes = ZingShapes,
        content = content
    )
}
