package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.AnimatedThemeStyle
import com.example.playback.AudioReactiveEngine
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

import androidx.compose.ui.unit.Dp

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
 * Runs at native 60fps normally or ~26fps in Game Mode, and stops the frame loop
 * completely when disabled or settled while paused (0% idle CPU/GPU!).
 */
@Composable
fun rememberAudioReactiveSnapshot(
    style: AnimatedThemeStyle,
    isPlaying: Boolean,
    lowPowerMode: Boolean = false,
): State<AudioReactiveSnapshot> {
    val active = style != AnimatedThemeStyle.NONE
    val state = remember { mutableStateOf(AudioReactiveSnapshot()) }

    DisposableEffect(active) {
        AudioReactiveEngine.isAnalyzerActive = true
        onDispose {
            // Keep analyzer active lightly so live waveform fallback stays ready
        }
    }

    LaunchedEffect(active, isPlaying, lowPowerMode, style) {
        if (!active) {
            state.value = AudioReactiveSnapshot()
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
    val effectiveIntervalMs = if (isPlaying) minIntervalMs else maxOf(minIntervalMs, 140L)
    LaunchedEffect(source, style, effectiveIntervalMs) {
        if (style != AnimatedThemeStyle.RGB_FULL) {
            throttled.value = AudioReactiveSnapshot()
            return@LaunchedEffect
        }
        var lastEmitMs = 0L
        while (true) {
            val now = android.os.SystemClock.elapsedRealtime()
            val cur = source.value
            val prev = throttled.value
            val hueDelta = kotlin.math.abs(cur.hueDeg - prev.hueDeg)
            val beatDelta = kotlin.math.abs(cur.beat - prev.beat)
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
 * Full-screen atmospheric animated layer driven in real time by song bass, silence,
 * volume surges, and beat kicks.
 */
@Composable
fun ReactiveThemeBackground(
    style: AnimatedThemeStyle,
    snapshotProvider: () -> AudioReactiveSnapshot,
    modifier: Modifier = Modifier,
    screenEdgeCornerRadius: Dp = 28.dp,
) {
    if (style == AnimatedThemeStyle.NONE) return

    val mint = SonoraMintAccent
    val indigo = SonoraIndigoBadge
    val wavePath = remember { Path() }
    val sweepColors = remember { ArrayList<Color>(4) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val snap = snapshotProvider()
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val energy = (snap.volume * 0.6f + snap.bass * 0.4f).coerceIn(0f, 1f)

        when (style) {
            AnimatedThemeStyle.BASS_PULSE -> {
                val center = Offset(cx, h * 0.34f)
                val baseRadius = minOf(w, h) * 0.24f
                val maxGlow = if (snap.isSilent) 0.06f else (0.16f + snap.bass * 0.42f + snap.beat * 0.22f).coerceAtMost(0.72f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            mint.copy(alpha = maxGlow * 0.7f),
                            indigo.copy(alpha = maxGlow * 0.38f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = baseRadius * (1.8f + snap.bass * 1.15f + snap.beat * 0.35f),
                    ),
                    radius = baseRadius * (1.8f + snap.bass * 1.15f + snap.beat * 0.35f),
                    center = center,
                )

                // Concentric subwoofer ripple rings expanding sharply on bass kicks
                for (i in 0..2) {
                    val rippleOffset = ((snap.phase * 0.35f + i * 0.33f) % 1f)
                    val radius = baseRadius * (0.9f + rippleOffset * (1.4f + snap.bass * 0.8f))
                    val alpha = (1f - rippleOffset) * if (snap.isSilent) 0.05f else (0.10f + snap.bass * 0.28f + snap.beat * 0.14f)
                    drawCircle(
                        color = if (i % 2 == 0) mint.copy(alpha = alpha) else indigo.copy(alpha = alpha),
                        radius = radius,
                        center = center,
                        style = Stroke(width = (2.dp.toPx() + snap.beat * 3.dp.toPx())),
                    )
                }

                // Bottom subwoofer glow reacting to loudness
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.55f to Color.Transparent,
                            1.0f to mint.copy(alpha = if (snap.isSilent) 0.03f else (0.06f + energy * 0.24f)),
                        ),
                    ),
                    size = size,
                )
            }

            AnimatedThemeStyle.SONIC_AURORA -> {
                val lift = h * (0.18f + energy * 0.26f)
                val alphaBoost = if (snap.isSilent) 0.08f else (0.20f + energy * 0.38f + snap.beat * 0.16f).coerceAtMost(0.72f)
                val p = snap.phase

                val topGlowCenter = Offset(
                    x = w * (0.5f + sin(p * 0.6f) * 0.32f),
                    y = h * (0.16f + cos(p * 0.45f) * 0.08f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            mint.copy(alpha = alphaBoost * 0.85f),
                            Color.Transparent,
                        ),
                        center = topGlowCenter,
                        radius = w * (0.72f + snap.bass * 0.35f),
                    ),
                    radius = w * (0.72f + snap.bass * 0.35f),
                    center = topGlowCenter,
                )

                val secondCenter = Offset(
                    x = w * (0.5f + cos(p * 0.5f) * 0.36f),
                    y = h * (0.58f - energy * 0.12f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            indigo.copy(alpha = alphaBoost * 0.78f),
                            Color.Transparent,
                        ),
                        center = secondCenter,
                        radius = w * (0.78f + snap.mid * 0.30f),
                    ),
                    radius = w * (0.78f + snap.mid * 0.30f),
                    center = secondCenter,
                )

                // Soft liquid ribbon wave at bottom that climbs on volume rises (reuses Path to avoid GC churn)
                wavePath.reset()
                val baseY = h - lift * 0.65f
                wavePath.moveTo(0f, h)
                val steps = 20
                val amp = (12.dp.toPx() + energy * 38.dp.toPx())
                for (i in 0..steps) {
                    val fx = i.toFloat() / steps
                    val x = fx * w
                    val y = baseY + sin(fx * PI * 2.5 + p * 1.4).toFloat() * amp
                    wavePath.lineTo(x, y)
                }
                wavePath.lineTo(w, h)
                wavePath.close()
                drawPath(
                    path = wavePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            mint.copy(alpha = alphaBoost * 0.55f),
                            indigo.copy(alpha = alphaBoost * 0.28f),
                            Color.Transparent,
                        ),
                        startY = baseY - 40.dp.toPx(),
                        endY = h,
                    ),
                )
            }

            AnimatedThemeStyle.NEON_SPECTRUM -> {
                val barCount = 28
                val slotW = w / barCount
                val barW = slotW * 0.60f
                val maxBarH = h * (0.28f + energy * 0.26f)
                val bottomY = h * 0.88f

                for (i in 0 until barCount) {
                    val normDist = kotlin.math.abs((i - (barCount - 1) / 2f) / (barCount / 2f))
                    // Center = bass, mid-wing = mids, outer edges = treble
                    val bandEnergy = when {
                        normDist < 0.35f -> snap.bass * 0.85f + snap.beat * 0.30f
                        normDist < 0.70f -> snap.mid * 0.85f + snap.volume * 0.25f
                        else -> snap.treble * 0.90f + snap.volume * 0.20f
                    }
                    val shimmer = (0.78f + 0.22f * sin(snap.phase * 2.4f + i * 0.85f).toFloat())
                    val frac = if (snap.isSilent) {
                        0.03f
                    } else {
                        (bandEnergy * shimmer * (1f - normDist * 0.22f)).coerceIn(0.03f, 1f)
                    }
                    val bh = (maxBarH * frac).coerceAtLeast(4.dp.toPx())
                    val x = i * slotW + (slotW - barW) / 2f
                    val col = if (i % 2 == 0) mint else indigo
                    val alpha = if (snap.isSilent) 0.10f else (0.18f + frac * 0.32f)
                    drawRoundRect(
                        color = col.copy(alpha = alpha),
                        topLeft = Offset(x, bottomY - bh),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }

                // Horizon glow
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.60f to Color.Transparent,
                            0.88f to mint.copy(alpha = if (snap.isSilent) 0.03f else (0.08f + snap.bass * 0.18f)),
                            1.0f to Color.Transparent,
                        ),
                    ),
                    size = size,
                )
            }

            AnimatedThemeStyle.RGB_FULL -> {
                val rgb = buildRgbMenuPalette(style, snap)
                val pulse = if (snap.isSilent) 0.14f else (0.22f + energy * 0.34f + snap.beat * 0.20f).coerceAtMost(0.72f)

                // Sweeping top RGB glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(rgb.primary.copy(alpha = pulse), Color.Transparent),
                        center = Offset(w * (0.28f + 0.44f * (0.5f + 0.5f * sin(snap.phase * 0.6f))), h * 0.20f),
                        radius = w * (0.85f + snap.bass * 0.35f),
                    ),
                    radius = w * (0.85f + snap.bass * 0.35f),
                    center = Offset(w * (0.28f + 0.44f * (0.5f + 0.5f * sin(snap.phase * 0.6f))), h * 0.20f),
                )

                // Sweeping mid-right RGB secondary glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(rgb.secondary.copy(alpha = pulse * 0.9f), Color.Transparent),
                        center = Offset(w * (0.75f - 0.5f * (0.5f + 0.5f * cos(snap.phase * 0.45f))), h * 0.56f),
                        radius = w * (0.78f + snap.mid * 0.32f),
                    ),
                    radius = w * (0.78f + snap.mid * 0.32f),
                    center = Offset(w * (0.75f - 0.5f * (0.5f + 0.5f * cos(snap.phase * 0.45f))), h * 0.56f),
                )

                // Bottom RGB underglow reacting to bass & volume
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.62f to Color.Transparent,
                            1.0f to rgb.tertiary.copy(alpha = pulse * 0.85f),
                        ),
                    ),
                    size = size,
                )

                // Adaptive animated RGB frame border matching physical screen corners
                val strokeW = (2.8.dp.toPx() + snap.beat * 2.4.dp.toPx())
                val cornerPx = screenEdgeCornerRadius.toPx().coerceIn(0f, minOf(w, h) * 0.18f)
                sweepColors.clear()
                sweepColors.add(rgb.primary)
                sweepColors.add(rgb.secondary)
                sweepColors.add(rgb.tertiary)
                sweepColors.add(rgb.primary)
                drawRoundRect(
                    brush = Brush.sweepGradient(
                        colors = sweepColors,
                        center = Offset(w * 0.5f, h * 0.5f),
                    ),
                    topLeft = Offset(strokeW / 2f, strokeW / 2f),
                    size = Size(w - strokeW, h - strokeW),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    alpha = if (snap.isSilent) 0.24f else (0.44f + energy * 0.52f).coerceAtMost(0.96f),
                    style = Stroke(width = strokeW),
                )
            }

            AnimatedThemeStyle.NONE -> Unit
        }
    }
}
