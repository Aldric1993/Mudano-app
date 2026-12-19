package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MeloReelsColorScheme = darkColorScheme(
    primary = CrimsonRose,
    onPrimary = Color.White,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = Color(0xFFFFD6E0),
    secondary = AmberGold,
    onSecondary = Color(0xFF2B1A00),
    secondaryContainer = AmberContainer,
    onSecondaryContainer = Color(0xFFFFE5AE),
    tertiary = CinemaViolet,
    onTertiary = Color.White,
    tertiaryContainer = VioletContainer,
    onTertiaryContainer = Color(0xFFE6DCFF),
    background = ObsidianBg,
    onBackground = CinemaInk,
    surface = CinemaSurface,
    onSurface = CinemaInk,
    surfaceVariant = CinemaSurfaceHigh,
    onSurfaceVariant = CinemaMuted,
    surfaceContainerLowest = Color(0xFF06060A),
    surfaceContainerLow = Color(0xFF0F0F17),
    surfaceContainer = CinemaSurface,
    surfaceContainerHigh = CinemaSurfaceHigh,
    surfaceContainerHighest = CinemaSurfaceTop,
    outline = CinemaBorder,
    outlineVariant = Color(0xFF1F1F2E),
    error = Color(0xFFFF5A5F),
    onError = Color.White,
)

val MeloReelsShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MeloReelsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MeloReelsColorScheme,
        typography = UnifyTypography,
        shapes = MeloReelsShapes,
        content = content,
    )
}
