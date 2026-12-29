package com.example.playback

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Lock-free, zero-allocation real-time audio reactivity analyzer fed directly from
 * ExoPlayer's PCM stream inside SonoraEqualizerAudioProcessor.
 *
 * Works across EVERY audio format ExoPlayer decodes (MP3, OPUS, OGG, FLAC, AAC/M4A, WAV, WebM)
 * with zero extra permissions (no RECORD_AUDIO) and negligible CPU overhead.
 */
object AudioReactiveEngine {

    @Volatile var subBassLevel: Float = 0f
        private set

    @Volatile var bassLevel: Float = 0f
        private set

    @Volatile var midLevel: Float = 0f
        private set

    @Volatile var trebleLevel: Float = 0f
        private set

    @Volatile var volumeLevel: Float = 0f
        private set

    @Volatile var beatPulse: Float = 0f
        private set

    @Volatile var isSilent: Boolean = true
        private set

    @Volatile var lastUpdateNanos: Long = 0L
        private set

    // Toggle to avoid even minimal math when user isn't viewing reactive UI
    @Volatile var isAnalyzerActive: Boolean = true

    // Live per-track waveform bucket fallback (300 buckets) filled directly from real decoded PCM
    private const val LIVE_BUCKETS = WaveformExtractor.DEFAULT_BUCKETS
    @Volatile private var activeTrackId: String = ""
    @Volatile private var activeTrackDurationMs: Long = 0L
    private val liveBuckets = FloatArray(LIVE_BUCKETS)
    private val liveHits = BooleanArray(LIVE_BUCKETS)
    @Volatile private var livePeak: Float = 0.08f
    @Volatile private var liveVersion: Int = 0

    // Internal DSP filter states (accessed strictly on the audio rendering thread)
    private var subLpState = 0f
    private var lpState = 0f
    private var prevSample = 0f
    private var avgBass = 0.045f
    private var smoothSubBass = 0f
    private var smoothBass = 0f
    private var smoothMid = 0f
    private var smoothTreble = 0f
    private var smoothVol = 0f
    private var smoothBeat = 0f
    private var lastSampleRate = 0

    // Cached 1-pole filter coefficients
    private var subLpAlpha = 0.015f
    private var lpAlpha = 0.025f

    fun setActiveTrack(trackId: String, durationMs: Long) {
        if (trackId == activeTrackId) {
            if (durationMs > 0L) activeTrackDurationMs = durationMs
            return
        }
        activeTrackId = trackId
        activeTrackDurationMs = durationMs
        liveBuckets.fill(0f)
        liveHits.fill(false)
        livePeak = 0.08f
        liveVersion++
    }

    fun getLiveWaveformVersion(trackId: String): Int {
        return if (trackId == activeTrackId) liveVersion else 0
    }

    fun copyLiveWaveform(trackId: String, out: FloatArray): Boolean {
        if (trackId != activeTrackId || out.size != LIVE_BUCKETS) return false
        val peak = livePeak.coerceAtLeast(0.05f)
        var any = false
        for (i in 0 until LIVE_BUCKETS) {
            if (liveHits[i]) {
                val rel = (liveBuckets[i] / peak).coerceIn(0f, 1f)
                out[i] = rel.pow(1.3f).coerceIn(0.025f, 1f)
                any = true
            } else {
                out[i] = 0f
            }
        }
        return any
    }

    fun recordLiveBucketAtPosition(trackId: String, positionMs: Long, durationMs: Long) {
        if (trackId != activeTrackId || durationMs <= 0L) return
        val idx = ((positionMs.toDouble() / durationMs.toDouble()) * LIVE_BUCKETS)
            .toInt()
            .coerceIn(0, LIVE_BUCKETS - 1)
        val v = volumeLevel
        if (v > liveBuckets[idx] || !liveHits[idx]) {
            liveBuckets[idx] = if (liveHits[idx]) liveBuckets[idx] * 0.45f + v * 0.55f else v
            liveHits[idx] = true
            if (liveBuckets[idx] > livePeak) {
                livePeak = liveBuckets[idx]
            }
            liveVersion++
        }
    }

    fun reset() {
        subLpState = 0f
        lpState = 0f
        prevSample = 0f
        smoothSubBass = 0f
        smoothBass = 0f
        smoothMid = 0f
        smoothTreble = 0f
        smoothVol = 0f
        smoothBeat = 0f
        avgBass = 0.045f
        subBassLevel = 0f
        bassLevel = 0f
        midLevel = 0f
        trebleLevel = 0f
        volumeLevel = 0f
        beatPulse = 0f
        isSilent = true
        lastUpdateNanos = System.nanoTime()
    }

