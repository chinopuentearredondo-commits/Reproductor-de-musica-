package com.example.playback

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

data class WaveformResult(
    val amplitudes: FloatArray,
    val isReal: Boolean,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WaveformResult) return false
        return isReal == other.isReal && amplitudes.contentEquals(other.amplitudes)
    }

    override fun hashCode(): Int = 31 * amplitudes.contentHashCode() + isReal.hashCode()
}

/**
 * Extracts real per-track audio loudness (RMS) envelopes directly from the audio file
 * using Android's MediaExtractor + MediaCodec with strict time budgets so OPUS, OGG, WebM,
 * FLAC, WAV, AAC/M4A, and MP3 never hang or stall. Includes a ParcelFileDescriptor fallback
 * for scoped-storage / MIUI URIs, plus a compact ~200-byte binary disk cache.
 */
object WaveformExtractor {
    private const val CACHE_VERSION: Byte = 7
    private const val CACHE_DIR_NAME = "waveforms"
    const val DEFAULT_BUCKETS = 300
    private const val MAX_SEQUENTIAL_DURATION_US = 30_000_000L // Very short clips always decode sequentially
    private const val SEEK_BUDGET_MS = 12_000L
    private const val SEQUENTIAL_BUDGET_MS = 45_000L
    private const val FAST_SEEK_POINTS = 120
    private const val BUFFERS_PER_SAMPLED_BUCKET = 2
    private const val MAX_DECODE_INPUT_ITERATIONS = 180_000
    private const val MIN_POPULATED_BUCKETS_FOR_SEEK = 32
    private const val MAX_GAP_INTERPOLATE = 16
    private const val MIN_COMPLETE_COVERAGE = 0.78f

    @Volatile
    private var memoryCache = LruCache<String, FloatArray>(96)
    private val extractSemaphore = Semaphore(2)

    fun resizeMemoryCache(maxEntries: Int) {
        val safe = maxEntries.coerceIn(24, 240)
        synchronized(memoryCache) {
            if (memoryCache.maxSize() == safe) return
            val resized = LruCache<String, FloatArray>(safe)
            val snapshot = memoryCache.snapshot()
            for ((k, v) in snapshot) {
                resized.put(k, v)
            }
            memoryCache = resized
        }
    }

    /**
     * Checks whether a waveform covers the whole track (not truncated to the first few seconds).
     */
    fun isWaveformComplete(amplitudes: FloatArray, minCoverage: Float = MIN_COMPLETE_COVERAGE): Boolean {
        if (amplitudes.size < 32) return false
        var populated = 0
        var firstIdx = -1
        var lastIdx = -1
        var tailPopulated = 0
        val tailStart = (amplitudes.size - max(12, amplitudes.size / 15)).coerceAtLeast(0)
        for (i in amplitudes.indices) {
            if (amplitudes[i] > 0.005f) {
                populated++
                if (firstIdx < 0) firstIdx = i
                lastIdx = i
                if (i >= tailStart) tailPopulated++
            }
        }
        if (firstIdx < 0 || lastIdx < 0) return false
        val coverage = populated.toFloat() / amplitudes.size.toFloat()
        val reachesStart = firstIdx <= (amplitudes.size * 0.12f).toInt()
        val reachesEnd = lastIdx >= (amplitudes.size * 0.88f).toInt() && tailPopulated >= 2
        return coverage >= minCoverage && reachesStart && reachesEnd
    }

    fun peekMemoryCache(
        trackId: String,
        contentUri: String,
        durationMs: Long,
        fileSizeBytes: Long,
        bucketCount: Int = DEFAULT_BUCKETS,
    ): FloatArray? {
        val safeBuckets = bucketCount.coerceIn(64, 400)
        val cacheKey = buildCacheKey(trackId, contentUri, durationMs, fileSizeBytes, safeBuckets)
        return synchronized(memoryCache) {
            memoryCache.get(cacheKey)?.takeIf { isWaveformComplete(it) }
        }
    }

    fun saveLiveWaveformToCache(
        context: Context,
        trackId: String,
        contentUri: String,
        durationMs: Long,
        fileSizeBytes: Long,
        amplitudes: FloatArray,
    ) {
        if (amplitudes.size < 64) return
        // Only persist live-captured fallback waveforms once they cover the whole song
        // so partial playback never overwrites or poisons a track's disk cache.
        if (!isWaveformComplete(amplitudes, minCoverage = 0.82f)) return
        val copy = amplitudes.copyOf()
        val cacheKey = buildCacheKey(trackId, contentUri, durationMs, fileSizeBytes, copy.size)
        synchronized(memoryCache) {
            memoryCache.put(cacheKey, copy)
        }
        val cacheFile = File(File(context.applicationContext.cacheDir, CACHE_DIR_NAME), "$cacheKey.wf")
        writeDiskCache(cacheFile, copy)
    }

