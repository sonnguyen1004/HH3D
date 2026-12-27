package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val Hh3dDarkColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = OnAmber,
    primaryContainer = AmberContainer,
    onPrimaryContainer = OnAmberContainer,
    secondary = SkyDub,
    onSecondary = BgObsidian,
    secondaryContainer = SkyContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldSub,
    onTertiary = BgObsidian,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = TextPrimary,
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = SurfaceLow,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = BgVideoBlack,
    surfaceContainerLow = SurfaceLow,
    surfaceContainer = SurfaceDefault,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceElevated,
    outline = OutlineStrong,
    outlineVariant = OutlineSubtle,
    error = CrimsonHot,
    onError = TextPrimary,
    errorContainer = CrimsonDark,
    onErrorContainer = TextPrimary
)

val Hh3dShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun Hh3dTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Hh3dDarkColorScheme,
        typography = AppTypography,
        shapes = Hh3dShapes,
        content = content
    )
}