    /**
     * Analyzes a raw interleaved 16-bit PCM ByteBuffer slice without modifying its position/limit.
     * Uses strided sub-sampling for ultra-low CPU cost (~microseconds per audio buffer).
     */
    fun analyzePcm16(
        samples: ShortArray,
        sampleCount: Int,
        channels: Int,
        sampleRate: Int,
    ) {
        if (!isAnalyzerActive || sampleCount <= 0 || channels <= 0 || sampleRate <= 0) return

        val stride = 4
        val effSr = (sampleRate / stride).coerceAtLeast(1000)
        if (sampleRate != lastSampleRate) {
            lastSampleRate = sampleRate
            // ~95 Hz low-pass isolates kick drums & 808 sub-bass for ultra-responsive bubble pulses
            subLpAlpha = (1.0 - exp(-2.0 * PI * 95.0 / effSr)).toFloat().coerceIn(0.008f, 0.45f)
            // ~180 Hz 1-pole low-pass cutoff for punchy bass isolation
            lpAlpha = (1.0 - exp(-2.0 * PI * 180.0 / effSr)).toFloat().coerceIn(0.01f, 0.5f)
        }

        val frameStep = channels * stride
        val frames = sampleCount / frameStep
        if (frames <= 0) return

        var sumAll = 0.0
        var sumSub = 0.0
        var sumBass = 0.0
        var sumTreble = 0.0
        var localSubLp = subLpState
        var localLp = lpState
        var localPrev = prevSample
        val sAlpha = subLpAlpha
        val alpha = lpAlpha
        val invShort = INV_SHORT_MAX

        var idx = 0
        var count = 0
        while (idx < sampleCount) {
            val mono = if (channels >= 2 && idx + 1 < sampleCount) {
                (samples[idx] + samples[idx + 1]) * 0.5f * invShort
            } else {
                samples[idx] * invShort
            }

            localSubLp += sAlpha * (mono - localSubLp)
            localLp += alpha * (mono - localLp)
            val hp = mono - localPrev
            localPrev = mono

            sumAll += (mono * mono)
            sumSub += (localSubLp * localSubLp)
            sumBass += (localLp * localLp)
            sumTreble += (hp * hp)
            count++
            idx += frameStep
        }

        subLpState = localSubLp
        lpState = localLp
        prevSample = localPrev
        if (count == 0) return

        val invN = 1.0 / count.toDouble()
        val rmsAll = sqrt(sumAll * invN).toFloat()
        val rmsSub = sqrt(sumSub * invN).toFloat()
        val rmsBass = sqrt(sumBass * invN).toFloat()
        val rmsTreble = sqrt(sumTreble * invN).toFloat()

        val rawVol = (rmsAll * 4.5f).coerceIn(0f, 1f)
        val rawSub = (rmsSub * 7.6f).coerceIn(0f, 1f)
        val rawBass = (rmsBass * 6.4f).coerceIn(0f, 1f)
        val rawTreble = (rmsTreble * 4.6f).coerceIn(0f, 1f)
        val rawMid = ((rawVol * 1.28f) - (rawBass * 0.28f) - (rawTreble * 0.22f)).coerceIn(0f, 1f)

        // Responsive dynamic baseline for punchy kick/drop detection across all genres
        val bassCombined = (rawSub * 0.55f + rawBass * 0.45f)
        avgBass = avgBass * 0.89f + bassCombined * 0.11f
        val kickExcess = (bassCombined - avgBass * 1.06f).coerceAtLeast(0f)
        val rawBeat = if (bassCombined > 0.06f) min(1f, kickExcess * 6.0f) else 0f

        smoothVol = if (rawVol > smoothVol) smoothVol * 0.18f + rawVol * 0.82f else smoothVol * 0.72f + rawVol * 0.28f
        smoothSubBass = if (rawSub > smoothSubBass) smoothSubBass * 0.10f + rawSub * 0.90f else smoothSubBass * 0.68f + rawSub * 0.32f
        smoothBass = if (rawBass > smoothBass) smoothBass * 0.12f + rawBass * 0.88f else smoothBass * 0.70f + rawBass * 0.30f
        smoothMid = if (rawMid > smoothMid) smoothMid * 0.20f + rawMid * 0.80f else smoothMid * 0.74f + rawMid * 0.26f
        smoothTreble = if (rawTreble > smoothTreble) smoothTreble * 0.18f + rawTreble * 0.82f else smoothTreble * 0.74f + rawTreble * 0.26f
        smoothBeat = if (rawBeat > smoothBeat) rawBeat else smoothBeat * 0.66f

        volumeLevel = smoothVol
        subBassLevel = smoothSubBass
        bassLevel = smoothBass
        midLevel = smoothMid
        trebleLevel = smoothTreble
        beatPulse = smoothBeat
        isSilent = smoothVol < 0.012f && abs(rawVol) < 0.012f
        lastUpdateNanos = System.nanoTime()
    }

    private const val INV_SHORT_MAX = 1f / 32768f
}
