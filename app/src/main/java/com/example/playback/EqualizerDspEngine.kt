package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.data.EqualizerBandUi
import com.example.data.EqualizerConfig
import com.example.data.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class EqPreset(
    val name: String,
    val gainsMb: List<Int>,
    val bassBoost: Int = 0,
    val preampDb: Float = 0f,
)

/**
 * Ultra-light real-time 5-band biquad EQ engine wired directly into ExoPlayer's AudioSink.
 * Uses flat FloatArrays, fast polynomial soft-limiting (no per-sample tanh), and instant
 * zero-copy bypass whenever EQ is disabled or completely flat — ideal for low-end devices
 * and heavy gaming sessions.
 */
object SonoraEqEngine {
    val centerFrequenciesHz = listOf(60, 230, 910, 3600, 14000)
    const val MIN_MB: Short = -1200
    const val MAX_MB: Short = 1200

    val presets: List<EqPreset> = listOf(
        EqPreset("Plano", listOf(0, 0, 0, 0, 0), bassBoost = 0, preampDb = 0f),
        EqPreset("Bajos", listOf(700, 450, 0, -100, 100), bassBoost = 45, preampDb = -2f),
        EqPreset("Vocal", listOf(-250, 0, 450, 350, 100), bassBoost = 0, preampDb = -1f),
        EqPreset("Rock", listOf(450, 200, -150, 350, 500), bassBoost = 20, preampDb = -2f),
        EqPreset("Pop", listOf(200, 150, 250, 300, 200), bassBoost = 15, preampDb = -1f),
        EqPreset("Electrónica", listOf(650, 350, -150, 250, 550), bassBoost = 40, preampDb = -2.5f),
        EqPreset("Hip-Hop", listOf(750, 450, -50, 150, 300), bassBoost = 50, preampDb = -2.5f),
        EqPreset("Jazz", listOf(250, 100, 200, 150, 300), bassBoost = 10, preampDb = -1f),
        EqPreset("Clásica", listOf(300, 150, -100, 200, 350), bassBoost = 0, preampDb = -1f),
        EqPreset("Acústica", listOf(350, 250, 100, 250, 200), bassBoost = 10, preampDb = -1f),
    )

    @Volatile
    private var currentConfig: EqualizerConfig = EqualizerConfig()

    private val _state = MutableStateFlow(buildUiState(currentConfig))
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    @Volatile
    var version: Int = 0
        private set

    fun getConfig(): EqualizerConfig = currentConfig

    fun applyConfig(config: EqualizerConfig) {
        val sanitized = config.copy(
            bandsMb = if (config.bandsMb.size == centerFrequenciesHz.size) {
                config.bandsMb.map { it.coerceIn(MIN_MB.toInt(), MAX_MB.toInt()) }
            } else {
                List(centerFrequenciesHz.size) { 0 }
            },
            bassBoost = config.bassBoost.coerceIn(0, 100),
            preampDb = config.preampDb.coerceIn(-6f, 6f),
            virtualizer = config.virtualizer.coerceIn(0, 100),
        )
        currentConfig = sanitized
        version++
        _state.value = buildUiState(sanitized)
    }

    private fun buildUiState(config: EqualizerConfig): EqualizerState {
        val bands = centerFrequenciesHz.mapIndexed { idx, hz ->
            EqualizerBandUi(
                index = idx.toShort(),
                centerFreqHz = hz,
                levelMb = config.bandsMb.getOrElse(idx) { 0 }.toShort(),
                minMb = MIN_MB,
                maxMb = MAX_MB,
            )
        }
        return EqualizerState(
            isAvailable = true,
            isEnabled = config.enabled,
            bands = bands,
            presetNames = presets.map { it.name },
            currentPresetIndex = config.presetIndex,
            bassBoost = config.bassBoost,
            preampDb = config.preampDb,
            virtualizer = config.virtualizer,
        )
    }
}

private class FlatBiquadBank(private val filterCount: Int = 6) {
    // Coeffs packed as [b0, b1, b2, a1, a2] per filter (zero object allocations in hot loop)
    val c = FloatArray(filterCount * 5)
    val active = BooleanArray(filterCount)
    var activeCount: Int = 0
        private set

    // Delay lines packed as filterIdx * channelCount + ch
    var z1 = FloatArray(filterCount * 2)
    var z2 = FloatArray(filterCount * 2)
    var channelCount = 2

    fun ensureChannels(channels: Int) {
        if (channelCount == channels && z1.size == filterCount * channels) return
        channelCount = channels
        z1 = FloatArray(filterCount * channels)
        z2 = FloatArray(filterCount * channels)
    }

    fun clearState() {
        z1.fill(0f)
        z2.fill(0f)
    }

    private fun setIdentity(idx: Int) {
        val o = idx * 5
        c[o] = 1f; c[o + 1] = 0f; c[o + 2] = 0f; c[o + 3] = 0f; c[o + 4] = 0f
        active[idx] = false
    }

