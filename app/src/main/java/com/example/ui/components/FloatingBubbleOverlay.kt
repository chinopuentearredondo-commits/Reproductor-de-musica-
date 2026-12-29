package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AnimatedThemeStyle
import com.example.data.AudioTrack
import com.example.data.BubbleRingColor
import com.example.data.FloatingBubbleConfig
import kotlinx.coroutines.flow.StateFlow
import com.example.data.PlaybackUiState
import com.example.data.ThumbnailStyle
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceSheet
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Reusable pure circular spinning album-art bubble visual used for BOTH
 * the draggable in-app bubble and the live preview in the Bubble Customizer.
 */
@Composable
fun CircularSpinningBubble(
    track: AudioTrack?,
    isPlaying: Boolean,
    progress: Float,
    config: FloatingBubbleConfig,
    rhythmReactive: Boolean = true,
    disableShadows: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val activeRhythm = rhythmReactive && config.rhythmEnabled && isPlaying
    val reactiveState = rememberAudioReactiveSnapshot(
        style = if (activeRhythm) AnimatedThemeStyle.BASS_PULSE else AnimatedThemeStyle.NONE,
        isPlaying = activeRhythm,
        lowPowerMode = !activeRhythm,
    )
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying, config.spinSpeed) {
        if (!isPlaying || config.spinSpeed <= 0.01f) return@LaunchedEffect
        val anim = Animatable(angle)
        val cycleMs = (12_000f / config.spinSpeed).toInt().coerceIn(2200, 45_000)
        while (true) {
            val target = anim.value + 360f
            anim.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = cycleMs, easing = LinearEasing),
            ) {
                angle = value % 360f
            }
        }
    }

    val ringColor = if (config.ringColor == BubbleRingColor.NONE) {
        Color.Transparent
    } else {
        Color(android.graphics.Color.parseColor(config.ringColor.hex))
    }

    val outerSize = config.sizeDp.dp
    val borderW = config.borderWidthDp.dp
    val innerArtSize = (config.sizeDp - (config.borderWidthDp * 2f) - 4f).coerceAtLeast(32f).dp
    val glowColor = if (config.ringColor != BubbleRingColor.NONE) ringColor else SonoraMintAccent
    val showGlow = config.glowEnabled && !disableShadows
    val glowIntensity = config.glowIntensity.coerceIn(0.2f, 2.0f)

    Box(
        modifier = modifier
            .size(outerSize)
            .graphicsLayer {
                if (activeRhythm) {
                    val snap = reactiveState.value
                    val sens = config.bassSensitivity.coerceIn(0.5f, 2.5f)
                    val lowEnergy = ((snap.subBass * 0.65f + snap.bass * 0.35f) * sens).coerceIn(0f, 1.35f)
                    val beatScaled = (snap.beat * sens).coerceIn(0f, 1.25f)
                    val scale = if (!snap.isSilent) 1f + beatScaled * 0.085f + lowEnergy * 0.055f else 1f
                    scaleX = scale
                    scaleY = scale
                }
            }
            .alpha(config.opacity.coerceIn(0.2f, 1.0f))
            .drawWithCache {
                val maxGlowRadius = size.minDimension * 0.98f
                val centerOffset = Offset(size.width / 2f, size.height / 2f)
                val radialBrush = Brush.radialGradient(
                    0.0f to glowColor.copy(alpha = 0.72f),
                    0.46f to glowColor.copy(alpha = 0.42f),
                    0.76f to glowColor.copy(alpha = 0.14f),
                    1.0f to Color.Transparent,
                    center = centerOffset,
                    radius = maxGlowRadius,
                )
                onDrawBehind {
                    if (showGlow) {
                        val sens = config.bassSensitivity.coerceIn(0.5f, 2.5f)
                        val snap = if (activeRhythm) reactiveState.value else null
                        val silent = snap == null || snap.isSilent
                        val lowEnergy = if (!silent) {
                            ((snap.subBass * 0.65f + snap.bass * 0.35f) * sens).coerceIn(0f, 1f)
                        } else 0f
                        val beatScaled = if (!silent) {
                            (snap.beat * sens).coerceIn(0f, 1f)
                        } else 0f
                        val baseAlpha = (0.34f * glowIntensity).coerceIn(0.08f, 0.78f)
                        val reactiveAlpha = ((lowEnergy * 0.40f + beatScaled * 0.52f) * glowIntensity)
                        val finalAlpha = (baseAlpha + reactiveAlpha).coerceIn(0.10f, 0.98f)
                        val spreadScale = (0.76f + glowIntensity * 0.12f + lowEnergy * 0.18f + beatScaled * 0.24f)
                            .coerceIn(0.68f, 1.48f)

                        scale(scaleX = spreadScale, scaleY = spreadScale, pivot = centerOffset) {
                            drawCircle(
                                brush = radialBrush,
                                radius = maxGlowRadius,
                                center = centerOffset,
                                alpha = finalAlpha,
                            )
                        }
                    }
                }
            }
            .then(
                if (!disableShadows && !showGlow) {
                    Modifier.shadow(10.dp, CircleShape, ambientColor = glowColor, spotColor = glowColor)
                } else {
                    Modifier
                },
            )
            .clip(CircleShape)
            .background(Color(0xFF141C17)),
        contentAlignment = Alignment.Center,
    ) {
        AlbumArtThumbnail(
            track = track,
            style = ThumbnailStyle.CIRCLE,
            width = innerArtSize,
            height = innerArtSize,
            modifier = Modifier.rotate(angle),
        )

        if (config.vinylHole) {
            val holeSize = innerArtSize * 0.28f
            Box(
                modifier = Modifier
                    .size(holeSize)
                    .clip(CircleShape)
                    .background(Color(0xFF101612)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(holeSize * 0.35f)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.6f)),
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = borderW.toPx().coerceAtLeast(1.5.dp.toPx())
            if (config.showProgressRing) {
                drawArc(
                    color = Color.White.copy(alpha = 0.2f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
                if (config.ringColor != BubbleRingColor.NONE) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress.coerceIn(0f, 1f),
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
            } else if (config.borderWidthDp > 0f && config.ringColor != BubbleRingColor.NONE) {
                drawCircle(
                    color = ringColor,
                    style = Stroke(width = borderW.toPx()),
                )
            }
            if (showGlow) {
                val sens = config.bassSensitivity.coerceIn(0.5f, 2.5f)
                val snap = if (activeRhythm) reactiveState.value else null
                val silent = snap == null || snap.isSilent
                val lowEnergy = if (!silent) ((snap.subBass * 0.65f + snap.bass * 0.35f) * sens).coerceIn(0f, 1f) else 0f
                val beatScaled = if (!silent) (snap.beat * sens).coerceIn(0f, 1f) else 0f
                val ringAlpha = ((0.20f + lowEnergy * 0.38f + beatScaled * 0.42f) * glowIntensity).coerceIn(0.08f, 0.92f)
                drawCircle(
                    color = glowColor.copy(alpha = ringAlpha),
                    style = Stroke(width = (borderW + (1.2f + beatScaled * 3.0f + lowEnergy * 1.4f).dp).toPx()),
                )
            } else if (activeRhythm) {
                val snap = reactiveState.value
                val sens = config.bassSensitivity.coerceIn(0.5f, 2.5f)
                val lowEnergy = ((snap.subBass * 0.65f + snap.bass * 0.35f) * sens).coerceIn(0f, 1f)
                val beatScaled = (snap.beat * sens).coerceIn(0f, 1f)
                if (!snap.isSilent && (beatScaled > 0.03f || lowEnergy > 0.06f)) {
                    drawCircle(
                        color = glowColor.copy(alpha = (beatScaled * 0.58f + lowEnergy * 0.42f).coerceIn(0f, 0.9f)),
                        style = Stroke(width = (borderW + (1.5f + beatScaled * 3.4f + lowEnergy * 1.4f).dp).toPx()),
                    )
                }
            }
        }
    }
}

/**
 * Draggable in-app circular floating bubble sharing FloatingBubbleConfig.
 * Tap reveals a sleek compact mini pill with Prev/Play/Next/Open/Close.
 */
@Composable
fun FloatingBubbleOverlay(
    playback: PlaybackUiState,
    config: FloatingBubbleConfig,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onDismiss: () -> Unit,
    positionMsFlow: StateFlow<Long>? = null,
    rhythmReactive: Boolean = true,
    disableShadows: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val visible = playback.isInAppBubbleVisible && playback.currentTrack != null
    if (!visible) return
    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + scaleIn(initialScale = 0.6f),
        exit = fadeOut() + scaleOut(targetScale = 0.6f),
        modifier = modifier.fillMaxSize(),
    ) {
        val track = playback.currentTrack ?: return@AnimatedVisibility

        var expanded by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val bubbleSizePx = with(density) { config.sizeDp.dp.toPx() }
            val safePadPx = with(density) { 8.dp.toPx() }
            val maxXPx = (with(density) { maxWidth.toPx() } - bubbleSizePx).coerceAtLeast(0f)
            val maxYPx = (with(density) { maxHeight.toPx() } - bubbleSizePx).coerceAtLeast(0f)

            var fracX by remember { mutableFloatStateOf(0.95f) }
            var fracY by remember { mutableFloatStateOf(0.55f) }

            val offsetX = remember { Animatable((fracX * maxXPx).coerceIn(0f, maxXPx)) }
            val offsetY = remember { Animatable((fracY * maxYPx).coerceIn(0f, maxYPx)) }

            LaunchedEffect(maxXPx, maxYPx, config.sizeDp) {
                offsetX.snapTo((fracX * maxXPx).coerceIn(safePadPx.coerceAtMost(maxXPx), (maxXPx - safePadPx).coerceAtLeast(0f)))
                offsetY.snapTo((fracY * maxYPx).coerceIn(safePadPx.coerceAtMost(maxYPx), (maxYPx - safePadPx).coerceAtLeast(0f)))
            }

            val isOnRightHalf = offsetX.value > maxXPx / 2f
            val nearBottom = offsetY.value > maxYPx - with(density) { 68.dp.toPx() }

            Column(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            offsetX.value.coerceIn(0f, maxXPx).roundToInt(),
                            offsetY.value.coerceIn(0f, maxYPx).roundToInt(),
                        )
                    }
                    .testTag("floating_in_app_bubble"),
                horizontalAlignment = if (isOnRightHalf) Alignment.End else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (expanded && nearBottom) {
                    CompactBubbleControlsPill(
                        isPlaying = playback.isPlaying,
                        onPrev = onSkipPrevious,
                        onTogglePlay = onTogglePlayPause,
                        onNext = onSkipNext,
                        onExpand = {
                            expanded = false
                            onExpand()
                        },
                        onClose = {
                            expanded = false
                            onDismiss()
                        },
                    )
                }

                Box(
                    modifier = Modifier
                        .pointerInput(config.locked, config.snapToEdge, maxXPx, maxYPx) {
                            if (!config.locked) {
                                detectDragGestures(
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val nextX = (offsetX.value + dragAmount.x).coerceIn(0f, maxXPx)
                                        val nextY = (offsetY.value + dragAmount.y).coerceIn(0f, maxYPx)
                                        fracX = if (maxXPx > 0f) (nextX / maxXPx).coerceIn(0f, 1f) else 0f
                                        fracY = if (maxYPx > 0f) (nextY / maxYPx).coerceIn(0f, 1f) else 0f
                                        scope.launch {
                                            offsetX.snapTo(nextX)
                                            offsetY.snapTo(nextY)
                                        }
                                    },
                                    onDragEnd = {
                                        if (config.snapToEdge) {
                                            val target = if (offsetX.value < maxXPx / 2f) safePadPx else maxXPx - safePadPx
                                            val clampedTarget = target.coerceIn(0f, maxXPx)
                                            fracX = if (maxXPx > 0f) (clampedTarget / maxXPx).coerceIn(0f, 1f) else 0f
                                            scope.launch {
                                                offsetX.animateTo(clampedTarget, tween(220))
                                            }
                                        }
                                    },
                                )
                            }
                        }
                        .clickable { expanded = !expanded },
                ) {
                    val bubblePosMs = if (positionMsFlow != null) {
                        val state by positionMsFlow.collectAsStateWithLifecycle()
                        state
                    } else {
                        playback.positionMs
                    }
                    val bubbleProgress = if (playback.durationMs > 0L) {
                        (bubblePosMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    CircularSpinningBubble(
                        track = track,
                        isPlaying = playback.isPlaying,
                        progress = bubbleProgress,
                        config = config,
                        rhythmReactive = rhythmReactive,
                        disableShadows = disableShadows,
                    )
                }

                if (expanded && !nearBottom) {
                    CompactBubbleControlsPill(
                        isPlaying = playback.isPlaying,
                        onPrev = onSkipPrevious,
                        onTogglePlay = onTogglePlayPause,
                        onNext = onSkipNext,
                        onExpand = {
                            expanded = false
                            onExpand()
                        },
                        onClose = {
                            expanded = false
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactBubbleControlsPill(
    isPlaying: Boolean,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SonoraSurfaceSheet.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, Color(0xFF3A463E)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrev) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onTogglePlay) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Reproducir o pausar",
                    tint = SonoraMintAccent,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Siguiente", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onExpand) {
                Icon(Icons.Rounded.OpenInFull, contentDescription = "Abrir reproductor", tint = Color(0xFF9AA7F0), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Cerrar burbuja", tint = Color(0xFFA0ACA3), modifier = Modifier.size(18.dp))
            }
        }
    }
}
