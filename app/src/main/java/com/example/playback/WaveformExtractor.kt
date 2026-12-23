package com.example.playback

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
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
 * using Android's MediaExtractor + MediaCodec. Requires zero extra permissions (no RECORD_AUDIO)
 * and zero new dependencies. Results are cached in a small LRU memory cache and compact
 * ~200-byte binary files in cacheDir/waveforms so each track is analyzed only once.
 */
object WaveformExtractor {
    private const val CACHE_VERSION: Byte = 2
    private const val CACHE_DIR_NAME = "waveforms"
    private const val DEFAULT_BUCKETS = 200
    private const val MAX_SEQUENTIAL_DURATION_US = 45_000_000L // 45s -> full decode
    private const val BUFFERS_PER_SAMPLED_BUCKET = 3 // ~60-90ms window per bucket
    private const val MAX_DECODE_INPUT_ITERATIONS = 16_000
    private const val MIN_POPULATED_BUCKETS_FOR_SEEK = 16

    private val memoryCache = LruCache<String, FloatArray>(32)
    private val extractSemaphore = Semaphore(1)

    suspend fun extractWaveform(
        context: Context,
        trackId: String,
        contentUri: String,
        durationMs: Long,
        fileSizeBytes: Long,
        bucketCount: Int = DEFAULT_BUCKETS,
    ): WaveformResult = withContext(Dispatchers.IO) {
        val safeBuckets = bucketCount.coerceIn(64, 320)
        val cacheKey = buildCacheKey(trackId, contentUri, durationMs, fileSizeBytes, safeBuckets)

        synchronized(memoryCache) {
            memoryCache.get(cacheKey)?.let { cached ->
                return@withContext WaveformResult(cached, isReal = true)
            }
        }

        val appContext = context.applicationContext
        val cacheFile = File(File(appContext.cacheDir, CACHE_DIR_NAME), "$cacheKey.wf")
        readDiskCache(cacheFile, safeBuckets)?.let { diskCached ->
            synchronized(memoryCache) {
                memoryCache.put(cacheKey, diskCached)
            }
            return@withContext WaveformResult(diskCached, isReal = true)
        }

        extractSemaphore.withPermit {
            // Re-check caches after waiting on permit
            synchronized(memoryCache) {
                memoryCache.get(cacheKey)?.let { cached ->
                    return@withPermit WaveformResult(cached, isReal = true)
                }
            }
            readDiskCache(cacheFile, safeBuckets)?.let { diskCached ->
                synchronized(memoryCache) {
                    memoryCache.put(cacheKey, diskCached)
                }
                return@withPermit WaveformResult(diskCached, isReal = true)
            }

            currentCoroutineContext().ensureActive()
            val extracted = runCatching {
                decodeWaveformFromUri(appContext, contentUri, durationMs, safeBuckets)
            }.getOrNull()

            if (extracted != null) {
                synchronized(memoryCache) {
                    memoryCache.put(cacheKey, extracted)
                }
                writeDiskCache(cacheFile, extracted)
                WaveformResult(extracted, isReal = true)
            } else {
                WaveformResult(FloatArray(safeBuckets) { 0.08f }, isReal = false)
            }
        }
    }

