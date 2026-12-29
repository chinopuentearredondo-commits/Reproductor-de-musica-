package com.example.ui.components

import android.os.Build
import android.view.RoundedCorner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ScreenEdgeShape

/**
 * Detects the device's physical rounded display corner radius (Android 12+ RoundedCorner API,
 * with sensible density-aware fallback for older devices) so RGB edge borders follow the real screen.
 */
@Composable
fun rememberAdaptiveScreenCornerRadiusDp(
    shapeMode: ScreenEdgeShape,
): Dp {
    val view = LocalView.current
    val density = LocalDensity.current
    return remember(shapeMode, view, density) {
        when (shapeMode) {
            ScreenEdgeShape.ROUNDED_OLED -> ScreenEdgeShape.ROUNDED_OLED.cornerRadiusDp.dp
            ScreenEdgeShape.STANDARD -> ScreenEdgeShape.STANDARD.cornerRadiusDp.dp
            ScreenEdgeShape.FLAT -> ScreenEdgeShape.FLAT.cornerRadiusDp.dp
            ScreenEdgeShape.AUTO -> detectHardwareCornerRadiusDp(view, density.density)
        }
    }
}

fun detectHardwareCornerRadiusDp(view: android.view.View?, density: Float): Dp {
    if (view != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val insets = view.rootWindowInsets
        if (insets != null) {
            val radiiPx = listOfNotNull(
                insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius,
                insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius,
                insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius,
                insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius,
            ).filter { it > 0 }
            if (radiiPx.isNotEmpty()) {
                val avgPx = radiiPx.average().toFloat()
                return (avgPx / density.coerceAtLeast(1f)).coerceIn(4f, 52f).dp
            }
        }
    }
    return ScreenEdgeShape.AUTO.cornerRadiusDp.dp
}

/**
 * Human-readable screen shape label shown inside "Pantalla, Fluidez y Memoria" settings.
 */
@Composable
fun rememberDetectedScreenSummary(): String {
    val view = LocalView.current
    val density = LocalDensity.current
    return remember(view, density) {
        val dp = detectHardwareCornerRadiusDp(view, density.density).value.toInt()
        val kind = when {
            dp >= 32 -> "OLED curva"
            dp >= 14 -> "Estándar redondeada"
            else -> "Bordes rectos"
        }
        "$kind (~$dp dp)"
    }
}