    suspend fun extractWaveform(
        context: Context,
        trackId: String,
        contentUri: String,
        durationMs: Long,
        fileSizeBytes: Long,
        formatHint: String = "",
        mimeTypeHint: String = "",
        bucketCount: Int = DEFAULT_BUCKETS,
        onPartialResult: ((FloatArray) -> Unit)? = null,
    ): WaveformResult = withContext(Dispatchers.IO) {
        val safeBuckets = bucketCount.coerceIn(64, 400)
        val cacheKey = buildCacheKey(trackId, contentUri, durationMs, fileSizeBytes, safeBuckets)

        synchronized(memoryCache) {
            memoryCache.get(cacheKey)?.takeIf { isWaveformComplete(it) }?.let { cached ->
                return@withContext WaveformResult(cached, isReal = true)
            }
        }

        val appContext = context.applicationContext
        val cacheFile = File(File(appContext.cacheDir, CACHE_DIR_NAME), "$cacheKey.wf")
        readDiskCache(cacheFile, safeBuckets)?.let { diskCached ->
            if (isWaveformComplete(diskCached)) {
                synchronized(memoryCache) {
                    memoryCache.put(cacheKey, diskCached)
                }
                return@withContext WaveformResult(diskCached, isReal = true)
            } else {
                runCatching { cacheFile.delete() }
            }
        }

        extractSemaphore.withPermit {
            synchronized(memoryCache) {
                memoryCache.get(cacheKey)?.takeIf { isWaveformComplete(it) }?.let { cached ->
                    return@withPermit WaveformResult(cached, isReal = true)
                }
            }
            readDiskCache(cacheFile, safeBuckets)?.let { diskCached ->
                if (isWaveformComplete(diskCached)) {
                    synchronized(memoryCache) {
                        memoryCache.put(cacheKey, diskCached)
                    }
                    return@withPermit WaveformResult(diskCached, isReal = true)
                } else {
                    runCatching { cacheFile.delete() }
                }
            }

            currentCoroutineContext().ensureActive()
            val extracted = runCatching {
                decodeWaveformFromUri(
                    context = appContext,
                    contentUri = contentUri,
                    fallbackDurationMs = durationMs,
                    formatHint = formatHint,
                    mimeTypeHint = mimeTypeHint,
                    bucketCount = safeBuckets,
                    onPartialResult = onPartialResult,
                )
            }.getOrNull()

            if (extracted != null && isWaveformComplete(extracted)) {
                synchronized(memoryCache) {
                    memoryCache.put(cacheKey, extracted)
                }
                writeDiskCache(cacheFile, extracted)
                WaveformResult(extracted, isReal = true)
            } else if (extracted != null && extracted.any { it > 0.02f }) {
                // Return decoded data for immediate display, but DO NOT cache as final/complete
                WaveformResult(extracted, isReal = false)
            } else {
                // Signal failure cleanly so UI can switch to real-time live PCM recording
                WaveformResult(FloatArray(safeBuckets) { 0f }, isReal = false)
            }
        }
    }

    private fun openExtractor(context: Context, uri: Uri): Pair<MediaExtractor, ParcelFileDescriptor?>? {
        // Attempt 1: standard URI data source
        runCatching {
            val ex = MediaExtractor()
            ex.setDataSource(context, uri, null)
            if (ex.trackCount > 0) return ex to null
            ex.release()
        }
        // Attempt 2: ParcelFileDescriptor fallback (fixes MIUI/Xiaomi/scoped-storage OPUS URIs)
        runCatching {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
            val ex = MediaExtractor()
            ex.setDataSource(pfd.fileDescriptor)
            if (ex.trackCount > 0) return ex to pfd
            ex.release()
            pfd.close()
        }
        return null
    }

