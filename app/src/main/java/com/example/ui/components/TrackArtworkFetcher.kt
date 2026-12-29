package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options
import coil.size.pxOrElse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Collections
import java.util.LinkedHashMap
import kotlin.math.roundToInt

/**
 * Unique per-track artwork descriptor so Coil caches every song separately and never
 * confuses two songs sharing the same artist or generic "<unknown>" MediaStore ALBUM_ID.
 */
data class TrackArtModel(
    val trackId: String,
    val contentUri: String,
    val albumArtUri: String?,
)

class TrackArtKeyer : Keyer<TrackArtModel> {
    override fun key(data: TrackArtModel, options: Options): String {
        val w = options.size.width.pxOrElse { 0 }
        val h = options.size.height.pxOrElse { 0 }
        // Bucket sizes into clean tiers so NORMAL, GRID_3, and GRID_2 reuse cached bitmaps smoothly during pinch zoom!
        val bucket = when {
            maxOf(w, h) <= 180 -> "sm"
            maxOf(w, h) <= 460 -> "md"
            else -> "lg"
        }
        return "track_art_${data.trackId}_$bucket"
    }
}

class TrackArtworkFetcher(
    private val context: Context,
    private val data: TrackArtModel,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val targetPx = maxOf(
            options.size.width.pxOrElse { 320 },
            options.size.height.pxOrElse { 320 },
        ).coerceIn(96, 1024)
        val bucket = bucketForPx(targetPx)
        val diskFile = diskFileFor(context, data.trackId, bucket)

        // 1. Ultra-fast disk cache hit (0ms MediaMetadataRetriever overhead on scroll/zoom/restart)
        if (diskFile.exists() && diskFile.length() > 64L) {
            val cachedBmp = decodeSampledFile(diskFile.absolutePath, targetPx)
            if (cachedBmp != null) {
                return@withContext DrawableResult(
                    drawable = cachedBmp.toDrawable(context.resources),
                    isSampled = true,
                    dataSource = DataSource.DISK,
                )
            }
        }

        // 2. Read embedded artwork directly from this exact song file (fixes shared album_id collisions)
        val uri = runCatching { Uri.parse(data.contentUri) }.getOrNull()
        var embeddedBytes: ByteArray? = null
        if (uri != null && !isKnownNoEmbeddedArt(data.trackId)) {
            embeddedBytes = retrieverSemaphore.withPermit {
                readEmbeddedPicture(context, uri)
            }
            if (embeddedBytes == null || embeddedBytes.isEmpty()) {
                markNoEmbeddedArt(data.trackId)
            }
        }

        if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
            val bmp = decodeSampledBytes(embeddedBytes, targetPx)
            if (bmp != null) {
                saveCompressedToDisk(diskFile, bmp, if (bucket == "sm") 78 else 86)
                return@withContext DrawableResult(
                    drawable = bmp.toDrawable(context.resources),
                    isSampled = true,
                    dataSource = DataSource.DISK,
                )
            }
        }

        // 3. Fallback: MediaStore albumArtUri ONLY if this file has no embedded artwork of its own
        val fallbackUriStr = data.albumArtUri
        if (!fallbackUriStr.isNullOrBlank() && !isKnownNoAlbumArt(data.trackId)) {
            val fallbackUri = runCatching { Uri.parse(fallbackUriStr) }.getOrNull()
            val bmp = if (fallbackUri != null) {
                retrieverSemaphore.withPermit {
                    runCatching {
                        context.contentResolver.openInputStream(fallbackUri)?.use { stream ->
                            val raw = stream.readBytes()
                            if (raw.isNotEmpty()) decodeSampledBytes(raw, targetPx) else null
                        }
                    }.getOrNull()
                }
            } else null

            if (bmp != null) {
                saveCompressedToDisk(diskFile, bmp, if (bucket == "sm") 78 else 86)
                return@withContext DrawableResult(
                    drawable = bmp.toDrawable(context.resources),
                    isSampled = true,
                    dataSource = DataSource.DISK,
                )
            } else {
                markNoAlbumArt(data.trackId)
            }
        }

        null
    }

    class Factory(private val context: Context) : Fetcher.Factory<TrackArtModel> {
        override fun create(data: TrackArtModel, options: Options, imageLoader: ImageLoader): Fetcher {
            return TrackArtworkFetcher(context.applicationContext, data, options)
        }
    }

    companion object {
        private const val ART_CACHE_DIR = "track_art_v1"
        private const val MAX_NEG_CACHE = 800
        // Cap concurrent MediaMetadataRetriever instances to prevent I/O & CPU spikes during fast flings
        private val retrieverSemaphore = Semaphore(3)

        private val noEmbeddedCache: MutableSet<String> = Collections.synchronizedSet(
            Collections.newSetFromMap(
                object : LinkedHashMap<String, Boolean>(128, 0.75f, true) {
                    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
                        return size > MAX_NEG_CACHE
                    }
                },
            ),
        )

        private val noAlbumCache: MutableSet<String> = Collections.synchronizedSet(
            Collections.newSetFromMap(
                object : LinkedHashMap<String, Boolean>(128, 0.75f, true) {
                    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
                        return size > MAX_NEG_CACHE
                    }
                },
            ),
        )

        private fun bucketForPx(targetPx: Int): String = when {
            targetPx <= 180 -> "sm"
            targetPx <= 460 -> "md"
            else -> "lg"
        }

        private fun diskFileFor(context: Context, trackId: String, bucket: String): File {
            val safeName = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            return File(getDiskCacheDir(context), "${safeName}_$bucket.jpg")
        }

        private fun isKnownNoEmbeddedArt(trackId: String): Boolean = noEmbeddedCache.contains(trackId)
        private fun markNoEmbeddedArt(trackId: String) { noEmbeddedCache.add(trackId) }
        private fun isKnownNoAlbumArt(trackId: String): Boolean = noAlbumCache.contains(trackId)
        private fun markNoAlbumArt(trackId: String) { noAlbumCache.add(trackId) }

        fun getDiskCacheDir(context: Context): File {
            return File(context.applicationContext.cacheDir, ART_CACHE_DIR).apply {
                if (!exists()) mkdirs()
            }
        }

        fun clearNegativeCaches() {
            noEmbeddedCache.clear()
            noAlbumCache.clear()
        }

        /**
         * Public helper reused by FloatingBubbleService so the floating bubble ALWAYS shows
         * the exact song's own cover art, reusing the disk cache whenever already decoded.
         */
        fun loadTrackArtworkBitmap(
            context: Context,
            contentUri: String,
            albumArtUri: String?,
            targetPx: Int = 256,
            trackId: String? = null,
        ): Bitmap? {
            val reqPx = targetPx.coerceIn(96, 1024)
            val bucket = bucketForPx(reqPx)
            val cacheFile = if (!trackId.isNullOrBlank()) diskFileFor(context, trackId, bucket) else null
            if (cacheFile != null && cacheFile.exists() && cacheFile.length() > 64L) {
                decodeSampledFile(cacheFile.absolutePath, reqPx)?.let { return it }
            }

            val uri = runCatching { Uri.parse(contentUri) }.getOrNull()
            if (uri != null) {
                val bytes = readEmbeddedPicture(context, uri)
                if (bytes != null && bytes.isNotEmpty()) {
                    decodeSampledBytes(bytes, reqPx)?.let { bmp ->
                        if (cacheFile != null) saveCompressedToDisk(cacheFile, bmp, 82)
                        return bmp
                    }
                }
            }
            if (!albumArtUri.isNullOrBlank()) {
                val fb = runCatching { Uri.parse(albumArtUri) }.getOrNull()
                if (fb != null) {
                    runCatching {
                        context.contentResolver.openInputStream(fb)?.use { stream ->
                            val raw = stream.readBytes()
                            if (raw.isNotEmpty()) {
                                return decodeSampledBytes(raw, reqPx)?.also { bmp ->
                                    if (cacheFile != null) saveCompressedToDisk(cacheFile, bmp, 82)
                                }
                            }
                        }
                    }
                }
            }
            return null
        }

        private fun readEmbeddedPicture(context: Context, uri: Uri): ByteArray? {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(context, uri)
                retriever.embeddedPicture
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

        private fun decodeSampledBytes(bytes: ByteArray, reqPx: Int): Bitmap? {
            return runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqPx)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
                downscaleIfNeeded(raw, reqPx)
            }.getOrNull()
        }

        private fun decodeSampledFile(path: String, reqPx: Int): Bitmap? {
            return runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqPx)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val raw = BitmapFactory.decodeFile(path, opts) ?: return null
                downscaleIfNeeded(raw, reqPx)
            }.getOrNull()
        }

        private fun downscaleIfNeeded(bitmap: Bitmap, reqPx: Int): Bitmap {
            val maxDim = maxOf(bitmap.width, bitmap.height)
            if (maxDim <= reqPx || maxDim <= 0) return bitmap
            val scale = reqPx.toFloat() / maxDim.toFloat()
            val newW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
            val newH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
            if (scaled !== bitmap) {
                bitmap.recycle()
            }
            return scaled
        }

        private fun calculateInSampleSize(width: Int, height: Int, reqPx: Int): Int {
            var inSampleSize = 1
            val maxDim = maxOf(width, height)
            while (maxDim / (inSampleSize * 2) >= reqPx) {
                inSampleSize *= 2
            }
            return inSampleSize.coerceAtLeast(1)
        }

        private fun saveCompressedToDisk(file: File, bmp: Bitmap, quality: Int) {
            runCatching {
                val tmp = File(file.parentFile, "${file.name}.tmp")
                val out = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
                tmp.writeBytes(out.toByteArray())
                if (!tmp.renameTo(file)) {
                    file.writeBytes(out.toByteArray())
                    tmp.delete()
                }
            }
        }
    }
}

