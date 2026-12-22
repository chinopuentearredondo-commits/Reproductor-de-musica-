package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SonoraDarkColorScheme = darkColorScheme(
    primary = SonoraIndigoBadge,
    onPrimary = SonoraTextPrimary,
    primaryContainer = SonoraGlowIndigo,
    onPrimaryContainer = SonoraIndigoSoft,
    secondary = SonoraMintAccent,
    onSecondary = SonoraBgObsidian,
    secondaryContainer = SonoraGlowEmerald,
    onSecondaryContainer = SonoraTextPrimary,
    tertiary = SonoraAmberStar,
    onTertiary = SonoraBgObsidian,
    background = SonoraBgObsidian,
    onBackground = SonoraTextPrimary,
    surface = SonoraSurfaceCard,
    onSurface = SonoraTextPrimary,
    surfaceVariant = SonoraSurfacePill,
    onSurfaceVariant = SonoraTextSecondary,
    surfaceContainerLowest = SonoraNavBarBg,
    surfaceContainerLow = SonoraBgForestMid,
    surfaceContainer = SonoraSurfaceCard,
    surfaceContainerHigh = SonoraSurfaceSheet,
    surfaceContainerHighest = SonoraSurfaceCardActive,
    outline = SonoraSurfacePillBorder,
    outlineVariant = SonoraDivider,
    error = SonoraCoralAlert,
    onError = SonoraBgObsidian,
)

private val SonoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SonoraTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = SonoraDarkColorScheme,
        typography = SonoraTypography,
        shapes = SonoraShapes,
        content = content,
    )
}