    private suspend fun decodeWaveformFromUri(
        context: Context,
        contentUri: String,
        fallbackDurationMs: Long,
        formatHint: String,
        mimeTypeHint: String,
        bucketCount: Int,
        onPartialResult: ((FloatArray) -> Unit)?,
    ): FloatArray? {
        val uri = runCatching { Uri.parse(contentUri) }.getOrNull() ?: return null
        val (extractor, pfd) = openExtractor(context, uri) ?: return null
        var codec: MediaCodec? = null
        try {
            val audioTrackIndex = findAudioTrackIndex(extractor)
            if (audioTrackIndex < 0) return null
            extractor.selectTrack(audioTrackIndex)

            val format = extractor.getTrackFormat(audioTrackIndex)
            val mime = (format.getString(MediaFormat.KEY_MIME) ?: mimeTypeHint).lowercase()
            val durationUs = formatDurationUs(format, fallbackDurationMs)
            if (durationUs <= 0L) return null

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bucketSums = DoubleArray(bucketCount)
            val bucketPeaks = FloatArray(bucketCount)
            val bucketCounts = LongArray(bucketCount)

            val initialPcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }

            // Ogg/Opus/WebM/FLAC/WAV often fail or stall on MediaExtractor seek+flush -> always decode sequentially!
            val fmtLower = formatHint.lowercase()
            val preferSequential = durationUs <= MAX_SEQUENTIAL_DURATION_US ||
                mime.contains("opus") ||
                mime.contains("ogg") ||
                mime.contains("vorbis") ||
                mime.contains("webm") ||
                mime.contains("flac") ||
                mime.contains("raw") ||
                fmtLower in setOf("opus", "ogg", "oga", "webm", "flac", "wav", "mka")

            val success = if (preferSequential) {
                decodeSequential(
                    extractor = extractor,
                    codec = codec,
                    durationUs = durationUs,
                    bucketCount = bucketCount,
                    initialPcmEncoding = initialPcmEncoding,
                    bucketSums = bucketSums,
                    bucketPeaks = bucketPeaks,
                    bucketCounts = bucketCounts,
                    onPartialResult = onPartialResult,
                )
            } else {
                val seekOk = decodeSampledBySeek(
                    extractor = extractor,
                    codec = codec,
                    durationUs = durationUs,
                    bucketCount = bucketCount,
                    initialPcmEncoding = initialPcmEncoding,
                    bucketSums = bucketSums,
                    bucketPeaks = bucketPeaks,
                    bucketCounts = bucketCounts,
                    onPartialResult = onPartialResult,
                )
                if (seekOk) {
                    true
                } else {
                    bucketSums.fill(0.0)
                    bucketPeaks.fill(0f)
                    bucketCounts.fill(0L)
                    runCatching { codec.flush() }
                    runCatching { extractor.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC) }
                    decodeSequential(
                        extractor = extractor,
                        codec = codec,
                        durationUs = durationUs,
                        bucketCount = bucketCount,
                        initialPcmEncoding = initialPcmEncoding,
                        bucketSums = bucketSums,
                        bucketPeaks = bucketPeaks,
                        bucketCounts = bucketCounts,
                        onPartialResult = onPartialResult,
                    )
                }
            }

