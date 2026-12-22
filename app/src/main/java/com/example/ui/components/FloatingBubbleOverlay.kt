package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.PlaybackUiState
import com.example.data.ThumbnailStyle
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceSheet
import kotlin.math.roundToInt

/**
 * Draggable in-app floating music bubble with glowing radial progress arc.
 * Complements Android's native Picture-in-Picture bubble when leaving the app.
 */
@Composable
fun FloatingBubbleOverlay(
    playback: PlaybackUiState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = playback.isInAppBubbleVisible && playback.currentTrack != null
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.6f),
        exit = fadeOut() + scaleOut(targetScale = 0.6f),
        modifier = modifier.fillMaxSize(),
    ) {
        val track = playback.currentTrack ?: return@AnimatedVisibility
        val progress = if (playback.durationMs > 0L) {
            (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val bubbleSizePx = with(density) { 74.dp.toPx() }
            val maxXPx = (with(density) { maxWidth.toPx() } - bubbleSizePx).coerceAtLeast(0f)
            val maxYPx = (with(density) { maxHeight.toPx() } - bubbleSizePx - with(density) { 96.dp.toPx() }).coerceAtLeast(0f)

            var offsetX by remember { mutableFloatStateOf(maxXPx - with(density) { 14.dp.toPx() }) }
            var offsetY by remember { mutableFloatStateOf(maxYPx * 0.65f) }

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            offsetX.coerceIn(0f, maxXPx).roundToInt(),
                            offsetY.coerceIn(0f, maxYPx).roundToInt(),
                        )
                    }
                    .pointerInput(maxXPx, maxYPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(0f, maxXPx)
                            offsetY = (offsetY + dragAmount.y).coerceIn(0f, maxYPx)
                        }
                    }
                    .testTag("floating_in_app_bubble"),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .shadow(14.dp, CircleShape, ambientColor = SonoraMintAccent, spotColor = SonoraIndigoBadge)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(SonoraSurfaceSheet, Color(0xFF0A0F0C)),
                            ),
                        )
                        .clickable(onClick = onExpand),
                    contentAlignment = Alignment.Center,
                ) {
                    AlbumArtThumbnail(
                        track = track,
                        style = ThumbnailStyle.CIRCLE,
                        width = 58.dp,
                        height = 58.dp,
                    )

                    Canvas(modifier = Modifier.size(70.dp)) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.14f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawArc(
                            brush = Brush.sweepGradient(listOf(SonoraIndigoBadge, SonoraMintAccent, SonoraIndigoBadge)),
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    // Semi-transparent center play/pause button
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f))
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Reproducir o pausar",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Small dismiss dot at top-right corner
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    color = SonoraSurfaceSheet,
                    shape = CircleShape,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar burbuja",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}
