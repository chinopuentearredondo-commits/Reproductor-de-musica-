package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.data.BackgroundConfig
import com.example.data.BackgroundPreset
import com.example.ui.theme.SonoraBgForestMid
import com.example.ui.theme.SonoraBgForestTop
import com.example.ui.theme.SonoraBgObsidian
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private const val BLUR_CACHE_DIR = "blurred_backgrounds_v1"
private const val BLUR_MAX_DIM_PX = 480
private const val MAX_BLUR_CACHE_FILES = 8

private object BackgroundBlurCache {
    private val memoryCache = LruCache<String, Bitmap>(3)

    fun getMemory(key: String): Bitmap? = memoryCache.get(key)?.takeIf { !it.isRecycled }

    fun putMemory(key: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            memoryCache.put(key, bitmap)
        }
    }

    fun clearAll(context: Context) {
        memoryCache.evictAll()
        runCatching {
            File(context.cacheDir, BLUR_CACHE_DIR).listFiles()?.forEach { it.delete() }
        }
    }

    fun cacheDir(context: Context): File =
        File(context.cacheDir, BLUR_CACHE_DIR).apply { if (!exists()) mkdirs() }

    suspend fun loadOrCreateBlurred(
        context: Context,
        cacheKey: String,
        presetResId: Int?,
        customFile: File?,
        radius: Int,
    ): Bitmap? = withContext(Dispatchers.IO) {
        getMemory(cacheKey)?.let { return@withContext it }

        val dir = cacheDir(context)
        val diskFile = File(dir, "$cacheKey.jpg")
        if (diskFile.exists() && diskFile.length() > 64L) {
            val fromDisk = runCatching { BitmapFactory.decodeFile(diskFile.absolutePath) }.getOrNull()
            if (fromDisk != null) {
                putMemory(cacheKey, fromDisk)
                return@withContext fromDisk
            }
        }

        val source = when {
            presetResId != null -> decodeSampledResource(context, presetResId, BLUR_MAX_DIM_PX)
            customFile != null -> decodeSampledFile(customFile.absolutePath, BLUR_MAX_DIM_PX)
            else -> null
        } ?: return@withContext null

        val scaled = downscaleMaxDim(source, BLUR_MAX_DIM_PX)
        if (scaled !== source) {
            source.recycle()
        }

        val blurred = fastBoxBlur(scaled, radius.coerceIn(1, 24))
        if (blurred !== scaled) {
            scaled.recycle()
        }

        runCatching {
            val tmp = File(dir, "$cacheKey.tmp")
            FileOutputStream(tmp).use { out ->
                blurred.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            if (!tmp.renameTo(diskFile)) {
                tmp.copyTo(diskFile, overwrite = true)
                tmp.delete()
            }
            pruneOldCacheFiles(dir)
        }

        putMemory(cacheKey, blurred)
        blurred
    }

    private fun pruneOldCacheFiles(dir: File) {
        val files = dir.listFiles()?.filter { it.extension == "jpg" } ?: return
        if (files.size <= MAX_BLUR_CACHE_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_BLUR_CACHE_FILES)
            .forEach { runCatching { it.delete() } }
    }

    private fun decodeSampledResource(context: Context, resId: Int, maxDim: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            val sample = calcInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, resId, opts)
        }.getOrNull()
    }

    private fun decodeSampledFile(path: String, maxDim: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sample = calcInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(path, opts)
        }.getOrNull()
    }

    private fun calcInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val largest = maxOf(width, height)
        while (largest / (sample * 2) >= maxDim) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun downscaleMaxDim(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDim || largest <= 0) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    /**
     * Pure Kotlin 2-pass separable integer BoxBlur (O(width * height), zero RenderScript,
     * works identically on API 24-37+). Executed ONCE off the main thread and cached as a static JPEG.
     */
    private fun fastBoxBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 4 || h < 4 || radius <= 0) return src
        val r = radius.coerceAtMost(minOf(w, h) / 2 - 1).coerceAtLeast(1)

        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)
        val div = r * 2 + 1

        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                var sumR = 0
                var sumG = 0
                var sumB = 0
                for (i in -r..r) {
                    val c = pixels[rowOff + i.coerceIn(0, w - 1)]
                    sumR += (c ushr 16) and 0xFF
                    sumG += (c ushr 8) and 0xFF
                    sumB += c and 0xFF
                }
                for (x in 0 until w) {
                    temp[rowOff + x] = (0xFF shl 24) or
                        ((sumR / div) shl 16) or
                        ((sumG / div) shl 8) or
                        (sumB / div)
                    val outIdx = rowOff + (x - r).coerceAtLeast(0)
                    val inIdx = rowOff + (x + r + 1).coerceAtMost(w - 1)
                    val cOut = pixels[outIdx]
                    val cIn = pixels[inIdx]
                    sumR += ((cIn ushr 16) and 0xFF) - ((cOut ushr 16) and 0xFF)
                    sumG += ((cIn ushr 8) and 0xFF) - ((cOut ushr 8) and 0xFF)
                    sumB += (cIn and 0xFF) - (cOut and 0xFF)
                }
            }

            // Vertical pass
            for (x in 0 until w) {
                var sumR = 0
                var sumG = 0
                var sumB = 0
                for (i in -r..r) {
                    val c = temp[i.coerceIn(0, h - 1) * w + x]
                    sumR += (c ushr 16) and 0xFF
                    sumG += (c ushr 8) and 0xFF
                    sumB += c and 0xFF
                }
                for (y in 0 until h) {
                    pixels[y * w + x] = (0xFF shl 24) or
                        ((sumR / div) shl 16) or
                        ((sumG / div) shl 8) or
                        (sumB / div)
                    val outIdx = (y - r).coerceAtLeast(0) * w + x
                    val inIdx = (y + r + 1).coerceAtMost(h - 1) * w + x
                    val cOut = temp[outIdx]
                    val cIn = temp[inIdx]
                    sumR += ((cIn ushr 16) and 0xFF) - ((cOut ushr 16) and 0xFF)
                    sumG += ((cIn ushr 8) and 0xFF) - ((cOut ushr 8) and 0xFF)
                    sumB += (cIn and 0xFF) - (cOut and 0xFF)
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }
}

