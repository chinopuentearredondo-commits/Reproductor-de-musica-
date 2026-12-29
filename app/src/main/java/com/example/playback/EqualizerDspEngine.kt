package com.example.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.data.CustomEqPreset
import com.example.data.EqualizerBandUi
import com.example.data.EqualizerConfig
import com.example.data.EqualizerState
import com.example.data.ReverbPreset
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
    val trebleBoost: Int = 0,
    val toneEnabled: Boolean = false,
    val preampDb: Float = 0f,
)

/**
 * High-precision, ultra-light real-time 10-band biquad EQ engine wired directly into ExoPlayer's
 * AudioSink. Includes Tone shelves (Graves / Agudos), toggleable soft-limiter, lightweight
 * pre-allocated stereo comb reverb (zero allocation, bypassed when off), L/R balance, mono mix,
 * and stereo virtualizer.
 */
object SonoraEqEngine {
    val centerFrequenciesHz = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
    val bandShortLabels = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")

    const val MIN_MB: Short = -1500
    const val MAX_MB: Short = 1500
    const val MIN_PREAMP_DB: Float = -12f
    const val MAX_PREAMP_DB: Float = 6f

    val presets: List<EqPreset> = listOf(
        EqPreset("Plano", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0), bassBoost = 0, trebleBoost = 0, preampDb = 0f),
        EqPreset("Graves", listOf(750, 680, 520, 260, 40, -100, -100, 0, 120, 180), bassBoost = 45, trebleBoost = 10, toneEnabled = true, preampDb = -2.5f),
        EqPreset("Vocal", listOf(-300, -250, -100, 150, 420, 520, 440, 260, 60, -80), bassBoost = 0, trebleBoost = 15, toneEnabled = true, preampDb = -1.5f),
        EqPreset("Rock", listOf(480, 420, 260, 80, -160, -80, 180, 380, 480, 420), bassBoost = 25, trebleBoost = 25, toneEnabled = true, preampDb = -2.0f),
        EqPreset("Pop", listOf(-120, 160, 340, 380, 240, 40, -60, 120, 280, 320), bassBoost = 20, trebleBoost = 20, toneEnabled = true, preampDb = -1.5f),
        EqPreset("Electrónica", listOf(620, 560, 320, 60, -180, -40, 220, 460, 580, 520), bassBoost = 50, trebleBoost = 35, toneEnabled = true, preampDb = -3.0f),
        EqPreset("Hip-Hop", listOf(720, 660, 420, 160, -60, -100, 80, 200, 320, 360), bassBoost = 55, trebleBoost = 15, toneEnabled = true, preampDb = -3.0f),
        EqPreset("Jazz", listOf(300, 240, 120, 180, -120, -100, 60, 180, 300, 360), bassBoost = 15, trebleBoost = 18, toneEnabled = false, preampDb = -1.0f),
        EqPreset("Clásica", listOf(360, 280, 180, 80, -80, -80, 100, 260, 360, 420), bassBoost = 0, trebleBoost = 20, toneEnabled = false, preampDb = -1.0f),
        EqPreset("Acústica", listOf(320, 260, 180, 80, 120, 220, 300, 260, 180, 120), bassBoost = 15, trebleBoost = 15, toneEnabled = false, preampDb = -1.0f),
        EqPreset("Club", listOf(560, 520, 300, 120, 60, 180, 260, 340, 420, 380), bassBoost = 40, trebleBoost = 25, toneEnabled = true, preampDb = -2.5f),
        EqPreset("Altavoces", listOf(-250, 120, 380, 260, 40, 120, 320, 460, 340, 160), bassBoost = 18, trebleBoost = 28, toneEnabled = true, preampDb = -1.5f),
    )

    @Volatile
    private var currentConfig: EqualizerConfig = EqualizerConfig()

    @Volatile
    private var currentCustomPresets: List<CustomEqPreset> = emptyList()

    private val _state = MutableStateFlow(buildUiState(currentConfig, currentCustomPresets))
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    @Volatile
    var version: Int = 0
        private set

    fun getConfig(): EqualizerConfig = currentConfig

    fun getCustomPresets(): List<CustomEqPreset> = currentCustomPresets

    fun applyConfig(config: EqualizerConfig, customPresets: List<CustomEqPreset> = currentCustomPresets) {
        val sanitized = config.copy(
            bandsMb = if (config.bandsMb.size == centerFrequenciesHz.size) {
                config.bandsMb.map { it.coerceIn(MIN_MB.toInt(), MAX_MB.toInt()) }
            } else {
                List(centerFrequenciesHz.size) { 0 }
            },
            bassBoost = config.bassBoost.coerceIn(0, 100),
            trebleBoost = config.trebleBoost.coerceIn(0, 100),
            preampDb = config.preampDb.coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB),
            virtualizer = config.virtualizer.coerceIn(0, 100),
            reverbMix = config.reverbMix.coerceIn(0, 100),
            balance = config.balance.coerceIn(-1f, 1f),
        )
        currentConfig = sanitized
        currentCustomPresets = customPresets
        version++
        _state.value = buildUiState(sanitized, customPresets)
    }

    fun applyCustomPresets(customPresets: List<CustomEqPreset>) {
        currentCustomPresets = customPresets
        _state.value = buildUiState(currentConfig, customPresets)
    }

    private fun buildUiState(
        config: EqualizerConfig,
        customPresets: List<CustomEqPreset>,
    ): EqualizerState {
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
            customPresets = customPresets,
            currentPresetIndex = config.presetIndex,
            bassBoost = config.bassBoost,
            trebleBoost = config.trebleBoost,
            toneEnabled = config.toneEnabled,
            limiterEnabled = config.limiterEnabled,
            preampDb = config.preampDb,
            virtualizer = config.virtualizer,
            reverbEnabled = config.reverbEnabled,
            reverbPreset = config.reverbPreset,
            reverbMix = config.reverbMix,
            balance = config.balance,
            monoEnabled = config.monoEnabled,
        )
    }
}