    private fun writeCoeffs(idx: Int, b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) {
        val invA0 = 1.0 / a0
        val o = idx * 5
        c[o] = (b0 * invA0).toFloat()
        c[o + 1] = (b1 * invA0).toFloat()
        c[o + 2] = (b2 * invA0).toFloat()
        c[o + 3] = (a1 * invA0).toFloat()
        c[o + 4] = (a2 * invA0).toFloat()
        active[idx] = true
    }

    fun setLowShelf(idx: Int, sampleRate: Double, freqHz: Double, gainDb: Double) {
        if (abs(gainDb) < 0.05) { setIdentity(idx); return }
        val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.42)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeFreq / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 * 0.7071067811865476 // sqrt(2)/2
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        writeCoeffs(
            idx,
            b0 = a * ((a + 1) - (a - 1) * cosW0 + twoSqrtAAlpha),
            b1 = 2.0 * a * ((a - 1) - (a + 1) * cosW0),
            b2 = a * ((a + 1) - (a - 1) * cosW0 - twoSqrtAAlpha),
            a0 = (a + 1) + (a - 1) * cosW0 + twoSqrtAAlpha,
            a1 = -2.0 * ((a - 1) + (a + 1) * cosW0),
            a2 = (a + 1) + (a - 1) * cosW0 - twoSqrtAAlpha,
        )
    }

    fun setHighShelf(idx: Int, sampleRate: Double, freqHz: Double, gainDb: Double) {
        if (abs(gainDb) < 0.05) { setIdentity(idx); return }
        val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeFreq / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 * 0.7071067811865476
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        writeCoeffs(
            idx,
            b0 = a * ((a + 1) + (a - 1) * cosW0 + twoSqrtAAlpha),
            b1 = -2.0 * a * ((a - 1) + (a + 1) * cosW0),
            b2 = a * ((a + 1) + (a - 1) * cosW0 - twoSqrtAAlpha),
            a0 = (a + 1) - (a - 1) * cosW0 + twoSqrtAAlpha,
            a1 = 2.0 * ((a - 1) - (a + 1) * cosW0),
            a2 = (a + 1) - (a - 1) * cosW0 - twoSqrtAAlpha,
        )
    }

    fun setPeaking(idx: Int, sampleRate: Double, freqHz: Double, gainDb: Double, q: Double = 1.15) {
        if (abs(gainDb) < 0.05) { setIdentity(idx); return }
        val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeFreq / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        writeCoeffs(
            idx,
            b0 = 1.0 + alpha * a,
            b1 = -2.0 * cosW0,
            b2 = 1.0 - alpha * a,
            a0 = 1.0 + alpha / a,
            a1 = -2.0 * cosW0,
            a2 = 1.0 - alpha / a,
        )
    }

    fun recomputeActiveCount() {
        var count = 0
        for (i in 0 until filterCount) if (active[i]) count++
        activeCount = count
    }
}

@OptIn(UnstableApi::class)
class SonoraEqualizerAudioProcessor : BaseAudioProcessor() {

