package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AnimatedThemeStyle
import com.example.playback.AudioReactiveEngine
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tracks whether any scrollable list in the current composition tree is actively scrolling.
 * Uses a counter so nested/sibling lists never prematurely unpause background animations.
 */
class ScrollActivityTracker {
    private var activeScrollCount by mutableIntStateOf(0)
    val isScrolling: Boolean
        get() = activeScrollCount > 0

    fun onScrollChanged(active: Boolean) {
        activeScrollCount = if (active) {
            activeScrollCount + 1
        } else {
            (activeScrollCount - 1).coerceAtLeast(0)
        }
    }
}

val LocalScrollActivityTracker = compositionLocalOf<ScrollActivityTracker?> { null }

/**
 * Observes a [LazyListState] and notifies [LocalScrollActivityTracker] whenever scrolling starts
 * or stops so atmospheric background animations pause automatically during scroll gestures.
 */
@Composable
fun TrackScrollObserver(listState: LazyListState) {
    val tracker = LocalScrollActivityTracker.current ?: return
    LaunchedEffect(listState, tracker) {
        var currentlyScrolling = false
        try {
            snapshotFlow { listState.isScrollInProgress }
                .distinctUntilChanged()
                .collect { scrolling ->
                    if (scrolling != currentlyScrolling) {
                        currentlyScrolling = scrolling
                        tracker.onScrollChanged(scrolling)
                    }
                }
        } finally {
            if (currentlyScrolling) {
                tracker.onScrollChanged(false)
            }
        }
    }
}

@Immutable
data class AudioReactiveSnapshot(
    val subBass: Float = 0f,
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val volume: Float = 0f,
    val beat: Float = 0f,
    val isSilent: Boolean = true,
    val phase: Float = 0f,
    val hueDeg: Float = 150f,
)

@Immutable
data class RgbMenuPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val glowAlpha: Float,
    val isActive: Boolean,
)

fun hsvToColor(hue: Float, saturation: Float, value: Float, alpha: Float = 1f): Color {
    val h = ((hue % 360f) + 360f) % 360f
    return Color.hsv(
        hue = h,
        saturation = saturation.coerceIn(0f, 1f),
        value = value.coerceIn(0f, 1f),
        alpha = alpha.coerceIn(0f, 1f),
    )
}

fun buildRgbMenuPalette(
    style: AnimatedThemeStyle,
    snapshot: AudioReactiveSnapshot,
): RgbMenuPalette {
    if (style != AnimatedThemeStyle.RGB_FULL) {
        return RgbMenuPalette(
            primary = SonoraMintAccent,
            secondary = SonoraIndigoBadge,
            tertiary = SonoraMintAccent,
            glowAlpha = 0f,
            isActive = false,
        )
    }
    val energy = (snapshot.volume * 0.65f + snapshot.bass * 0.35f + snapshot.beat * 0.25f)
        .coerceIn(0f, 1f)
    val sat = if (snapshot.isSilent) 0.58f else (0.78f + energy * 0.20f).coerceIn(0f, 1f)
    val valBright = if (snapshot.isSilent) 0.68f else (0.86f + energy * 0.14f).coerceIn(0f, 1f)
    val h = snapshot.hueDeg
    return RgbMenuPalette(
        primary = hsvToColor(h, sat, valBright),
        secondary = hsvToColor(h + 110f, sat, valBright),
        tertiary = hsvToColor(h + 230f, sat, valBright),
        glowAlpha = if (snapshot.isSilent) 0.28f else (0.48f + energy * 0.45f).coerceIn(0f, 0.95f),
        isActive = true,
    )
}

/**
 * Smooth audio-reactive state reader fed from AudioReactiveEngine.
 * Runs via [withFrameNanos], automatically suspends while any tracked list is scrolling,
 * and stops completely when disabled, paused, or settled while music is paused.
 */