private class FlatBiquadBank(private val filterCount: Int = 12) {
    val c = FloatArray(filterCount * 5)
    val active = BooleanArray(filterCount)
    var activeCount: Int = 0
        private set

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
        val alpha = sinW0 * 0.7071067811865476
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

    fun setPeaking(idx: Int, sampleRate: Double, freqHz: Double, gainDb: Double, q: Double = 1.41) {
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

/**
 * Lightweight pre-allocated stereo comb reverb (two damped combs per channel).
 * Zero heap allocations in the audio loop and skipped completely when bypassed.
 */
private class LightweightStereoReverb {
    private var bufL1 = FloatArray(1)
    private var bufL2 = FloatArray(1)
    private var bufR1 = FloatArray(1)
    private var bufR2 = FloatArray(1)
    private var iL1 = 0; private var iL2 = 0
    private var iR1 = 0; private var iR2 = 0
    private var fL1 = 0f; private var fL2 = 0f
    private var fR1 = 0f; private var fR2 = 0f
    private var lastSampleRate = 0

    fun ensureSampleRate(sampleRate: Int) {
        if (sampleRate == lastSampleRate && bufL1.size > 1) return
        lastSampleRate = sampleRate
        val scale = sampleRate.toFloat() / 44100f
        bufL1 = FloatArray((1116 * scale).toInt().coerceAtLeast(16))
        bufL2 = FloatArray((1422 * scale).toInt().coerceAtLeast(16))
        bufR1 = FloatArray((1139 * scale).toInt().coerceAtLeast(16))
        bufR2 = FloatArray((1445 * scale).toInt().coerceAtLeast(16))
        clear()
    }

    fun clear() {
        bufL1.fill(0f); bufL2.fill(0f)
        bufR1.fill(0f); bufR2.fill(0f)
        iL1 = 0; iL2 = 0; iR1 = 0; iR2 = 0
        fL1 = 0f; fL2 = 0f; fR1 = 0f; fR2 = 0f
    }

    fun processFrame(inL: Float, inR: Float, feedback: Float, damp: Float, wet: Float, dry: Float, out: FloatArray) {
        val invDamp = 1f - damp

        val dL1 = bufL1[iL1]
        fL1 = dL1 * invDamp + fL1 * damp
        bufL1[iL1] = inL + fL1 * feedback
        iL1++; if (iL1 >= bufL1.size) iL1 = 0

        val dL2 = bufL2[iL2]
        fL2 = dL2 * invDamp + fL2 * damp
        bufL2[iL2] = inL + fL2 * feedback
        iL2++; if (iL2 >= bufL2.size) iL2 = 0

        val dR1 = bufR1[iR1]
        fR1 = dR1 * invDamp + fR1 * damp
        bufR1[iR1] = inR + fR1 * feedback
        iR1++; if (iR1 >= bufR1.size) iR1 = 0

        val dR2 = bufR2[iR2]
        fR2 = dR2 * invDamp + fR2 * damp
        bufR2[iR2] = inR + fR2 * feedback
        iR2++; if (iR2 >= bufR2.size) iR2 = 0

        val wetL = 0.5f * (dL1 + dL2)
        val wetR = 0.5f * (dR1 + dR2)
        out[0] = inL * dry + wetL * wet
        out[1] = inR * dry + wetR * wet
    }
}

@OptIn(UnstableApi::class)
class SonoraEqualizerAudioProcessor : BaseAudioProcessor() {

    private var lastVersion = -1
    private var shouldProcess = false
    private var preampLinear = 1f
    private var virtualizerMix = 0f
    private var balanceGainL = 1f
    private var balanceGainR = 1f
    private var monoEnabled = false
    private var limiterEnabled = true
    private var limiterGain = 1f
    private var limiterAttack = 0.02f
    private var limiterRelease = 0.00028f
    private var reverbActive = false
    private var reverbFeedback = 0.5f
    private var reverbDamp = 0.5f
    private var reverbWet = 0f
    private var reverbDry = 1f

    // 10 EQ bands (0..9) + Bass shelf (10) + Treble shelf (11)
    private val bank = FlatBiquadBank(FILTER_COUNT)
    private val reverb = LightweightStereoReverb()
    private val reverbFrameOut = FloatArray(2)
    private var analyzeScratch = ShortArray(2048)

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat,
    ): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        bank.ensureChannels(inputAudioFormat.channelCount)
        reverb.ensureSampleRate(inputAudioFormat.sampleRate.coerceAtLeast(8000))
        lastVersion = -1
        return inputAudioFormat
    }