    private var lastVersion = -1
    private var shouldProcess = false
    private var preampLinear = 1f
    private var virtualizerMix = 0f
    private val bank = FlatBiquadBank(6)
    private var analyzeScratch = ShortArray(2048)

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat,
    ): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        bank.ensureChannels(inputAudioFormat.channelCount)
        lastVersion = -1
        return inputAudioFormat
    }

    override fun onFlush() {
        bank.clearState()
        AudioReactiveEngine.reset()
    }

    override fun onReset() {
        bank.clearState()
        lastVersion = -1
        AudioReactiveEngine.reset()
    }

    private fun feedReactiveAnalyzer(inputBuffer: ByteBuffer, channels: Int, sampleRate: Int) {
        if (!AudioReactiveEngine.isAnalyzerActive) return
        val remaining = inputBuffer.remaining()
        val shortCount = remaining / 2
        if (shortCount <= 0) return
        val count = shortCount.coerceAtMost(analyzeScratch.size)
        val startPos = inputBuffer.position()
        val strideBytes = if (shortCount > count) (shortCount / count) * 2 else 2
        var pos = startPos
        var written = 0
        while (written < count && pos + 1 < startPos + remaining) {
            analyzeScratch[written] = inputBuffer.getShort(pos)
            written++
            pos += strideBytes
        }
        if (written > 0) {
            val effSr = if (strideBytes > 2) {
                (sampleRate / (strideBytes / 2)).coerceAtLeast(4000)
            } else sampleRate
            AudioReactiveEngine.analyzePcm16(
                samples = analyzeScratch,
                sampleCount = written,
                channels = channels,
                sampleRate = effSr,
            )
        }
    }

    private fun refreshCoeffsIfNeeded(sampleRate: Double) {
        val currentVer = SonoraEqEngine.version
        if (currentVer == lastVersion) return
        lastVersion = currentVer
        val cfg = SonoraEqEngine.getConfig()
        preampLinear = 10.0.pow(cfg.preampDb.toDouble() / 20.0).toFloat()
        virtualizerMix = ((cfg.virtualizer / 100f) * 0.45f)

        val bands = cfg.bandsMb
        val freqs = SonoraEqEngine.centerFrequenciesHz
        val bassDb = (cfg.bassBoost / 100.0) * 9.0

        bank.setLowShelf(0, sampleRate, 85.0, bassDb)
        bank.setLowShelf(1, sampleRate, freqs[0].toDouble(), bands.getOrElse(0) { 0 } / 100.0)
        bank.setPeaking(2, sampleRate, freqs[1].toDouble(), bands.getOrElse(1) { 0 } / 100.0)
        bank.setPeaking(3, sampleRate, freqs[2].toDouble(), bands.getOrElse(2) { 0 } / 100.0)
        bank.setPeaking(4, sampleRate, freqs[3].toDouble(), bands.getOrElse(3) { 0 } / 100.0)
        bank.setHighShelf(5, sampleRate, freqs[4].toDouble(), bands.getOrElse(4) { 0 } / 100.0)
        bank.recomputeActiveCount()

        val hasGainChange = abs(preampLinear - 1f) > 0.005f
        val hasVirt = virtualizerMix > 0.001f
        // Zero-copy fast bypass when disabled OR completely flat (saves massive CPU during games)
        shouldProcess = cfg.enabled && (bank.activeCount > 0 || hasGainChange || hasVirt)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val sampleRateInt = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val sampleRate = sampleRateInt.toDouble()
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        refreshCoeffsIfNeeded(sampleRate)

        // Feed real-time bass/volume/silence reactivity engine BEFORE consuming inputBuffer
        feedReactiveAnalyzer(inputBuffer, channels, sampleRateInt)

        val outputBuffer = replaceOutputBuffer(remaining)
        if (!shouldProcess) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val frameCount = remaining / (2 * channels)
        val coeffs = bank.c
        val active = bank.active
        val z1 = bank.z1
        val z2 = bank.z2
        val preampScale = preampLinear * INV_SHORT_MAX
        val virt = virtualizerMix

        if (channels == 2) {
            for (f in 0 until frameCount) {
                var l = inputBuffer.short * preampScale
                var r = inputBuffer.short * preampScale

                for (i in 0 until 6) {
                    if (!active[i]) continue
                    val co = i * 5
                    val b0 = coeffs[co]
                    val b1 = coeffs[co + 1]
                    val b2 = coeffs[co + 2]
                    val a1 = coeffs[co + 3]
                    val a2 = coeffs[co + 4]

                    val sL = i shl 1
                    val outL = b0 * l + z1[sL]
                    z1[sL] = b1 * l - a1 * outL + z2[sL]
                    z2[sL] = b2 * l - a2 * outL
                    l = outL

                    val sR = sL + 1
                    val outR = b0 * r + z1[sR]
                    z1[sR] = b1 * r - a1 * outR + z2[sR]
                    z2[sR] = b2 * r - a2 * outR
                    r = outR
                }

                if (virt > 0.001f) {
                    val mid = 0.5f * (l + r)
                    val side = 0.5f * (l - r) * (1f + virt)
                    l = mid + side
                    r = mid - side
                }

                outputBuffer.putShort(fastSoftLimitToShort(l))
                outputBuffer.putShort(fastSoftLimitToShort(r))
            }
        } else {
            for (f in 0 until frameCount) {
                for (ch in 0 until channels) {
                    var x = inputBuffer.short * preampScale
                    for (i in 0 until 6) {
                        if (!active[i]) continue
                        val co = i * 5
                        val si = i * channels + ch
                        val out = coeffs[co] * x + z1[si]
                        z1[si] = coeffs[co + 1] * x - coeffs[co + 3] * out + z2[si]
                        z2[si] = coeffs[co + 2] * x - coeffs[co + 4] * out
                        x = out
                    }
                    outputBuffer.putShort(fastSoftLimitToShort(x))
                }
            }
        }

        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
        outputBuffer.flip()
    }

    /**
     * Fast branchless rational soft-limiter (avoids expensive native tanh() per PCM sample).
     */
    private fun fastSoftLimitToShort(sample: Float): Short {
        val limited = when {
            sample > 0.90f -> {
                val d = sample - 0.90f
                0.90f + 0.10f * (d / (0.10f + d))
            }
            sample < -0.90f -> {
                val d = -sample - 0.90f
                -0.90f - 0.10f * (d / (0.10f + d))
            }
            else -> sample
        }
        return (limited * 32767f).toInt().coerceIn(-32768, 32767).toShort()
    }

    companion object {
        private const val INV_SHORT_MAX = 1f / 32768f
    }
}