@Composable
fun rememberAudioReactiveSnapshot(
    style: AnimatedThemeStyle,
    isPlaying: Boolean,
    lowPowerMode: Boolean = false,
    paused: Boolean = false,
): State<AudioReactiveSnapshot> {
    val active = style != AnimatedThemeStyle.NONE && !paused
    val state = remember { mutableStateOf(AudioReactiveSnapshot()) }
    val scrollTracker = LocalScrollActivityTracker.current

    DisposableEffect(active) {
        AudioReactiveEngine.isAnalyzerActive = true
        onDispose {
            // Keep analyzer active lightly so live waveform fallback stays ready
        }
    }

    LaunchedEffect(active, isPlaying, lowPowerMode, style, scrollTracker) {
        if (!active) {
            if (!state.value.isSilent || state.value.volume != 0f || state.value.bass != 0f) {
                state.value = AudioReactiveSnapshot()
            }
            return@LaunchedEffect
        }
        // Full 60-120Hz when playing normally; ~26fps in Game Mode; ~12fps gentle breathing when paused in RGB mode
        val minStepNanos = when {
            !isPlaying && style == AnimatedThemeStyle.RGB_FULL -> 80_000_000L
            lowPowerMode -> 38_000_000L
            else -> 0L
        }
        var lastFrameNanos = 0L
        var lastEmitNanos = 0L
        var phase = state.value.phase
        var hue = state.value.hueDeg
        var sSub = state.value.subBass
        var sBass = state.value.bass
        var sMid = state.value.mid
        var sTreble = state.value.treble
        var sVol = state.value.volume
        var sBeat = state.value.beat

        while (true) {
            // Pause frame ticks completely while scrolling so Compose lists get 100% of frame budget
            if (scrollTracker != null && scrollTracker.isScrolling) {
                snapshotFlow { scrollTracker.isScrolling }.first { !it }
                lastFrameNanos = 0L
                lastEmitNanos = 0L
                continue
            }

            var shouldStop = false
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                    lastEmitNanos = frameNanos
                    return@withFrameNanos
                }
                if (minStepNanos > 0L && frameNanos - lastEmitNanos < minStepNanos) {
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.08f)
                lastFrameNanos = frameNanos
                lastEmitNanos = frameNanos

                val stale = (System.nanoTime() - AudioReactiveEngine.lastUpdateNanos) > 350_000_000L
                val targetSub = if (isPlaying && !stale) AudioReactiveEngine.subBassLevel else 0f
                val targetBass = if (isPlaying && !stale) AudioReactiveEngine.bassLevel else 0f
                val targetMid = if (isPlaying && !stale) AudioReactiveEngine.midLevel else 0f
                val targetTreble = if (isPlaying && !stale) AudioReactiveEngine.trebleLevel else 0f
                val targetVol = if (isPlaying && !stale) AudioReactiveEngine.volumeLevel else 0f
                val targetBeat = if (isPlaying && !stale) AudioReactiveEngine.beatPulse else 0f
                val silent = !isPlaying || stale || AudioReactiveEngine.isSilent

                // Crisp response on kicks & rises, smooth silky fade on drops & silence
                sSub += (targetSub - sSub) * if (targetSub > sSub) 0.62f else 0.18f
                sBass += (targetBass - sBass) * if (targetBass > sBass) 0.56f else 0.17f
                sMid += (targetMid - sMid) * if (targetMid > sMid) 0.46f else 0.17f
                sTreble += (targetTreble - sTreble) * if (targetTreble > sTreble) 0.48f else 0.18f
                sVol += (targetVol - sVol) * if (targetVol > sVol) 0.48f else 0.15f
                sBeat += (targetBeat - sBeat) * if (targetBeat > sBeat) 0.68f else 0.19f

                val energy = (sVol * 0.45f + sBass * 0.30f + sSub * 0.25f).coerceIn(0f, 1f)
                val phaseSpeed = if (silent) 0.5f else (1.30f + energy * 4.6f + sBeat * 1.6f)
                phase = (phase + dt * phaseSpeed) % (2f * PI.toFloat() * 10f)

                val hueSpeed = if (style == AnimatedThemeStyle.RGB_FULL) {
                    if (isPlaying) (26f + energy * 76f + sBeat * 40f) else 10f
                } else {
                    if (isPlaying) 8f else 0f
                }
                hue = (hue + dt * hueSpeed) % 360f

                state.value = AudioReactiveSnapshot(
                    subBass = sSub.coerceIn(0f, 1f),
                    bass = sBass.coerceIn(0f, 1f),
                    mid = sMid.coerceIn(0f, 1f),
                    treble = sTreble.coerceIn(0f, 1f),
                    volume = sVol.coerceIn(0f, 1f),
                    beat = sBeat.coerceIn(0f, 1f),
                    isSilent = silent,
                    phase = phase,
                    hueDeg = hue,
                )

                // Stop loop cleanly when paused and RGB isn't gently breathing
                if (!isPlaying && style != AnimatedThemeStyle.RGB_FULL && sVol < 0.004f && sBass < 0.004f) {
                    state.value = AudioReactiveSnapshot(isSilent = true, phase = phase, hueDeg = hue)
                    shouldStop = true
                }
            }
            if (shouldStop) break
        }
    }

    return state
}

