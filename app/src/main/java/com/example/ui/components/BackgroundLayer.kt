package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.BackgroundConfig
import com.example.data.BackgroundPreset
import com.example.ui.theme.SonoraBgForestMid
import com.example.ui.theme.SonoraBgForestTop
import com.example.ui.theme.SonoraBgObsidian
import java.io.File

/**
 * Shared atmospheric background renderer for both the main scaffold and NowPlayingScreen.
 * Supports theme gradient, bundled preset wallpapers, or user-picked gallery photo
 * with customizable dim scrim and GPU-isolated optional blur (API 31+).
 */
@Composable
fun SonoraBackgroundLayer(
    config: BackgroundConfig,
    lowPowerMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val customFile = remember(config.customImagePath) {
        config.customImagePath?.takeIf { it.isNotBlank() }?.let { path ->
            File(path).takeIf { it.exists() && it.length() > 0L }
        }
    }

    val baseBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to SonoraBgForestTop,
                0.32f to SonoraBgForestMid,
                0.72f to SonoraBgObsidian,
                1.0f to SonoraBgObsidian,
            ),
        )
    }

    val useBlur = !lowPowerMode && config.blurDp > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val effectiveBlurModifier = remember(useBlur, config.blurDp) {
        if (useBlur) {
            Modifier
                .graphicsLayer()
                .blur(config.blurDp.dp)
        } else {
            Modifier.graphicsLayer()
        }
    }

    val customImageRequest = remember(context, customFile) {
        customFile?.let { file ->
            ImageRequest.Builder(context)
                .data(file)
                .crossfade(true)
                .build()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush),
    ) {
        val presetRes = when (config.preset) {
            BackgroundPreset.NEBULA -> R.drawable.img_bg_preset_nebula
            BackgroundPreset.WAVES -> R.drawable.img_bg_preset_waves
            BackgroundPreset.VINYL -> R.drawable.img_bg_preset_vinyl
            BackgroundPreset.NONE, BackgroundPreset.CUSTOM -> null
        }

        val showCustom = config.preset == BackgroundPreset.CUSTOM && customImageRequest != null
        val hasImage = presetRes != null || showCustom

        if (presetRes != null) {
            Image(
                painter = painterResource(id = presetRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(effectiveBlurModifier),
            )
        } else if (showCustom) {
            AsyncImage(
                model = customImageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(effectiveBlurModifier),
            )
        }

        if (hasImage) {
            val dim = config.dimOverlay.coerceIn(0.08f, 0.92f)
            // Soft extra blur-like tint on pre-Android 12 devices when blur slider is used
            val legacySoften = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                (config.blurDp / 24f) * 0.22f
            } else {
                0f
            }
            val finalAlpha = (dim + legacySoften).coerceIn(0.08f, 0.94f)
            val dimBrush = remember(finalAlpha) {
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to SonoraBgObsidian.copy(alpha = (finalAlpha * 0.85f).coerceIn(0.06f, 0.95f)),
                        0.55f to Color.Black.copy(alpha = (finalAlpha * 0.78f).coerceIn(0.06f, 0.92f)),
                        1.0f to SonoraBgObsidian.copy(alpha = (finalAlpha * 1.08f).coerceIn(0.12f, 0.96f)),
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(dimBrush),
            )
        }
    }
}

/**
 * Copies a photo selected via the zero-permission Android Photo Picker into internal storage
 * so it remains permanently accessible across restarts and updates. Uses a unique timestamped
 * filename so Coil immediately refreshes the preview without stale cache hits.
 */
fun saveCustomBackgroundImage(context: Context, uri: Uri): String? {
    return runCatching {
        val dir = File(context.filesDir, "backgrounds").apply { mkdirs() }
        // Remove previous saved custom backgrounds to keep storage lean
        dir.listFiles()?.forEach { old ->
            runCatching { old.delete() }
        }
        val dest = File(dir, "custom_bg_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        if (dest.exists() && dest.length() > 0L) dest.absolutePath else null
    }.getOrNull()
}

fun clearCustomBackgroundFiles(context: Context) {
    runCatching {
        File(context.filesDir, "backgrounds").listFiles()?.forEach { it.delete() }
    }
}