            if (!success) return null
            return buildNormalizedEnvelope(bucketSums, bucketPeaks, bucketCounts, bucketCount)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
            runCatching { pfd?.close() }
        }
    }

    private suspend fun decodeSampledBySeek(
        extractor: MediaExtractor,
        codec: MediaCodec,
        durationUs: Long,
        bucketCount: Int,
        initialPcmEncoding: Int,
        bucketSums: DoubleArray,
        bucketPeaks: FloatArray,
        bucketCounts: LongArray,
        onPartialResult: ((FloatArray) -> Unit)? = null,
    ): Boolean {
        val info = MediaCodec.BufferInfo()
        var pcmEncoding = initialPcmEncoding
        var populatedBuckets = 0
        var consecutiveMisses = 0
        val startMs = SystemClock.elapsedRealtime()
        var lastPartialMs = startMs
        val samplePoints = min(bucketCount, FAST_SEEK_POINTS)

        for (stepIdx in 0 until samplePoints) {
            currentCoroutineContext().ensureActive()
            val nowMs = SystemClock.elapsedRealtime()
            if (nowMs - startMs > SEEK_BUDGET_MS) break
            if (consecutiveMisses >= 4 && populatedBuckets == 0) return false

            val bucketIdx = ((stepIdx.toFloat() / (samplePoints - 1).coerceAtLeast(1)) * (bucketCount - 1))
                .toInt()
                .coerceIn(0, bucketCount - 1)

            val targetUs = ((stepIdx + 0.5) / samplePoints * durationUs).toLong()
                .coerceIn(0L, (durationUs - 10_000L).coerceAtLeast(0L))

            extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            codec.flush()

            var decodedFrames = 0
            var inputDone = false
            var outputDone = false
            var attempts = 0
            var localSum = 0.0
            var localPeak = 0f
            var localCount = 0L

            while (!outputDone && decodedFrames < BUFFERS_PER_SAMPLED_BUCKET && attempts < 24) {
                attempts++
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(4_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                            }
                        } else {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, 0)
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 4_000L)
                when {
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            val (sumSq, peakVal, count) = accumulateBufferEnergy(outBuf, info, pcmEncoding)
                            if (count > 0L) {
                                localSum += sumSq
                                if (peakVal > localPeak) localPeak = peakVal
                                localCount += count
                                decodedFrames++
                            }
                        }
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                    }

                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                    }
                }
            }

            if (localCount > 0L) {
                bucketSums[bucketIdx] += localSum
                if (localPeak > bucketPeaks[bucketIdx]) bucketPeaks[bucketIdx] = localPeak
                bucketCounts[bucketIdx] += localCount
                populatedBuckets++
                consecutiveMisses = 0

                if (onPartialResult != null && populatedBuckets >= 12 && nowMs - lastPartialMs >= 110L) {
                    lastPartialMs = nowMs
                    onPartialResult(buildNormalizedEnvelope(bucketSums, bucketPeaks, bucketCounts, bucketCount, fillMissing = true))
                }
            } else {
                consecutiveMisses++
            }
        }

        val tailStart = (bucketCount - max(12, bucketCount / 12)).coerceAtLeast(0)
        var tailPopulated = 0
        for (i in tailStart until bucketCount) {
            if (bucketCounts[i] > 0L) tailPopulated++
        }
        return populatedBuckets >= min(MIN_POPULATED_BUCKETS_FOR_SEEK, samplePoints / 2) && tailPopulated >= 2
    }

    private suspend fun decodeSequential(
        extractor: MediaExtractor,
        codec: MediaCodec,
        durationUs: Long,
        bucketCount: Int,
        initialPcmEncoding: Int,
        bucketSums: DoubleArray,
        bucketPeaks: FloatArray,
        bucketCounts: LongArray,
        onPartialResult: ((FloatArray) -> Unit)?,
    ): Boolean {
        val info = MediaCodec.BufferInfo()
        var pcmEncoding = initialPcmEncoding
        var inputDone = false
        var outputDone = false
        var iterations = 0
        var outputFrames = 0
        var totalSamples = 0L
        var emittedFirstPartial = false
        var lastPartialEmitMs = SystemClock.elapsedRealtime()
        val startMs = lastPartialEmitMs
        val durationSec = durationUs / 1_000_000L
        val frameStride = when {
            durationSec > 480L -> 6
            durationSec > 240L -> 4
            durationSec > 90L -> 3
            else -> 2
        }

        while (!outputDone && iterations < MAX_DECODE_INPUT_ITERATIONS) {
            if (iterations % 48 == 0) {
                currentCoroutineContext().ensureActive()
                val nowMs = SystemClock.elapsedRealtime()
                if (nowMs - startMs > SEQUENTIAL_BUDGET_MS) break
                val minIntervalMs = if (emittedFirstPartial) 220L else 75L
                if (onPartialResult != null && totalSamples > 0L && nowMs - lastPartialEmitMs >= minIntervalMs) {
                    emittedFirstPartial = true
                    lastPartialEmitMs = nowMs
                    onPartialResult(buildNormalizedEnvelope(bucketSums, bucketPeaks, bucketCounts, bucketCount, fillMissing = true))
                }
            }
            iterations++

            if (!inputDone) {
                val inIdx = codec.dequeueInputBuffer(2_000L)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)
                    if (inBuf != null) {
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inIdx,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            val pts = extractor.sampleTime.coerceAtLeast(0L)
                            codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                            extractor.advance()
                        }
                    } else {
                        codec.queueInputBuffer(inIdx, 0, 0, 0L, 0)
                    }
                }
            }

            val outIdx = codec.dequeueOutputBuffer(info, 2_000L)
            when {
                outIdx >= 0 -> {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0 && (outputFrames++ % frameStride == 0)) {
                        val pts = info.presentationTimeUs.coerceIn(0L, durationUs)
                        val bucketIdx = ((pts.toDouble() / durationUs.toDouble()) * bucketCount)
                            .toInt()
                            .coerceIn(0, bucketCount - 1)
                        val (sumSq, peakVal, count) = accumulateBufferEnergy(outBuf, info, pcmEncoding)
                        if (count > 0L) {
                            bucketSums[bucketIdx] += sumSq
                            if (peakVal > bucketPeaks[bucketIdx]) bucketPeaks[bucketIdx] = peakVal
                            bucketCounts[bucketIdx] += count
                            totalSamples += count
                        }
                    }
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                }

                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val outFormat = codec.outputFormat
                    if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        pcmEncoding = outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                    }
                }
            }
        }

        return totalSamples > 0L
    }

    private fun accumulateBufferEnergy(
        buffer: ByteBuffer,
        info: MediaCodec.BufferInfo,
        pcmEncoding: Int,
    ): Triple<Double, Float, Long> {
        val duplicate = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val start = info.offset.coerceIn(0, duplicate.capacity())
        val end = (info.offset + info.size).coerceIn(start, duplicate.capacity())
        duplicate.position(start)
        duplicate.limit(end)

        var sumSq = 0.0
        var peak = 0f
        var count = 0L

        when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val floatCount = duplicate.remaining() / 4
                val stride = max(1, floatCount / 64)
                var i = 0
                while (i < floatCount) {
                    val v = duplicate.getFloat(start + i * 4).toDouble().coerceIn(-1.0, 1.0)
                    val av = abs(v).toFloat()
                    if (av > peak) peak = av
                    sumSq += v * v
                    count++
                    i += stride
                }
            }

            AudioFormat.ENCODING_PCM_8BIT -> {
                val byteCount = duplicate.remaining()
                val stride = max(1, byteCount / 64)
                var i = 0
                while (i < byteCount) {
                    val raw = duplicate.get(start + i).toInt() and 0xFF
                    val v = (raw - 128) / 128.0
                    val av = abs(v).toFloat()
                    if (av > peak) peak = av
                    sumSq += v * v
                    count++
                    i += stride
                }
            }

            else -> {
                val shortCount = duplicate.remaining() / 2
                val stride = max(1, shortCount / 64)
                var i = 0
                while (i < shortCount) {
                    val sample = duplicate.getShort(start + i * 2).toDouble() / 32768.0
                    val av = abs(sample).toFloat()
                    if (av > peak) peak = av
                    sumSq += sample * sample
                    count++
                    i += stride
                }
            }
        }

        return Triple(sumSq, peak, count)
    }

    private fun buildNormalizedEnvelope(
        bucketSums: DoubleArray,
        bucketPeaks: FloatArray,
        bucketCounts: LongArray,
        bucketCount: Int,
        fillMissing: Boolean = true,
    ): FloatArray {
        val raw = FloatArray(bucketCount)
        val populated = BooleanArray(bucketCount)
        var anyPopulated = false

        for (i in 0 until bucketCount) {
            if (bucketCounts[i] > 0L) {
                val rms = sqrt(bucketSums[i] / bucketCounts[i].toDouble()).toFloat()
                val pk = bucketPeaks[i]
                // RMS-dominant blend gives genuine loudness contours instead of flat ceiling-clipped walls
                raw[i] = rms * 0.78f + pk * 0.22f
                populated[i] = true
                anyPopulated = true
            }
        }
        if (!anyPopulated) {
            return FloatArray(bucketCount) { 0f }
        }

        if (fillMissing) {
            var lastIdx = -1
            for (i in 0 until bucketCount) {
                if (populated[i]) {
                    if (lastIdx >= 0 && i - lastIdx > 1) {
                        val gap = i - lastIdx
                        val startVal = raw[lastIdx]
                        val endVal = raw[i]
                        val span = gap.toFloat()
                        for (j in (lastIdx + 1) until i) {
                            val t = (j - lastIdx) / span
                            raw[j] = startVal + (endVal - startVal) * t
                            populated[j] = true
                        }
                    }
                    lastIdx = i
                }
            }
            // Gently extend leading and trailing edges so no dead gaps appear at start/end
            val firstPop = populated.indexOfFirst { it }
            if (firstPop > 0) {
                val edgeVal = raw[firstPop] * 0.55f
                for (i in 0 until firstPop) {
                    val t = (i + 1).toFloat() / (firstPop + 1).toFloat()
                    raw[i] = edgeVal * (0.45f + 0.55f * t)
                    populated[i] = true
                }
            }
            val lastPop = populated.indexOfLast { it }
            if (lastPop in 0 until (bucketCount - 1)) {
                val edgeVal = raw[lastPop] * 0.55f
                val tailLen = (bucketCount - 1 - lastPop).toFloat()
                for (i in (lastPop + 1) until bucketCount) {
                    val t = 1f - ((i - lastPop).toFloat() / tailLen)
                    raw[i] = edgeVal * (0.45f + 0.55f * t)
                    populated[i] = true
                }
            }
        }

        var populatedLen = 0
        for (i in 0 until bucketCount) {
            if (populated[i]) populatedLen++
        }
        if (populatedLen == 0) return FloatArray(bucketCount) { 0f }
        val populatedVals = FloatArray(populatedLen)
        var writeIdx = 0
        for (i in 0 until bucketCount) {
            if (populated[i]) {
                populatedVals[writeIdx++] = raw[i]
            }
        }
        populatedVals.sort()
        val p98Index = ceil((populatedVals.size - 1) * 0.98).toInt().coerceIn(0, populatedVals.lastIndex)
        val p10Index = ((populatedVals.size - 1) * 0.10).toInt().coerceIn(0, populatedVals.lastIndex)
        val peak = max(populatedVals[p98Index], populatedVals[populatedVals.lastIndex] * 0.88f).coerceAtLeast(0.008f)
        val floor = min(populatedVals[p10Index] * 0.40f, peak * 0.12f)
        val span = (peak - floor).coerceAtLeast(0.005f)

        val normalized = FloatArray(bucketCount)
        for (i in 0 until bucketCount) {
            if (!populated[i]) {
                normalized[i] = 0f
                continue
            }
            val rel = ((raw[i] - floor) / span).coerceIn(0f, 1.0f)
            // Balanced Neon Spectrum-friendly curve prevents loud drops from crushing beats into flat dots
            val curved = rel.pow(1.08f)
            normalized[i] = (0.14f + curved * 0.86f).coerceIn(0.14f, 1.0f)
        }

        // Light 3-tap smoothing pass eliminates jagged spike-to-dot discontinuities
        val smoothed = FloatArray(bucketCount)
        for (i in 0 until bucketCount) {
            val c = normalized[i]
            if (c <= 0.005f) {
                smoothed[i] = 0f
                continue
            }
            val l = if (i > 0 && normalized[i - 1] > 0.005f) normalized[i - 1] else c
            val r = if (i < bucketCount - 1 && normalized[i + 1] > 0.005f) normalized[i + 1] else c
            smoothed[i] = (l * 0.18f + c * 0.64f + r * 0.18f).coerceIn(0.14f, 1.0f)
        }
        return smoothed
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return -1
    }

    private fun formatDurationUs(format: MediaFormat, fallbackDurationMs: Long): Long {
        if (format.containsKey(MediaFormat.KEY_DURATION)) {
            val d = format.getLong(MediaFormat.KEY_DURATION)
            if (d > 0L) return d
        }
        return (fallbackDurationMs * 1000L).coerceAtLeast(0L)
    }

    private fun buildCacheKey(
        trackId: String,
        contentUri: String,
        durationMs: Long,
        fileSizeBytes: Long,
        bucketCount: Int,
    ): String {
        val raw = "$CACHE_VERSION|$trackId|$contentUri|$durationMs|$fileSizeBytes|$bucketCount"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        val sb = StringBuilder(24)
        for (i in 0 until 12) {
            val b = digest[i].toInt() and 0xFF
            sb.append(b.toString(16).padStart(2, '0'))
        }
        return sb.toString()
    }

    private fun readDiskCache(file: File, expectedBuckets: Int): FloatArray? {
        if (!file.exists()) return null
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size != expectedBuckets + 1 || bytes[0] != CACHE_VERSION) return null
            FloatArray(expectedBuckets) { idx ->
                val unsigned = bytes[idx + 1].toInt() and 0xFF
                if (unsigned == 0) 0f else (unsigned / 255f).coerceIn(0.02f, 1.0f)
            }
        }.getOrNull()
    }

    private fun writeDiskCache(file: File, amplitudes: FloatArray) {
        runCatching {
            file.parentFile?.mkdirs()
            val bytes = ByteArray(amplitudes.size + 1)
            bytes[0] = CACHE_VERSION
            for (i in amplitudes.indices) {
                val scaled = (abs(amplitudes[i]).coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
                bytes[i + 1] = scaled.toByte()
            }
            file.writeBytes(bytes)
        }
    }
}