    private suspend fun decodeWaveformFromUri(
        context: Context,
        contentUri: String,
        fallbackDurationMs: Long,
        bucketCount: Int,
    ): FloatArray? {
        val uri = runCatching { Uri.parse(contentUri) }.getOrNull() ?: return null
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val audioTrackIndex = findAudioTrackIndex(extractor)
            if (audioTrackIndex < 0) return null
            extractor.selectTrack(audioTrackIndex)

            val format = extractor.getTrackFormat(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val durationUs = formatDurationUs(format, fallbackDurationMs)
            if (durationUs <= 0L) return null

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bucketSums = DoubleArray(bucketCount)
            val bucketCounts = LongArray(bucketCount)

            val initialPcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }

            val success = if (durationUs <= MAX_SEQUENTIAL_DURATION_US) {
                decodeSequential(
                    extractor = extractor,
                    codec = codec,
                    durationUs = durationUs,
                    bucketCount = bucketCount,
                    initialPcmEncoding = initialPcmEncoding,
                    bucketSums = bucketSums,
                    bucketCounts = bucketCounts,
                )
            } else {
                val seekOk = decodeSampledBySeek(
                    extractor = extractor,
                    codec = codec,
                    durationUs = durationUs,
                    bucketCount = bucketCount,
                    initialPcmEncoding = initialPcmEncoding,
                    bucketSums = bucketSums,
                    bucketCounts = bucketCounts,
                )
                if (seekOk) {
                    true
                } else {
                    // Fallback to sequential decode for containers without reliable sync points
                    bucketSums.fill(0.0)
                    bucketCounts.fill(0L)
                    codec.flush()
                    extractor.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    decodeSequential(
                        extractor = extractor,
                        codec = codec,
                        durationUs = durationUs,
                        bucketCount = bucketCount,
                        initialPcmEncoding = initialPcmEncoding,
                        bucketSums = bucketSums,
                        bucketCounts = bucketCounts,
                    )
                }
            }

            if (!success) return null
            return buildNormalizedEnvelope(bucketSums, bucketCounts, bucketCount)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private suspend fun decodeSampledBySeek(
        extractor: MediaExtractor,
        codec: MediaCodec,
        durationUs: Long,
        bucketCount: Int,
        initialPcmEncoding: Int,
        bucketSums: DoubleArray,
        bucketCounts: LongArray,
    ): Boolean {
        val info = MediaCodec.BufferInfo()
        var pcmEncoding = initialPcmEncoding
        var populatedBuckets = 0

        for (bucketIdx in 0 until bucketCount) {
            currentCoroutineContext().ensureActive()
            val targetUs = ((bucketIdx + 0.5) / bucketCount * durationUs).toLong()
                .coerceIn(0L, (durationUs - 10_000L).coerceAtLeast(0L))

            extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            codec.flush()

            var decodedFrames = 0
            var inputDone = false
            var outputDone = false
            var attempts = 0
            var localSum = 0.0
            var localCount = 0L

            while (!outputDone && decodedFrames < BUFFERS_PER_SAMPLED_BUCKET && attempts < 24) {
                attempts++
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(8_000L)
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

                val outIdx = codec.dequeueOutputBuffer(info, 8_000L)
                when {
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            val (sumSq, count) = accumulateBufferEnergy(outBuf, info, pcmEncoding)
                            if (count > 0L) {
                                localSum += sumSq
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
                bucketCounts[bucketIdx] += localCount
                populatedBuckets++
            }
        }

        return populatedBuckets >= min(MIN_POPULATED_BUCKETS_FOR_SEEK, bucketCount / 4)
    }

    private suspend fun decodeSequential(
        extractor: MediaExtractor,
        codec: MediaCodec,
        durationUs: Long,
        bucketCount: Int,
        initialPcmEncoding: Int,
        bucketSums: DoubleArray,
        bucketCounts: LongArray,
    ): Boolean {
        val info = MediaCodec.BufferInfo()
        var pcmEncoding = initialPcmEncoding
        var inputDone = false
        var outputDone = false
        var iterations = 0
        var totalSamples = 0L

        while (!outputDone && iterations < MAX_DECODE_INPUT_ITERATIONS) {
            if (iterations % 64 == 0) {
                currentCoroutineContext().ensureActive()
            }
            iterations++

            if (!inputDone) {
                val inIdx = codec.dequeueInputBuffer(8_000L)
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

            val outIdx = codec.dequeueOutputBuffer(info, 8_000L)
            when {
                outIdx >= 0 -> {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        val pts = info.presentationTimeUs.coerceIn(0L, durationUs)
                        val bucketIdx = ((pts.toDouble() / durationUs.toDouble()) * bucketCount)
                            .toInt()
                            .coerceIn(0, bucketCount - 1)
                        val (sumSq, count) = accumulateBufferEnergy(outBuf, info, pcmEncoding)
                        if (count > 0L) {
                            bucketSums[bucketIdx] += sumSq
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

    /**
     * Sub-samples PCM buffer frames quickly to compute mean-square energy for the bucket.
     * Supports 16-bit PCM (most common), 32-bit float PCM, and unsigned 8-bit PCM.
     */
    private fun accumulateBufferEnergy(
        buffer: ByteBuffer,
        info: MediaCodec.BufferInfo,
        pcmEncoding: Int,
    ): Pair<Double, Long> {
        val duplicate = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val start = info.offset.coerceIn(0, duplicate.capacity())
        val end = (info.offset + info.size).coerceIn(start, duplicate.capacity())
        duplicate.position(start)
        duplicate.limit(end)

        var sumSq = 0.0
        var count = 0L

        when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val floatCount = duplicate.remaining() / 4
                val stride = max(1, floatCount / 128)
                var i = 0
                while (i < floatCount) {
                    val v = duplicate.getFloat(start + i * 4).toDouble().coerceIn(-1.0, 1.0)
                    sumSq += v * v
                    count++
                    i += stride
                }
            }

            AudioFormat.ENCODING_PCM_8BIT -> {
                val byteCount = duplicate.remaining()
                val stride = max(1, byteCount / 128)
                var i = 0
                while (i < byteCount) {
                    val raw = duplicate.get(start + i).toInt() and 0xFF
                    val v = (raw - 128) / 128.0
                    sumSq += v * v
                    count++
                    i += stride
                }
            }

            else -> {
                // Default ENCODING_PCM_16BIT
                val shortCount = duplicate.remaining() / 2
                val stride = max(1, shortCount / 160)
                var i = 0
                while (i < shortCount) {
                    val sample = duplicate.getShort(start + i * 2).toDouble() / 32768.0
                    sumSq += sample * sample
                    count++
                    i += stride
                }
            }
        }

        return sumSq to count
    }

    private fun buildNormalizedEnvelope(
        bucketSums: DoubleArray,
        bucketCounts: LongArray,
        bucketCount: Int,
    ): FloatArray {
        val raw = FloatArray(bucketCount)
        val populated = BooleanArray(bucketCount)
        var anyPopulated = false

        for (i in 0 until bucketCount) {
            if (bucketCounts[i] > 0L) {
                raw[i] = sqrt(bucketSums[i] / bucketCounts[i].toDouble()).toFloat()
                populated[i] = true
                anyPopulated = true
            }
        }
        if (!anyPopulated) {
            return FloatArray(bucketCount) { 0.08f }
        }

        // Fill any missing bucket via nearest populated linear interpolation (never random!)
        var lastIdx = -1
        for (i in 0 until bucketCount) {
            if (populated[i]) {
                if (lastIdx >= 0 && i - lastIdx > 1) {
                    val startVal = raw[lastIdx]
                    val endVal = raw[i]
                    val span = (i - lastIdx).toFloat()
                    for (j in (lastIdx + 1) until i) {
                        val t = (j - lastIdx) / span
                        raw[j] = startVal + (endVal - startVal) * t
                    }
                } else if (lastIdx == -1 && i > 0) {
                    for (j in 0 until i) {
                        raw[j] = raw[i]
                    }
                }
                lastIdx = i
            }
        }
        if (lastIdx in 0 until (bucketCount - 1)) {
            for (j in (lastIdx + 1) until bucketCount) {
                raw[j] = raw[lastIdx]
            }
        }

        // Normalize against 97th percentile so rare single-sample spikes don't crush dynamic range
        val sorted = raw.copyOf().apply { sort() }
        val p97Index = ceil((sorted.size - 1) * 0.97).toInt().coerceIn(0, sorted.lastIndex)
        val peak = max(sorted[p97Index], (sorted.lastOrNull() ?: 0f) * 0.7f).coerceAtLeast(0.005f)

        val normalized = FloatArray(bucketCount)
        for (i in 0 until bucketCount) {
            val ratio = (raw[i] / peak).coerceIn(0f, 1.15f)
            // Keep quiet/silent parts visibly low while loud drops clearly soar
            val value = if (ratio < 0.04f) {
                0.02f
            } else {
                ratio.coerceIn(0f, 1f).pow(0.88f)
            }
            normalized[i] = value.coerceIn(0.02f, 1.0f)
        }

        // Tiny 3-tap smoothing so abrupt seek-boundary jitter softens without flattening beats
        val smoothed = FloatArray(bucketCount)
        for (i in 0 until bucketCount) {
            val prev = if (i > 0) normalized[i - 1] else normalized[i]
            val curr = normalized[i]
            val next = if (i < bucketCount - 1) normalized[i + 1] else normalized[i]
            smoothed[i] = (prev * 0.14f + curr * 0.72f + next * 0.14f).coerceIn(0.02f, 1.0f)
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
                (unsigned / 255f).coerceIn(0.02f, 1.0f)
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
