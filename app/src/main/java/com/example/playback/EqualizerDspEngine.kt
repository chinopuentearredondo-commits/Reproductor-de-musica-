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
import kotlin.math.tanh

data class EqPreset(
    val name: String,
    val gainsMb: List<Int>,
    val bassBoost: Int = 0,
    val preampDb: Float = 0f,
)

/**
 * Shared real-time 5-band parametric/shelving biquad EQ engine wired directly
 * into ExoPlayer's AudioSink inside [SonoraMediaService]. Works reliably on
 * every Android device, speaker, Bluetooth headset, and emulator without relying
 * on device-blocked android.media.audiofx.Equalizer(0, 0).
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

private data class BiquadCoeffs(
    val b0: Double = 1.0,
    val b1: Double = 0.0,
    val b2: Double = 0.0,
    val a1: Double = 0.0,
    val a2: Double = 0.0,
) {
    companion object {
        fun lowShelf(sampleRate: Double, freqHz: Double, gainDb: Double): BiquadCoeffs {
            if (abs(gainDb) < 0.05) return BiquadCoeffs()
            val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.42)
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * safeFreq / sampleRate
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / 2.0 * sqrt(2.0)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

            val b0 = a * ((a + 1) - (a - 1) * cosW0 + twoSqrtAAlpha)
            val b1 = 2.0 * a * ((a - 1) - (a + 1) * cosW0)
            val b2 = a * ((a + 1) - (a - 1) * cosW0 - twoSqrtAAlpha)
            val a0 = (a + 1) + (a - 1) * cosW0 + twoSqrtAAlpha
            val a1 = -2.0 * ((a - 1) + (a + 1) * cosW0)
            val a2 = (a + 1) + (a - 1) * cosW0 - twoSqrtAAlpha

            return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
        }

        fun highShelf(sampleRate: Double, freqHz: Double, gainDb: Double): BiquadCoeffs {
            if (abs(gainDb) < 0.05) return BiquadCoeffs()
            val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * safeFreq / sampleRate
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / 2.0 * sqrt(2.0)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

            val b0 = a * ((a + 1) + (a - 1) * cosW0 + twoSqrtAAlpha)
            val b1 = -2.0 * a * ((a - 1) + (a + 1) * cosW0)
            val b2 = a * ((a + 1) + (a - 1) * cosW0 - twoSqrtAAlpha)
            val a0 = (a + 1) - (a - 1) * cosW0 + twoSqrtAAlpha
            val a1 = 2.0 * ((a - 1) - (a + 1) * cosW0)
            val a2 = (a + 1) - (a - 1) * cosW0 - twoSqrtAAlpha

            return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
        }

        fun peaking(sampleRate: Double, freqHz: Double, gainDb: Double, q: Double = 1.15): BiquadCoeffs {
            if (abs(gainDb) < 0.05) return BiquadCoeffs()
            val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * safeFreq / sampleRate
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)

            val b0 = 1.0 + alpha * a
            val b1 = -2.0 * cosW0
            val b2 = 1.0 - alpha * a
            val a0 = 1.0 + alpha / a
            val a1 = -2.0 * cosW0
            val a2 = 1.0 - alpha / a

            return BiquadCoeffs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
        }
    }
}

@OptIn(UnstableApi::class)
class SonoraEqualizerAudioProcessor : BaseAudioProcessor() {

    private var lastVersion = -1
    private var enabled = false
    private var preampLinear = 1.0
    private var virtualizerMix = 0.0
    private var coeffs: Array<BiquadCoeffs> = Array(6) { BiquadCoeffs() }
    // Delay lines indexed as [filterIndex][channelIndex]
    private var z1: Array<DoubleArray> = Array(6) { DoubleArray(2) }
    private var z2: Array<DoubleArray> = Array(6) { DoubleArray(2) }

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat,
    ): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        val ch = inputAudioFormat.channelCount
        z1 = Array(6) { DoubleArray(ch) }
        z2 = Array(6) { DoubleArray(ch) }
        lastVersion = -1
        return inputAudioFormat
    }

    override fun onFlush() {
        for (i in z1.indices) {
            z1[i].fill(0.0)
            z2[i].fill(0.0)
        }
    }

    override fun onReset() {
        onFlush()
        lastVersion = -1
    }

    private fun refreshCoeffsIfNeeded(sampleRate: Double) {
        val currentVer = SonoraEqEngine.version
        if (currentVer == lastVersion) return
        lastVersion = currentVer
        val cfg = SonoraEqEngine.getConfig()
        enabled = cfg.enabled
        preampLinear = 10.0.pow(cfg.preampDb.toDouble() / 20.0)
        virtualizerMix = (cfg.virtualizer / 100.0) * 0.45

        val bands = cfg.bandsMb
        val freqs = SonoraEqEngine.centerFrequenciesHz
        val bassDb = (cfg.bassBoost / 100.0) * 9.0 // up to +9 dB dedicated sub-bass shelf

        coeffs = arrayOf(
            // Extra smooth bass boost shelf at 85 Hz
            BiquadCoeffs.lowShelf(sampleRate, 85.0, bassDb),
            // 5-band graphic EQ
            BiquadCoeffs.lowShelf(sampleRate, freqs[0].toDouble(), bands.getOrElse(0) { 0 } / 100.0),
            BiquadCoeffs.peaking(sampleRate, freqs[1].toDouble(), bands.getOrElse(1) { 0 } / 100.0),
            BiquadCoeffs.peaking(sampleRate, freqs[2].toDouble(), bands.getOrElse(2) { 0 } / 100.0),
            BiquadCoeffs.peaking(sampleRate, freqs[3].toDouble(), bands.getOrElse(3) { 0 } / 100.0),
            BiquadCoeffs.highShelf(sampleRate, freqs[4].toDouble(), bands.getOrElse(4) { 0 } / 100.0),
        )
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val sampleRate = inputAudioFormat.sampleRate.toDouble().coerceAtLeast(8000.0)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        refreshCoeffsIfNeeded(sampleRate)

        val outputBuffer = replaceOutputBuffer(remaining)
        if (!enabled) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val frameCount = remaining / (2 * channels)
        val localCoeffs = coeffs
        val localZ1 = z1
        val localZ2 = z2
        val localPreamp = preampLinear
        val localVirt = virtualizerMix

        if (channels == 2) {
            for (f in 0 until frameCount) {
                var l = (inputBuffer.short / 32768.0) * localPreamp
                var r = (inputBuffer.short / 32768.0) * localPreamp

                for (i in 0 until 6) {
                    val c = localCoeffs[i]
                    val outL = c.b0 * l + localZ1[i][0]
                    localZ1[i][0] = c.b1 * l - c.a1 * outL + localZ2[i][0]
                    localZ2[i][0] = c.b2 * l - c.a2 * outL
                    l = outL

                    val outR = c.b0 * r + localZ1[i][1]
                    localZ1[i][1] = c.b1 * r - c.a1 * outR + localZ2[i][1]
                    localZ2[i][1] = c.b2 * r - c.a2 * outR
                    r = outR
                }

                // Stereo widener / virtualizer (mid-side processing)
                if (localVirt > 0.001) {
                    val mid = 0.5 * (l + r)
                    val side = 0.5 * (l - r) * (1.0 + localVirt)
                    l = mid + side
                    r = mid - side
                }

                outputBuffer.putShort(softLimitToShort(l))
                outputBuffer.putShort(softLimitToShort(r))
            }
        } else {
            for (f in 0 until frameCount) {
                for (ch in 0 until channels) {
                    var x = (inputBuffer.short / 32768.0) * localPreamp
                    for (i in 0 until 6) {
                        val c = localCoeffs[i]
                        val out = c.b0 * x + localZ1[i][ch]
                        localZ1[i][ch] = c.b1 * x - c.a1 * out + localZ2[i][ch]
                        localZ2[i][ch] = c.b2 * x - c.a2 * out
                        x = out
                    }
                    outputBuffer.putShort(softLimitToShort(x))
                }
            }
        }

        // Preserve any trailing odd bytes (should never happen for aligned 16-bit PCM)
        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
        outputBuffer.flip()
    }

    private fun softLimitToShort(sample: Double): Short {
        val limited = when {
            sample > 0.90 -> 0.90 + 0.10 * tanh((sample - 0.90) / 0.10)
            sample < -0.90 -> -0.90 + 0.10 * tanh((sample + 0.90) / 0.10)
            else -> sample
        }
        return (limited * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
    }
}