/**
 * Shared atmospheric background renderer for both the main scaffold and NowPlayingScreen.
 * Supports theme gradient, bundled preset wallpapers, or user-picked gallery photo
 * with customizable dim scrim and one-time cached offline blur (zero real-time GPU blur cost).
 */
@Composable
fun SonoraBackgroundLayer(
    config: BackgroundConfig,
    lowPowerMode: Boolean = false,
    disableBlur: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val customFile = remember(config.customImagePath) {
        config.customImagePath?.takeIf { it.isNotBlank() }?.let { path ->
            File(path).takeIf { it.exists() && it.length() > 0L }
        }
    }

    val topColor = SonoraBgForestTop
    val midColor = SonoraBgForestMid
    val obsidianColor = SonoraBgObsidian
    val baseBrush = remember(topColor, midColor, obsidianColor) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to topColor,
                0.32f to midColor,
                0.72f to obsidianColor,
                1.0f to obsidianColor,
            ),
        )
    }

    val presetRes = when (config.preset) {
        BackgroundPreset.NEBULA -> R.drawable.img_bg_preset_nebula
        BackgroundPreset.WAVES -> R.drawable.img_bg_preset_waves
        BackgroundPreset.VINYL -> R.drawable.img_bg_preset_vinyl
        BackgroundPreset.NONE, BackgroundPreset.CUSTOM -> null
    }
    val showCustom = config.preset == BackgroundPreset.CUSTOM && customFile != null
    val hasImage = presetRes != null || showCustom

    val shouldBlur = hasImage && !lowPowerMode && !disableBlur && config.blurDp > 0.5f
    // Quantize blur radius slightly so slider tweaks share cache smoothly without churning disk
    val quantizedBlurRadius = remember(config.blurDp) {
        (config.blurDp * 0.65f).roundToInt().coerceIn(0, 18)
    }

    val blurCacheKey = remember(shouldBlur, presetRes, customFile?.name, customFile?.lastModified(), quantizedBlurRadius) {
        if (!shouldBlur || quantizedBlurRadius <= 0) {
            null
        } else if (presetRes != null) {
            "preset_${config.preset.name.lowercase()}_r$quantizedBlurRadius"
        } else if (customFile != null) {
            val safeName = customFile.name.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            "custom_${safeName}_${customFile.lastModified()}_r$quantizedBlurRadius"
        } else {
            null
        }
    }

    var cachedBlurredBitmap by remember(blurCacheKey) {
        mutableStateOf<ImageBitmap?>(
            blurCacheKey?.let { key -> BackgroundBlurCache.getMemory(key)?.asImageBitmap() },
        )
    }

    LaunchedEffect(blurCacheKey, presetRes, customFile, quantizedBlurRadius) {
        val key = blurCacheKey ?: return@LaunchedEffect
        if (cachedBlurredBitmap != null) return@LaunchedEffect
        val blurred = BackgroundBlurCache.loadOrCreateBlurred(
            context = context.applicationContext,
            cacheKey = key,
            presetResId = presetRes,
            customFile = customFile,
            radius = quantizedBlurRadius,
        )
        if (blurred != null && !blurred.isRecycled) {
            cachedBlurredBitmap = blurred.asImageBitmap()
        }
    }

    val customImageRequest = remember(context, customFile) {
        customFile?.let { file ->
            ImageRequest.Builder(context)
                .data(file)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .crossfade(false)
                .build()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush),
    ) {
        val blurredToShow = if (shouldBlur) cachedBlurredBitmap else null
        if (blurredToShow != null) {
            // Static pre-blurred image — zero real-time GPU blur during scrolling!
            Image(
                bitmap = blurredToShow,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (presetRes != null) {
            Image(
                painter = painterResource(id = presetRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (showCustom && customImageRequest != null) {
            AsyncImage(
                model = customImageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (hasImage) {
            val dim = config.dimOverlay.coerceIn(0.08f, 0.92f)
            val dimBrush = remember(dim, obsidianColor) {
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to obsidianColor.copy(alpha = (dim * 0.85f).coerceIn(0.06f, 0.95f)),
                        0.55f to Color.Black.copy(alpha = (dim * 0.78f).coerceIn(0.06f, 0.92f)),
                        1.0f to obsidianColor.copy(alpha = (dim * 1.08f).coerceIn(0.12f, 0.96f)),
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
        // Remove previous saved custom backgrounds and stale blurred cache entries
        dir.listFiles()?.forEach { old ->
            runCatching { old.delete() }
        }
        BackgroundBlurCache.clearAll(context)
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
        BackgroundBlurCache.clearAll(context)
    }
}

