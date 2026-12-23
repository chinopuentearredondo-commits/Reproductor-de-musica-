package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.AppThemeStyle

private val SonoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SonoraTheme(
    style: AppThemeStyle = AppThemeStyle.EMERALD_FOREST,
    content: @Composable () -> Unit,
) {
    val palette = SonoraPalettes.forStyle(style)
    activeSonoraPalette = palette

    val colorScheme = if (style.isDark) {
        darkColorScheme(
            primary = palette.indigoBadge,
            onPrimary = Color(0xFF0A0F0C),
            primaryContainer = palette.glowIndigo,
            onPrimaryContainer = palette.indigoSoft,
            secondary = palette.mintAccent,
            onSecondary = palette.bgObsidian,
            secondaryContainer = palette.glowEmerald,
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.amberStar,
            onTertiary = palette.bgObsidian,
            background = palette.bgObsidian,
            onBackground = palette.textPrimary,
            surface = palette.surfaceCard,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfacePill,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.navBarBg,
            surfaceContainerLow = palette.bgForestMid,
            surfaceContainer = palette.surfaceCard,
            surfaceContainerHigh = palette.surfaceSheet,
            surfaceContainerHighest = palette.surfaceCardActive,
            outline = palette.surfacePillBorder,
            outlineVariant = palette.divider,
            error = palette.coralAlert,
            onError = palette.bgObsidian,
        )
    } else {
        lightColorScheme(
            primary = palette.indigoBadge,
            onPrimary = Color.White,
            primaryContainer = palette.glowIndigo,
            onPrimaryContainer = palette.indigoSoft,
            secondary = palette.mintAccent,
            onSecondary = Color.White,
            secondaryContainer = palette.glowEmerald,
            onSecondaryContainer = palette.textPrimary,
            tertiary = palette.amberStar,
            onTertiary = Color.White,
            background = palette.bgObsidian,
            onBackground = palette.textPrimary,
            surface = palette.surfaceCard,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfacePill,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainerLowest = palette.navBarBg,
            surfaceContainerLow = palette.bgForestMid,
            surfaceContainer = palette.surfaceCard,
            surfaceContainerHigh = palette.surfaceSheet,
            surfaceContainerHighest = palette.surfaceCardActive,
            outline = palette.surfacePillBorder,
            outlineVariant = palette.divider,
            error = palette.coralAlert,
            onError = Color.White,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !style.isDark
            insetsController.isAppearanceLightNavigationBars = !style.isDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SonoraTypography,
        shapes = SonoraShapes,
        content = content,
    )
}