/**
 * Throttles reactive snapshot updates for Compose UI chrome (RGB borders, pills, buttons)
 * so parent screens only recompose ~18fps (or when RGB hue/beat visibly shifts) while
 * Canvas layers keep reading the full 60-120Hz source state inside onDraw with zero jank.
 */
@Composable
fun rememberThrottledReactiveSnapshot(
    source: State<AudioReactiveSnapshot>,
    style: AnimatedThemeStyle,
    isPlaying: Boolean = true,
    minIntervalMs: Long = 55L,
): State<AudioReactiveSnapshot> {
    val throttled = remember { mutableStateOf(source.value) }
    val scrollTracker = LocalScrollActivityTracker.current
    val effectiveIntervalMs = if (isPlaying) minIntervalMs else maxOf(minIntervalMs, 140L)
    LaunchedEffect(source, style, effectiveIntervalMs, scrollTracker) {
        if (style != AnimatedThemeStyle.RGB_FULL) {
            throttled.value = AudioReactiveSnapshot()
            return@LaunchedEffect
        }
        var lastEmitMs = 0L
        while (true) {
            if (scrollTracker != null && scrollTracker.isScrolling) {
                snapshotFlow { scrollTracker.isScrolling }.first { !it }
                continue
            }
            val now = android.os.SystemClock.elapsedRealtime()
            val cur = source.value
            val prev = throttled.value
            val hueDelta = abs(cur.hueDeg - prev.hueDeg)
            val beatDelta = abs(cur.beat - prev.beat)
            if (now - lastEmitMs >= effectiveIntervalMs && (hueDelta >= 2.2f || beatDelta >= 0.08f || cur.isSilent != prev.isSilent)) {
                throttled.value = cur
                lastEmitMs = now
            }
            kotlinx.coroutines.delay(effectiveIntervalMs)
        }
    }
    return throttled
}

/**
 * Pre-allocated Paint / Shader / Matrix bundle reused across every Canvas frame so
 * [ReactiveThemeBackground] creates ZERO Brush, List, Array, or Color allocations during playback.
 */
private class ReactiveDrawCache(mintArgb: Int, indigoArgb: Int) {
    val matrix = Matrix()
    val rectF = RectF()
    val wavePath = Path()

    val mintR = AndroidColor.red(mintArgb)
    val mintG = AndroidColor.green(mintArgb)
    val mintB = AndroidColor.blue(mintArgb)

