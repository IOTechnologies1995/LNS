package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LnsDarkColorScheme = darkColorScheme(
    primary = SignalAmber,
    onPrimary = ObsidianBlack,
    primaryContainer = SignalAmberDim,
    onPrimaryContainer = SignalAmber,
    secondary = PeakingCyan,
    onSecondary = ObsidianBlack,
    tertiary = TallyCrimson,
    onTertiary = LnsTextPrimary,
    background = ObsidianBlack,
    onBackground = LnsTextPrimary,
    surface = CarbonSurface,
    onSurface = LnsTextPrimary,
    surfaceVariant = CarbonElevated,
    onSurfaceVariant = LnsTextSecondary,
    surfaceContainerHigh = TitaniumSurface,
    outline = HairlineBorder,
    error = TallyCrimson,
    onError = LnsTextPrimary
)

private val LnsShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun LnsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LnsDarkColorScheme,
        typography = LnsTypography,
        shapes = LnsShapes,
        content = content
    )
}