    override fun onFlush() {
        bank.clearState()
        reverb.clear()
        limiterGain = 1f
        AudioReactiveEngine.reset()
    }

    override fun onReset() {
        bank.clearState()
        reverb.clear()
        limiterGain = 1f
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
        val safePreampDb = cfg.preampDb.coerceIn(SonoraEqEngine.MIN_PREAMP_DB, SonoraEqEngine.MAX_PREAMP_DB)
        preampLinear = 10.0.pow(safePreampDb.toDouble() / 20.0).toFloat()
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(8000).toFloat()
        // ~1.5 ms fast attack, ~90 ms smooth release for transparent, pump-free limiting
        limiterAttack = (1f / (0.0015f * sr)).coerceIn(0.005f, 0.2f)
        limiterRelease = (1f / (0.090f * sr)).coerceIn(0.00005f, 0.01f)
        virtualizerMix = (cfg.virtualizer / 100f) * 0.55f
        monoEnabled = cfg.monoEnabled
        limiterEnabled = cfg.limiterEnabled

        val bal = cfg.balance.coerceIn(-1f, 1f)
        balanceGainL = if (bal > 0f) (1f - bal) else 1f
        balanceGainR = if (bal < 0f) (1f + bal) else 1f

        val freqs = SonoraEqEngine.centerFrequenciesHz
        val bands = cfg.bandsMb
        if (cfg.enabled) {
            bank.setLowShelf(0, sampleRate, freqs[0].toDouble(), bands.getOrElse(0) { 0 } / 100.0)
            for (i in 1..8) {
                bank.setPeaking(i, sampleRate, freqs[i].toDouble(), bands.getOrElse(i) { 0 } / 100.0, q = 1.41)
            }
            bank.setHighShelf(9, sampleRate, freqs[9].toDouble(), bands.getOrElse(9) { 0 } / 100.0)
        } else {
            for (i in 0..9) {
                bank.setPeaking(i, sampleRate, freqs[i].toDouble(), 0.0)
            }
        }

        if (cfg.toneEnabled) {
            val bassDb = (cfg.bassBoost / 100.0) * 11.0
            val trebleDb = (cfg.trebleBoost / 100.0) * 10.0
            bank.setLowShelf(10, sampleRate, 95.0, bassDb)
            bank.setHighShelf(11, sampleRate, 6500.0, trebleDb)
        } else {
            bank.setLowShelf(10, sampleRate, 95.0, 0.0)
            bank.setHighShelf(11, sampleRate, 6500.0, 0.0)
        }
        bank.recomputeActiveCount()

        val preset = cfg.reverbPreset
        reverbActive = cfg.reverbEnabled && preset != ReverbPreset.OFF && cfg.reverbMix > 0
        if (reverbActive) {
            reverbFeedback = 0.25f + preset.roomSize * 0.58f
            reverbDamp = preset.damping.coerceIn(0.15f, 0.85f)
            val m = (cfg.reverbMix / 100f).coerceIn(0f, 1f)
            reverbWet = m * 0.55f
            reverbDry = 1f - m * 0.30f
        } else {
            reverbWet = 0f
            reverbDry = 1f
        }

        val hasGainChange = abs(preampLinear - 1f) > 0.005f
        val hasBalance = abs(bal) > 0.01f
        val hasVirt = virtualizerMix > 0.001f
        shouldProcess = bank.activeCount > 0 || hasGainChange || hasVirt || hasBalance || monoEnabled || reverbActive
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val sampleRateInt = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val sampleRate = sampleRateInt.toDouble()
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        refreshCoeffsIfNeeded(sampleRate)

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
        val gL = balanceGainL
        val gR = balanceGainR
        val mono = monoEnabled
        val limit = limiterEnabled
        val doReverb = reverbActive
        val fb = reverbFeedback
        val damp = reverbDamp
        val wet = reverbWet
        val dry = reverbDry

        if (channels == 2) {
            for (f in 0 until frameCount) {
                var l = inputBuffer.short * preampScale
                var r = inputBuffer.short * preampScale

                if (bank.activeCount > 0) {
                    for (i in 0 until FILTER_COUNT) {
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
                }

                if (doReverb) {
                    reverb.processFrame(l, r, fb, damp, wet, dry, reverbFrameOut)
                    l = reverbFrameOut[0]
                    r = reverbFrameOut[1]
                }

                if (mono) {
                    val m = 0.5f * (l + r)
                    l = m
                    r = m
                } else if (virt > 0.001f) {
                    val mid = 0.5f * (l + r)
                    val side = 0.5f * (l - r) * (1f + virt)
                    l = mid + side
                    r = mid - side
                }

                l *= gL
                r *= gR

                if (limit) {
                    val peak = maxOf(abs(l), abs(r))
                    val targetGain = if (peak > 0.86f) (0.86f / peak) else 1f
                    limiterGain = if (targetGain < limiterGain) {
                        limiterGain + (targetGain - limiterGain) * limiterAttack
                    } else {
                        limiterGain + (targetGain - limiterGain) * limiterRelease
                    }
                    l *= limiterGain
                    r *= limiterGain
                }

                outputBuffer.putShort(sampleToShort(l, limit))
                outputBuffer.putShort(sampleToShort(r, limit))
            }
        } else {
            for (f in 0 until frameCount) {
                for (ch in 0 until channels) {
                    var x = inputBuffer.short * preampScale
                    if (bank.activeCount > 0) {
                        for (i in 0 until FILTER_COUNT) {
                            if (!active[i]) continue
                            val co = i * 5
                            val si = i * channels + ch
                            val out = coeffs[co] * x + z1[si]
                            z1[si] = coeffs[co + 1] * x - coeffs[co + 3] * out + z2[si]
                            z2[si] = coeffs[co + 2] * x - coeffs[co + 4] * out
                            x = out
                        }
                    }
                    outputBuffer.putShort(sampleToShort(x, limit))
                }
            }
        }

        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
        outputBuffer.flip()
    }

    private fun sampleToShort(sample: Float, softLimit: Boolean): Short {
        val out = if (softLimit) {
            when {
                sample > 0.94f -> {
                    val d = sample - 0.94f
                    0.94f + 0.055f * (d / (0.08f + d))
                }
                sample < -0.94f -> {
                    val d = -sample - 0.94f
                    -0.94f - 0.055f * (d / (0.08f + d))
                }
                else -> sample
            }
        } else {
            sample.coerceIn(-1f, 1f)
        }
        return (out * 32767f).toInt().coerceIn(-32768, 32767).toShort()
    }

    companion object {
        private const val FILTER_COUNT = 12
        private const val INV_SHORT_MAX = 1f / 32768f
    }
}