    val indigoR = AndroidColor.red(indigoArgb)
    val indigoG = AndroidColor.green(indigoArgb)
    val indigoB = AndroidColor.blue(indigoArgb)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val additiveShaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }
    val sweepBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    // Unit RadialGradients centered at (0, 0) with radius 1f; scaled/positioned via reusable Matrix
    val bassPulseRadial = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(
            AndroidColor.argb(180, mintR, mintG, mintB),
            AndroidColor.argb(98, indigoR, indigoG, indigoB),
            AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
    )
    val mintRadial = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(
            AndroidColor.argb(255, mintR, mintG, mintB),
            AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )
    val indigoRadial = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(
            AndroidColor.argb(255, indigoR, indigoG, indigoB),
            AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )

    // Pre-allocated RGB primary unit radials for continuous allocation-free additive color mixing
    val redRadial = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(AndroidColor.rgb(255, 0, 0), AndroidColor.TRANSPARENT),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )
    val greenRadial = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(AndroidColor.rgb(0, 255, 0), AndroidColor.TRANSPARENT),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )
    val blueRadial = RadialGradient(
        0f, 0f, 1f,
        intArrayOf(AndroidColor.rgb(0, 0, 255), AndroidColor.TRANSPARENT),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )

    // Unit vertical LinearGradients (0,0 -> 0,1) transformed via reusable Matrix
    val bottomMintLinear = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.argb(255, mintR, mintG, mintB)),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )
    val auroraWaveLinear = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            AndroidColor.argb(140, mintR, mintG, mintB),
            AndroidColor.argb(72, indigoR, indigoG, indigoB),
            AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
    )
    val horizonMintLinear = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(
            AndroidColor.TRANSPARENT,
            AndroidColor.argb(255, mintR, mintG, mintB),
            AndroidColor.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.70f, 1f),
        Shader.TileMode.CLAMP,
    )
    val bottomRgbLinear = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.WHITE),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )
    val redBottomLinear = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.rgb(255, 0, 0)),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )
    val greenBottomLinear = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.rgb(0, 255, 0)),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )
    val blueBottomLinear = LinearGradient(
        0f, 0f, 0f, 1f,
        intArrayOf(AndroidColor.TRANSPARENT, AndroidColor.rgb(0, 0, 255)),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP,
    )

    // Continuous rainbow SweepGradient rotated smoothly with Matrix (zero per-frame allocations)
    val rgbSweep = SweepGradient(
        0f, 0f,
        intArrayOf(
            AndroidColor.rgb(255, 50, 90),
            AndroidColor.rgb(255, 200, 40),
            AndroidColor.rgb(40, 240, 140),
            AndroidColor.rgb(40, 200, 255),
            AndroidColor.rgb(120, 80, 255),
            AndroidColor.rgb(255, 50, 200),
            AndroidColor.rgb(255, 50, 90),
        ),
        null,
    )

    // Reusable HSV scratch array for allocation-free hue -> RGB channel extraction
    val hsvScratch = FloatArray(3)

    fun drawTintedRadial(
        canvas: android.graphics.Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        hueDeg: Float,
        sat: Float,
        value: Float,
        alpha01: Float,
    ) {
        if (alpha01 <= 0.004f || radius <= 1f) return
        hsvScratch[0] = ((hueDeg % 360f) + 360f) % 360f
        hsvScratch[1] = sat.coerceIn(0f, 1f)
        hsvScratch[2] = value.coerceIn(0f, 1f)
        val argb = AndroidColor.HSVToColor(hsvScratch)
        val baseAlpha = (alpha01.coerceIn(0f, 1f) * 255f)
        matrix.setScale(radius, radius)
        matrix.postTranslate(cx, cy)

        val rAlpha = (baseAlpha * (AndroidColor.red(argb) / 255f)).toInt().coerceIn(0, 255)
        if (rAlpha > 1) {
            redRadial.setLocalMatrix(matrix)
            additiveShaderPaint.shader = redRadial
            additiveShaderPaint.alpha = rAlpha
            canvas.drawCircle(cx, cy, radius, additiveShaderPaint)
        }
        val gAlpha = (baseAlpha * (AndroidColor.green(argb) / 255f)).toInt().coerceIn(0, 255)
        if (gAlpha > 1) {
            greenRadial.setLocalMatrix(matrix)
            additiveShaderPaint.shader = greenRadial
            additiveShaderPaint.alpha = gAlpha
            canvas.drawCircle(cx, cy, radius, additiveShaderPaint)
        }
        val bAlpha = (baseAlpha * (AndroidColor.blue(argb) / 255f)).toInt().coerceIn(0, 255)
        if (bAlpha > 1) {
            blueRadial.setLocalMatrix(matrix)
            additiveShaderPaint.shader = blueRadial
            additiveShaderPaint.alpha = bAlpha
            canvas.drawCircle(cx, cy, radius, additiveShaderPaint)
        }
    }

    fun drawTintedBottomGlow(
        canvas: android.graphics.Canvas,
        width: Float,
        topY: Float,
        bottomY: Float,
        hueDeg: Float,
        sat: Float,
        value: Float,
        alpha01: Float,
    ) {
        if (alpha01 <= 0.004f || bottomY <= topY) return
        hsvScratch[0] = ((hueDeg % 360f) + 360f) % 360f
        hsvScratch[1] = sat.coerceIn(0f, 1f)
        hsvScratch[2] = value.coerceIn(0f, 1f)
        val argb = AndroidColor.HSVToColor(hsvScratch)
        val baseAlpha = (alpha01.coerceIn(0f, 1f) * 255f)
        matrix.setScale(1f, bottomY - topY)
        matrix.postTranslate(0f, topY)

        val rAlpha = (baseAlpha * (AndroidColor.red(argb) / 255f)).toInt().coerceIn(0, 255)
        if (rAlpha > 1) {
            redBottomLinear.setLocalMatrix(matrix)
            additiveShaderPaint.shader = redBottomLinear
            additiveShaderPaint.alpha = rAlpha
            canvas.drawRect(0f, topY, width, bottomY, additiveShaderPaint)
        }
        val gAlpha = (baseAlpha * (AndroidColor.green(argb) / 255f)).toInt().coerceIn(0, 255)
        if (gAlpha > 1) {
            greenBottomLinear.setLocalMatrix(matrix)
            additiveShaderPaint.shader = greenBottomLinear
            additiveShaderPaint.alpha = gAlpha
            canvas.drawRect(0f, topY, width, bottomY, additiveShaderPaint)
        }
        val bAlpha = (baseAlpha * (AndroidColor.blue(argb) / 255f)).toInt().coerceIn(0, 255)
        if (bAlpha > 1) {
            blueBottomLinear.setLocalMatrix(matrix)
            additiveShaderPaint.shader = blueBottomLinear
            additiveShaderPaint.alpha = bAlpha
            canvas.drawRect(0f, topY, width, bottomY, additiveShaderPaint)
        }
    }
}

