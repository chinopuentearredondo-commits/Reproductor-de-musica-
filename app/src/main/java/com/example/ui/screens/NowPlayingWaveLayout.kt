package com.example.ui.screens

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BubbleChart
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BackgroundConfig
import com.example.data.NavTab
import com.example.data.PlaybackUiState
import com.example.data.RepeatModeState
import com.example.data.ThumbnailStyle
import com.example.playback.WaveformExtractor
import com.example.ui.components.AlbumArtThumbnail
import com.example.ui.components.SonoraBackgroundLayer
import com.example.ui.components.SonoraBottomNavBar
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraSurfaceSheet
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Alternate Poweramp-inspired Now Playing layout modeled after the user's photo #2:
 * wide rounded landscape cover art (with horizontal swipe left=prev / right=next),
 * Like/Dislike + overflow menu row, translucent title/artist pills,
 * EQ/Timer & Repeat/Shuffle pill row, full-width interactive waveform seekbar
 * with overlaid circular transport cluster (RW10, Prev, Play/Pause, Next, FF10),
 * time badges, format badge, and docked bottom navigation icons.
 * Uses Music 3000's active theme palette and customizable background layer.
 */
@Composable
fun NowPlayingWaveLayout(
    playback: PlaybackUiState,
    backgroundConfig: BackgroundConfig,
    selectedTab: NavTab,
    lowPowerMode: Boolean = false,
    onSelectTab: (NavTab) -> Unit,
    onClose: () -> Unit,
    onToggleStyle: () -> Unit,
    onMinimizeBubble: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenAiTrackInsight: () -> Unit,
    onAddCurrentTrackToPlaylist: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetRating: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playback.currentTrack ?: return
    val duration = playback.durationMs.coerceAtLeast(1L)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 64.dp.toPx() }
    val dragOffset = remember { Animatable(0f) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    // Real audio waveform extracted from the track's file (cached in memory + disk)
    var waveformAmplitudes by remember(track.id) { mutableStateOf<FloatArray?>(null) }
    LaunchedEffect(track.id, track.contentUri, track.durationMs, track.fileSizeBytes) {
        val result = WaveformExtractor.extractWaveform(
            context = context,
            trackId = track.id,
            contentUri = track.contentUri,
            durationMs = duration,
            fileSizeBytes = track.fileSizeBytes,
        )
        waveformAmplitudes = result.amplitudes
    }

    // Silky-smooth frame-interpolated playback clock (avoids 500ms/1s discrete jumps)
    var isDraggingWaveform by remember(track.id) { mutableStateOf(false) }
    var anchorPosMs by remember(track.id) { mutableDoubleStateOf(playback.positionMs.toDouble()) }
    var anchorTimeNanos by remember(track.id) { mutableLongStateOf(SystemClock.elapsedRealtimeNanos()) }
    var smoothPosMs by remember(track.id) { mutableDoubleStateOf(playback.positionMs.toDouble()) }

    val latestIsPlaying by rememberUpdatedState(playback.isPlaying)
    LaunchedEffect(track.id, playback.positionMs, playback.isPlaying) {
        if (isDraggingWaveform) return@LaunchedEffect
        val nowNanos = SystemClock.elapsedRealtimeNanos()
        val extrapolated = if (playback.isPlaying) {
            (anchorPosMs + (nowNanos - anchorTimeNanos) / 1_000_000.0)
                .coerceIn(0.0, duration.toDouble())
        } else {
            anchorPosMs
        }
        val target = playback.positionMs.toDouble().coerceIn(0.0, duration.toDouble())
        val drift = abs(target - extrapolated)
        if (!playback.isPlaying || drift >= 220.0) {
            anchorPosMs = target
            anchorTimeNanos = nowNanos
            smoothPosMs = target
        } else {
            // Gently absorb minor clock drift without causing visible backward jerks
            anchorPosMs = extrapolated + (target - extrapolated) * 0.35
            anchorTimeNanos = nowNanos
        }
    }

    LaunchedEffect(track.id, playback.isPlaying, isDraggingWaveform, lowPowerMode, duration) {
        if (!playback.isPlaying || isDraggingWaveform) return@LaunchedEffect
        val minFrameStepNanos = if (lowPowerMode) 32_000_000L else 0L // ~30fps in Game Mode, native 60/120fps normally
        var lastEmitNanos = 0L
        while (latestIsPlaying && !isDraggingWaveform) {
            withFrameNanos { frameNanos ->
                if (minFrameStepNanos == 0L || frameNanos - lastEmitNanos >= minFrameStepNanos) {
                    val elapsedMs = (SystemClock.elapsedRealtimeNanos() - anchorTimeNanos) / 1_000_000.0
                    smoothPosMs = (anchorPosMs + elapsedMs).coerceIn(0.0, duration.toDouble())
                    lastEmitNanos = frameNanos
                }
            }
        }
    }

    val displaySeconds by remember(track.id) {
        derivedStateOf { (smoothPosMs.toLong().coerceIn(0L, duration)) / 1000L }
    }

    val liked = track.rating >= 4
    val disliked = track.rating == 1

    Box(
        modifier = modifier
            .fillMaxSize()
            // Absorb stray taps so nothing falls through to the track list behind Now Playing
            .pointerInput(Unit) {
                detectTapGestures { /* consume */ }
            },
    ) {
        SonoraBackgroundLayer(config = backgroundConfig, lowPowerMode = lowPowerMode)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Compact top bar: Close | Toggle Classic Layout | AI & Bubble
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("wave_player_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_close_player),
                        tint = SonoraTextPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SonoraSurfacePill.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onToggleStyle)
                        .testTag("now_playing_toggle_style"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ViewAgenda,
                            contentDescription = "Cambiar a diseño clásico",
                            tint = SonoraMintAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Vista clásica",
                            style = MaterialTheme.typography.labelMedium,
                            color = SonoraTextPrimary,
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onOpenAiTrackInsight,
                        modifier = Modifier.testTag("wave_player_ai_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Analizar canción con IA",
                            tint = SonoraIndigoBadge,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = onMinimizeBubble,
                        modifier = Modifier.testTag("wave_player_bubble_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BubbleChart,
                            contentDescription = stringResource(R.string.cd_minimize_bubble),
                            tint = SonoraMintAccent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.35f))

            // Wide Landscape Rounded Album Cover (swipe left = previous, swipe right = next)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .pointerInput(track.id, swipeThresholdPx) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    dragOffset.snapTo((dragOffset.value + dragAmount).coerceIn(-280f, 280f))
                                }
                            },
                            onDragEnd = {
                                val finalDrag = dragOffset.value
                                when {
                                    finalDrag < -swipeThresholdPx -> onPrevious()
                                    finalDrag > swipeThresholdPx -> onNext()
                                }
                                scope.launch {
                                    dragOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dragOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            },
                        )
                    }
                    .testTag("wave_cover_swipe_area"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.58f)
                        .graphicsLayer {
                            translationX = dragOffset.value * 0.48f
                            rotationZ = (dragOffset.value / 180f) * 2.0f
                        }
                        .shadow(22.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black, spotColor = SonoraIndigoBadge)
                        .clip(RoundedCornerShape(24.dp)),
                ) {
                    AlbumArtThumbnail(
                        track = track,
                        style = ThumbnailStyle.SQUARE,
                        width = 400.dp,
                        height = 260.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp)),
                    )
                }

                val indicatorAlpha = (abs(dragOffset.value) / swipeThresholdPx).coerceIn(0f, 1f)
                if (dragOffset.value < -12f) {
                    Surface(
                        shape = CircleShape,
                        color = SonoraSurfacePill.copy(alpha = 0.88f),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp)
                            .alpha(indicatorAlpha),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Anterior",
                            tint = SonoraMintAccent,
                            modifier = Modifier.padding(10.dp).size(26.dp),
                        )
                    }
                } else if (dragOffset.value > 12f) {
                    Surface(
                        shape = CircleShape,
                        color = SonoraSurfacePill.copy(alpha = 0.88f),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 12.dp)
                            .alpha(indicatorAlpha),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Siguiente",
                            tint = SonoraMintAccent,
                            modifier = Modifier.padding(10.dp).size(26.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.35f))

            // Row 1 below cover: Like / Dislike pill group (left) + Overflow menu button (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = SonoraSurfacePill.copy(alpha = 0.58f),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.45f)),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onSetRating(track.id, if (liked) 0 else 5) },
                            modifier = Modifier.testTag("wave_like_button"),
                        ) {
                            Icon(
                                imageVector = if (liked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                                contentDescription = "Me gusta",
                                tint = if (liked) SonoraMintAccent else SonoraTextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(22.dp)
                                .background(SonoraSurfacePillBorder.copy(alpha = 0.6f)),
                        )
                        IconButton(
                            onClick = { onSetRating(track.id, if (disliked) 0 else 1) },
                            modifier = Modifier.testTag("wave_dislike_button"),
                        ) {
                            Icon(
                                imageVector = if (disliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                                contentDescription = "No me gusta",
                                tint = if (disliked) SonoraIndigoBadge else SonoraTextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Box {
                    Surface(
                        shape = CircleShape,
                        color = SonoraSurfacePill.copy(alpha = 0.58f),
                        border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.45f)),
                    ) {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("wave_more_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Más opciones",
                                tint = SonoraTextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = SonoraSurfaceSheet,
                    ) {
                        DropdownMenuItem(
                            text = { Text("Cambiar a vista clásica", color = SonoraTextPrimary) },
                            leadingIcon = { Icon(Icons.Outlined.ViewAgenda, null, tint = SonoraMintAccent) },
                            onClick = {
                                showOverflowMenu = false
                                onToggleStyle()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Agregar a una lista", color = SonoraTextPrimary) },
                            leadingIcon = { Icon(Icons.Outlined.PlaylistAdd, null, tint = SonoraTextPrimary) },
                            onClick = {
                                showOverflowMenu = false
                                onAddCurrentTrackToPlaylist()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Estilos y fondos", color = SonoraTextPrimary) },
                            leadingIcon = { Icon(Icons.Outlined.Palette, null, tint = SonoraIndigoBadge) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenThemes()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Analizar con IA", color = SonoraTextPrimary) },
                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null, tint = SonoraIndigoBadge) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenAiTrackInsight()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Burbuja flotante", color = SonoraTextPrimary) },
                            leadingIcon = { Icon(Icons.Outlined.BubbleChart, null, tint = SonoraMintAccent) },
                            onClick = {
                                showOverflowMenu = false
                                onMinimizeBubble()
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Track title & artist/album inside sleek left-aligned translucent pills
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.42f),
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = SonoraTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.34f),
                ) {
                    Text(
                        text = "${track.artist} — ${track.album}",
                        style = MaterialTheme.typography.labelLarge,
                        color = SonoraTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Row 2: [EQ / Wave] [Sleep Timer]   ----   [Repeat] [Shuffle]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactActionPill(
                        active = false,
                        onClick = onOpenEqualizer,
                        contentDescription = "Ecualizador",
                        testTag = "wave_eq_button",
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = SonoraTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    CompactActionPill(
                        active = playback.sleepTimer.isActive,
                        onClick = onOpenSleepTimer,
                        contentDescription = "Temporizador para dormir",
                        testTag = "wave_sleep_button",
                    ) {
                        Icon(
                            imageVector = if (playback.sleepTimer.isActive) Icons.Outlined.Bedtime else Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = if (playback.sleepTimer.isActive) SonoraMintAccent else SonoraTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactActionPill(
                        active = playback.repeatMode != RepeatModeState.OFF,
                        onClick = onCycleRepeat,
                        contentDescription = stringResource(R.string.cd_repeat),
                        testTag = "wave_repeat_button",
                    ) {
                        Icon(
                            imageVector = if (playback.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = if (playback.repeatMode != RepeatModeState.OFF) SonoraMintAccent else SonoraTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    CompactActionPill(
                        active = playback.shuffleEnabled,
                        onClick = onToggleShuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        testTag = "wave_shuffle_button",
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = if (playback.shuffleEnabled) SonoraMintAccent else SonoraTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.45f))

            // Unobstructed Poweramp-style scrolling real audio waveform seekbar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                InteractiveWaveformSeekbar(
                    trackId = track.id,
                    amplitudes = waveformAmplitudes,
                    smoothPosMsProvider = { smoothPosMs },
                    durationMs = duration,
                    isDragging = isDraggingWaveform,
                    onDragStart = {
                        isDraggingWaveform = true
                    },
                    onDragProgress = { newPosMs ->
                        smoothPosMs = newPosMs.coerceIn(0.0, duration.toDouble())
                    },
                    onCommitSeek = { targetMs ->
                        val clamped = targetMs.coerceIn(0L, duration)
                        val nowNanos = SystemClock.elapsedRealtimeNanos()
                        anchorPosMs = clamped.toDouble()
                        anchorTimeNanos = nowNanos
                        smoothPosMs = clamped.toDouble()
                        isDraggingWaveform = false
                        onSeekTo(clamped)
                    },
                    onDragCancel = {
                        val nowNanos = SystemClock.elapsedRealtimeNanos()
                        anchorPosMs = playback.positionMs.toDouble()
                        anchorTimeNanos = nowNanos
                        smoothPosMs = playback.positionMs.toDouble()
                        isDraggingWaveform = false
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Time badges tucked cleanly beneath waveform outer edges
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 2.dp),
                ) {
                    Text(
                        text = formatDurationMs(displaySeconds * 1000L),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = SonoraTextPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 2.dp),
                ) {
                    Text(
                        text = formatDurationMs(playback.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = SonoraTextPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 5-button circular transport cluster right below the unobstructed waveform
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Outer left: -10s rewind
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            val target = (smoothPosMs.toLong() - 10_000L).coerceAtLeast(0L)
                            anchorPosMs = target.toDouble()
                            anchorTimeNanos = SystemClock.elapsedRealtimeNanos()
                            smoothPosMs = target.toDouble()
                            onSeekTo(target)
                        }
                        .testTag("wave_rewind_10"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FastRewind,
                            contentDescription = "Retroceder 10 segundos",
                            tint = SonoraTextPrimary.copy(alpha = 0.9f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Inner left: Previous track
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPrevious)
                        .testTag("wave_prev_track"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_prev_track),
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                // Center hero: Play / Pause
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.94f),
                    border = BorderStroke(1.5.dp, SonoraMintAccent.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .size(72.dp)
                        .shadow(14.dp, CircleShape, ambientColor = SonoraMintAccent, spotColor = SonoraMintAccent)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("wave_play_pause"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = Color.White,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }

                // Inner right: Next track
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onNext)
                        .testTag("wave_next_track"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_track),
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                // Outer right: +10s forward
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            val target = (smoothPosMs.toLong() + 10_000L).coerceAtMost(duration)
                            anchorPosMs = target.toDouble()
                            anchorTimeNanos = SystemClock.elapsedRealtimeNanos()
                            smoothPosMs = target.toDouble()
                            onSeekTo(target)
                        }
                        .testTag("wave_forward_10"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = "Adelantar 10 segundos",
                            tint = SonoraTextPrimary.copy(alpha = 0.9f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.25f))

            // Subtle audio format metadata pill centered above bottom nav
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.35f)),
            ) {
                val yr = if (track.year > 0) " • ${track.year}" else ""
                Text(
                    text = "${track.format.uppercase()}$yr • ${formatDurationMs(track.durationMs)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = SonoraTextPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Docked bottom navigation bar matching photo #2 (tapping any tab closes player & switches)
            SonoraBottomNavBar(
                selectedTab = selectedTab,
                onSelectTab = { tab ->
                    onClose()
                    onSelectTab(tab)
                },
            )
        }
    }
}

@Composable
private fun CompactActionPill(
    active: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) SonoraIndigoBadge.copy(alpha = 0.35f) else SonoraSurfacePill.copy(alpha = 0.52f),
        border = BorderStroke(
            1.dp,
            if (active) SonoraMintAccent.copy(alpha = 0.75f) else SonoraSurfacePillBorder.copy(alpha = 0.45f),
        ),
        modifier = Modifier
            .size(width = 56.dp, height = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

/**
 * Poweramp-inspired horizontally scrolling waveform seekbar driven by real PCM audio loudness
 * (quiet sections stay low, silence flattens near zero, loud drops rise tall) with a crisp
 * centered vertical hairline playhead separating dimmed played bars from bright unplayed bars.
 * Reads playback progress smoothly inside DrawScope so playback glides pixel-by-pixel with
 * zero discrete bar jumping and zero unnecessary full-screen recompositions.
 */
@Composable
private fun InteractiveWaveformSeekbar(
    trackId: String,
    amplitudes: FloatArray?,
    smoothPosMsProvider: () -> Double,
    durationMs: Long,
    isDragging: Boolean,
    onDragStart: () -> Unit,
    onDragProgress: (Double) -> Unit,
    onCommitSeek: (Long) -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val barPitchPx = with(density) { 6.5.dp.toPx() }
    val barWidthPx = with(density) { 3.8.dp.toPx() }
    val edgeFadePx = with(density) { 26.dp.toPx() }
    val minBarHeightPx = with(density) { 2.5.dp.toPx() }
    val playheadWidthPx = with(density) { 1.8.dp.toPx() }
    val playheadHaloWidthPx = with(density) { 4.dp.toPx() }

    val bucketCount = amplitudes?.size ?: 200
    val totalWaveWidthPx = (bucketCount * barPitchPx).coerceAtLeast(1f)

    // Smoothly rise from calm baseline once real waveform finishes extracting
    val reveal by animateFloatAsState(
        targetValue = if (amplitudes != null) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "waveform_reveal",
    )

    val playedColor = SonoraTextPrimary.copy(alpha = 0.25f)
    val unplayedColor = SonoraTextPrimary.copy(alpha = 0.90f)
    val playheadColor = if (isDragging) SonoraMintAccent else SonoraTextPrimary.copy(alpha = 0.92f)
    val playheadHaloColor = Color.Black.copy(alpha = 0.36f)
    val baselineColor = SonoraTextPrimary.copy(alpha = 0.22f)

    val latestPosProvider by rememberUpdatedState(smoothPosMsProvider)
    val latestOnCommitSeek by rememberUpdatedState(onCommitSeek)
    val latestOnDragProgress by rememberUpdatedState(onDragProgress)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    Canvas(
        modifier = modifier
            .pointerInput(trackId, durationMs, totalWaveWidthPx) {
                detectTapGestures { offset ->
                    val centerX = size.width / 2f
                    val deltaFrac = (offset.x - centerX) / totalWaveWidthPx
                    val currentMs = latestPosProvider()
                    val targetMs = (currentMs + deltaFrac * durationMs)
                        .toLong()
                        .coerceIn(0L, durationMs)
                    latestOnCommitSeek(targetMs)
                }
            }
            .pointerInput(trackId, durationMs, totalWaveWidthPx) {
                var dragPosMs = 0.0
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragPosMs = latestPosProvider()
                        latestOnDragStart()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        // Drag left = advance forward; drag right = rewind
                        val deltaMs = (-dragAmount / totalWaveWidthPx) * durationMs
                        dragPosMs = (dragPosMs + deltaMs).coerceIn(0.0, durationMs.toDouble())
                        latestOnDragProgress(dragPosMs)
                    },
                    onDragEnd = {
                        latestOnCommitSeek(dragPosMs.toLong().coerceIn(0L, durationMs))
                    },
                    onDragCancel = {
                        latestOnDragCancel()
                    },
                )
            }
            .testTag("wave_seekbar"),
    ) {
        val totalW = size.width
        val totalH = size.height
        val centerX = totalW / 2f
        val centerY = totalH / 2f
        val maxBarH = totalH * 0.86f
        val corner = CornerRadius(barWidthPx / 2f, barWidthPx / 2f)

        val currentMs = latestPosProvider()
        val smoothProgress = (currentMs / durationMs.coerceAtLeast(1L).toDouble())
            .coerceIn(0.0, 1.0)
            .toFloat()

        // Calm horizontal hairline while extracting real PCM peaks (never fake random bars)
        val wave = amplitudes
        if (wave == null || wave.isEmpty()) {
            val startX = (centerX - smoothProgress * totalWaveWidthPx).coerceAtLeast(0f)
            val endX = (centerX + (1f - smoothProgress) * totalWaveWidthPx).coerceAtMost(totalW)
            drawLine(
                color = baselineColor,
                start = Offset(startX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = minBarHeightPx,
                cap = StrokeCap.Round,
            )
        } else {
            val n = wave.size
            val scrollOffsetPx = smoothProgress * totalWaveWidthPx

            // Draw only bars visible inside the viewport for minimal GPU work
            val firstFrac = (scrollOffsetPx - centerX - barWidthPx) / totalWaveWidthPx
            val lastFrac = (scrollOffsetPx + (totalW - centerX) + barWidthPx) / totalWaveWidthPx
            val firstIdx = floor(firstFrac * n).toInt().coerceIn(0, n - 1)
            val lastIdx = ceil(lastFrac * n).toInt().coerceIn(0, n - 1)

            fun drawVisibleBars(baseColor: Color) {
                for (idx in firstIdx..lastIdx) {
                    val barCenterFrac = (idx + 0.5f) / n
                    val barCenterX = centerX + (barCenterFrac - smoothProgress) * totalWaveWidthPx
                    val leftEdgeFactor = (barCenterX / edgeFadePx).coerceIn(0f, 1f)
                    val rightEdgeFactor = ((totalW - barCenterX) / edgeFadePx).coerceIn(0f, 1f)
                    val edgeAlpha = leftEdgeFactor.coerceAtMost(rightEdgeFactor)
                    if (edgeAlpha <= 0.01f) continue

                    val rawAmp = wave[idx].coerceIn(0f, 1f) * reveal
                    val barH = if (rawAmp <= 0.04f) {
                        minBarHeightPx
                    } else {
                        (maxBarH * rawAmp).coerceAtLeast(minBarHeightPx)
                    }
                    val topY = centerY - barH / 2f
                    val drawColor = if (edgeAlpha < 0.99f) {
                        baseColor.copy(alpha = baseColor.alpha * edgeAlpha)
                    } else {
                        baseColor
                    }
                    drawRoundRect(
                        color = drawColor,
                        topLeft = Offset(barCenterX - barWidthPx / 2f, topY),
                        size = Size(barWidthPx, barH),
                        cornerRadius = corner,
                    )
                }
            }

            // Two sub-pixel clipped passes split cleanly down the center playhead line
            clipRect(left = 0f, top = 0f, right = centerX, bottom = totalH) {
                drawVisibleBars(playedColor)
            }
            clipRect(left = centerX, top = 0f, right = totalW, bottom = totalH) {
                drawVisibleBars(unplayedColor)
            }
        }

        // Crisp vertical hairline playhead centered at x = width / 2
        val lineTop = totalH * 0.04f
        val lineBottom = totalH * 0.96f
        drawLine(
            color = playheadHaloColor,
            start = Offset(centerX, lineTop),
            end = Offset(centerX, lineBottom),
            strokeWidth = playheadHaloWidthPx,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = playheadColor,
            start = Offset(centerX, lineTop),
            end = Offset(centerX, lineBottom),
            strokeWidth = playheadWidthPx,
            cap = StrokeCap.Round,
        )
    }
}