/**
 * Full-screen atmospheric animated layer driven in real time by song bass, silence,
 * volume surges, and beat kicks. State is read strictly inside the Canvas draw phase
 * using pre-allocated Paint/Shader/Matrix objects for zero GC pressure during scrolling.
 */
@Composable
fun ReactiveThemeBackground(
    style: AnimatedThemeStyle,
    snapshotProvider: () -> AudioReactiveSnapshot,
    modifier: Modifier = Modifier,
    screenEdgeCornerRadius: Dp = 28.dp,
) {
    if (style == AnimatedThemeStyle.NONE) return

    val mintArgb = SonoraMintAccent.toArgb()
    val indigoArgb = SonoraIndigoBadge.toArgb()
    val cache = remember(mintArgb, indigoArgb) { ReactiveDrawCache(mintArgb, indigoArgb) }

    Canvas(modifier = modifier.fillMaxSize()) {
        // State is read ONLY here inside the draw phase — never during composition!
        val snap = snapshotProvider()
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val energy = (snap.volume * 0.6f + snap.bass * 0.4f).coerceIn(0f, 1f)
        val matrix = cache.matrix
        val shaderPaint = cache.shaderPaint
        val fillPaint = cache.fillPaint
        val strokePaint = cache.strokePaint

        drawIntoCanvas { composeCanvas ->
            val nc = composeCanvas.nativeCanvas
            when (style) {
                AnimatedThemeStyle.BASS_PULSE -> {
                    val centerY = h * 0.34f
                    val baseRadius = minOf(w, h) * 0.24f
                    val glowRadius = baseRadius * (1.8f + snap.bass * 1.15f + snap.beat * 0.35f)
                    val maxGlow = if (snap.isSilent) {
                        0.06f
                    } else {
                        (0.16f + snap.bass * 0.42f + snap.beat * 0.22f).coerceAtMost(0.72f)
                    }

                    matrix.setScale(glowRadius, glowRadius)
                    matrix.postTranslate(cx, centerY)
                    cache.bassPulseRadial.setLocalMatrix(matrix)
                    shaderPaint.shader = cache.bassPulseRadial
                    shaderPaint.alpha = (maxGlow * 255f).toInt().coerceIn(0, 255)
                    nc.drawCircle(cx, centerY, glowRadius, shaderPaint)

                    // Concentric subwoofer ripple rings expanding sharply on bass kicks
                    strokePaint.strokeWidth = 2.dp.toPx() + snap.beat * 3.dp.toPx()
                    for (i in 0..2) {
                        val rippleOffset = (snap.phase * 0.35f + i * 0.33f) % 1f
                        val radius = baseRadius * (0.9f + rippleOffset * (1.4f + snap.bass * 0.8f))
                        val alpha = (1f - rippleOffset) * if (snap.isSilent) {
                            0.05f
                        } else {
                            0.10f + snap.bass * 0.28f + snap.beat * 0.14f
                        }
                        val aInt = (alpha.coerceIn(0f, 1f) * 255f).toInt()
                        strokePaint.color = if (i % 2 == 0) {
                            AndroidColor.argb(aInt, cache.mintR, cache.mintG, cache.mintB)
                        } else {
                            AndroidColor.argb(aInt, cache.indigoR, cache.indigoG, cache.indigoB)
                        }
                        nc.drawCircle(cx, centerY, radius, strokePaint)
                    }

                    // Bottom subwoofer glow reacting to loudness
                    val bottomTop = h * 0.55f
                    matrix.setScale(1f, h - bottomTop)
                    matrix.postTranslate(0f, bottomTop)
                    cache.bottomMintLinear.setLocalMatrix(matrix)
                    shaderPaint.shader = cache.bottomMintLinear
                    val bottomAlpha = if (snap.isSilent) 0.03f else (0.06f + energy * 0.24f)
                    shaderPaint.alpha = (bottomAlpha.coerceIn(0f, 1f) * 255f).toInt()
                    nc.drawRect(0f, bottomTop, w, h, shaderPaint)
                }

                AnimatedThemeStyle.SONIC_AURORA -> {
                    val lift = h * (0.18f + energy * 0.26f)
                    val alphaBoost = if (snap.isSilent) {
                        0.08f
                    } else {
                        (0.20f + energy * 0.38f + snap.beat * 0.16f).coerceAtMost(0.72f)
                    }
                    val p = snap.phase

                    val topX = w * (0.5f + sin(p * 0.6f) * 0.32f)
                    val topY = h * (0.16f + cos(p * 0.45f) * 0.08f)
                    val topR = w * (0.72f + snap.bass * 0.35f)
                    matrix.setScale(topR, topR)
                    matrix.postTranslate(topX, topY)
                    cache.mintRadial.setLocalMatrix(matrix)
                    shaderPaint.shader = cache.mintRadial
                    shaderPaint.alpha = (alphaBoost * 0.85f * 255f).toInt().coerceIn(0, 255)
                    nc.drawCircle(topX, topY, topR, shaderPaint)

                    val secX = w * (0.5f + cos(p * 0.5f) * 0.36f)
                    val secY = h * (0.58f - energy * 0.12f)
                    val secR = w * (0.78f + snap.mid * 0.30f)
                    matrix.setScale(secR, secR)
                    matrix.postTranslate(secX, secY)
                    cache.indigoRadial.setLocalMatrix(matrix)
                    shaderPaint.shader = cache.indigoRadial
                    shaderPaint.alpha = (alphaBoost * 0.78f * 255f).toInt().coerceIn(0, 255)
                    nc.drawCircle(secX, secY, secR, shaderPaint)

                    // Soft liquid ribbon wave at bottom that climbs on volume rises (reuses Path & shader)
                    val wavePath = cache.wavePath
                    wavePath.reset()
                    val baseY = h - lift * 0.65f
                    wavePath.moveTo(0f, h)
                    val steps = 20
                    val amp = 12.dp.toPx() + energy * 38.dp.toPx()
                    for (i in 0..steps) {
                        val fx = i.toFloat() / steps
                        val x = fx * w
                        val y = baseY + sin(fx * PI * 2.5 + p * 1.4).toFloat() * amp
                        wavePath.lineTo(x, y)
                    }
                    wavePath.lineTo(w, h)
                    wavePath.close()

                    val gradTop = baseY - 40.dp.toPx()
                    matrix.setScale(1f, (h - gradTop).coerceAtLeast(1f))
                    matrix.postTranslate(0f, gradTop)
                    cache.auroraWaveLinear.setLocalMatrix(matrix)
                    shaderPaint.shader = cache.auroraWaveLinear
                    shaderPaint.alpha = (alphaBoost.coerceIn(0f, 1f) * 255f).toInt()
                    nc.drawPath(wavePath.asAndroidPath(), shaderPaint)
                }

                AnimatedThemeStyle.NEON_SPECTRUM -> {
                    val barCount = 28
                    val slotW = w / barCount
                    val barW = slotW * 0.60f
                    val halfBar = barW * 0.5f
                    val maxBarH = h * (0.28f + energy * 0.26f)
                    val bottomY = h * 0.88f
                    val minBarH = 4.dp.toPx()

                    for (i in 0 until barCount) {
                        val normDist = abs((i - (barCount - 1) / 2f) / (barCount / 2f))
                        val frac = neonSpectrumBarLevel(i, normDist, snap)
                        val bh = (maxBarH * frac).coerceAtLeast(minBarH)
                        val left = i * slotW + (slotW - barW) * 0.5f
                        val alpha = if (snap.isSilent) 0.10f else (0.18f + frac * 0.32f)
                        val aInt = (alpha.coerceIn(0f, 1f) * 255f).toInt()
                        fillPaint.color = if (i % 2 == 0) {
                            AndroidColor.argb(aInt, cache.mintR, cache.mintG, cache.mintB)
                        } else {
                            AndroidColor.argb(aInt, cache.indigoR, cache.indigoG, cache.indigoB)
                        }
                        nc.drawRoundRect(left, bottomY - bh, left + barW, bottomY, halfBar, halfBar, fillPaint)
                    }

                    // Horizon glow
                    val horizonTop = h * 0.60f
                    matrix.setScale(1f, h - horizonTop)
                    matrix.postTranslate(0f, horizonTop)
                    cache.horizonMintLinear.setLocalMatrix(matrix)
                    shaderPaint.shader = cache.horizonMintLinear
                    val hAlpha = if (snap.isSilent) 0.03f else (0.08f + snap.bass * 0.18f)
                    shaderPaint.alpha = (hAlpha.coerceIn(0f, 1f) * 255f).toInt()
                    nc.drawRect(0f, horizonTop, w, h, shaderPaint)
                }

                AnimatedThemeStyle.RGB_FULL -> {
                    val sat = if (snap.isSilent) 0.58f else (0.78f + energy * 0.20f).coerceIn(0f, 1f)
                    val valBright = if (snap.isSilent) 0.68f else (0.86f + energy * 0.14f).coerceIn(0f, 1f)
                    val pulse = if (snap.isSilent) {
                        0.14f
                    } else {
                        (0.22f + energy * 0.34f + snap.beat * 0.20f).coerceAtMost(0.72f)
                    }
                    val hDeg = snap.hueDeg

                    // Sweeping top RGB glow (zero Brush allocation via additive unit R/G/B shaders)
                    cache.drawTintedRadial(
                        canvas = nc,
                        cx = w * (0.28f + 0.44f * (0.5f + 0.5f * sin(snap.phase * 0.6f))),
                        cy = h * 0.20f,
                        radius = w * (0.85f + snap.bass * 0.35f),
                        hueDeg = hDeg,
                        sat = sat,
                        value = valBright,
                        alpha01 = pulse,
                    )

                    // Sweeping mid-right RGB secondary glow
                    cache.drawTintedRadial(
                        canvas = nc,
                        cx = w * (0.75f - 0.5f * (0.5f + 0.5f * cos(snap.phase * 0.45f))),
                        cy = h * 0.56f,
                        radius = w * (0.78f + snap.mid * 0.32f),
                        hueDeg = hDeg + 110f,
                        sat = sat,
                        value = valBright,
                        alpha01 = pulse * 0.9f,
                    )

                    // Bottom RGB underglow reacting to bass & volume
                    cache.drawTintedBottomGlow(
                        canvas = nc,
                        width = w,
                        topY = h * 0.62f,
                        bottomY = h,
                        hueDeg = hDeg + 230f,
                        sat = sat,
                        value = valBright,
                        alpha01 = pulse * 0.85f,
                    )

                    // Adaptive animated RGB frame border matching physical screen corners (rotated cached SweepGradient)
                    val strokeW = 2.8.dp.toPx() + snap.beat * 2.4.dp.toPx()
                    val halfStroke = strokeW * 0.5f
                    val cornerPx = screenEdgeCornerRadius.toPx().coerceIn(0f, minOf(w, h) * 0.18f)
                    val borderAlpha = if (snap.isSilent) 0.24f else (0.44f + energy * 0.52f).coerceAtMost(0.96f)

                    matrix.setRotate(hDeg, 0f, 0f)
                    matrix.postTranslate(cx, h * 0.5f)
                    cache.rgbSweep.setLocalMatrix(matrix)
                    val sweepPaint = cache.sweepBorderPaint
                    sweepPaint.shader = cache.rgbSweep
                    sweepPaint.strokeWidth = strokeW
                    sweepPaint.alpha = (borderAlpha.coerceIn(0f, 1f) * 255f).toInt()
                    val rf = cache.rectF
                    rf.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke)
                    nc.drawRoundRect(rf, cornerPx, cornerPx, sweepPaint)
                }

                AnimatedThemeStyle.NONE -> Unit
            }
        }
    }
}

/**
 * Shared Neon Spectrum bar height calculation so background bars, the scrolling
 * waveform seekbar, and the classic wave strip stay locked to the exact same rhythm
 * and band energy without silent gaps.
 */
fun neonSpectrumBarLevel(
    index: Int,
    normDistFromCenter: Float,
    snap: AudioReactiveSnapshot,
    minFloor: Float = 0.08f,
): Float {
    if (snap.isSilent) return minFloor
    val dist = normDistFromCenter.coerceIn(0f, 1f)
    val bandEnergy = when {
        dist < 0.35f -> snap.subBass * 0.30f + snap.bass * 0.65f + snap.beat * 0.32f
        dist < 0.70f -> snap.mid * 0.85f + snap.volume * 0.28f
        else -> snap.treble * 0.90f + snap.volume * 0.24f
    }
    val shimmer = 0.78f + 0.22f * sin(snap.phase * 2.4f + index * 0.85f)
    return (bandEnergy * shimmer * (1f - dist * 0.20f)).coerceIn(minFloor, 1f)
}


