package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import com.example.R
import com.example.data.AnimatedThemeStyle
import com.example.data.BackgroundConfig
import com.example.data.ListeningStatsSummary
import com.example.data.PlaybackUiState
import com.example.data.RepeatModeState
import com.example.data.ThumbnailStyle
import com.example.ui.components.AlbumArtThumbnail
import com.example.ui.components.AudioReactiveSnapshot
import com.example.ui.components.ReactiveThemeBackground
import com.example.ui.components.RgbMenuPalette
import com.example.ui.components.SonoraBackgroundLayer
import com.example.ui.components.buildRgbMenuPalette
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatListeningHuman
import com.example.ui.components.neonSpectrumBarLevel
import com.example.ui.components.rememberAudioReactiveSnapshot
import com.example.ui.components.rememberThrottledReactiveSnapshot
import kotlinx.coroutines.launch
import kotlin.math.abs
import com.example.ui.theme.SonoraAmberStar
import com.example.ui.theme.SonoraBgForestMid
import com.example.ui.theme.SonoraBgForestTop
import com.example.ui.theme.SonoraBgObsidian
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary

@Composable
fun NowPlayingScreen(
    playback: PlaybackUiState,
    stats: ListeningStatsSummary,
    backgroundConfig: BackgroundConfig = BackgroundConfig(),
    animatedThemeStyle: AnimatedThemeStyle = AnimatedThemeStyle.BASS_PULSE,
    lowPowerMode: Boolean = false,
    screenEdgeCornerRadius: Dp = 28.dp,
    onClose: () -> Unit,
    onToggleStyle: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenLyrics: () -> Unit = {},
    onMinimizeBubble: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenAiTrackInsight: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetRating: (String, Int) -> Unit,
    positionMsFlow: StateFlow<Long>? = null,
    modifier: Modifier = Modifier,
) {
    val track = playback.currentTrack ?: return
    val duration = playback.durationMs.coerceAtLeast(1L)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 64.dp.toPx() }
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val dragOffset = remember { Animatable(0f) }
    val dismissOffsetY = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    val effectiveThemeStyle = if (lowPowerMode) AnimatedThemeStyle.NONE else animatedThemeStyle
    val reactiveState = rememberAudioReactiveSnapshot(
        style = effectiveThemeStyle,
        isPlaying = playback.isPlaying && !lowPowerMode,
        lowPowerMode = lowPowerMode,
    )
    val waveReactiveState = if (effectiveThemeStyle != AnimatedThemeStyle.NONE) {
        reactiveState
    } else {
        rememberAudioReactiveSnapshot(
            style = if (playback.isPlaying && !lowPowerMode) AnimatedThemeStyle.NEON_SPECTRUM else AnimatedThemeStyle.NONE,
            isPlaying = playback.isPlaying && !lowPowerMode,
            lowPowerMode = lowPowerMode,
        )
    }
    val uiReactiveState = rememberThrottledReactiveSnapshot(
        source = reactiveState,
        style = effectiveThemeStyle,
        isPlaying = playback.isPlaying && !lowPowerMode,
    )
    val reactiveSnap = uiReactiveState.value
    val rgb = remember(effectiveThemeStyle, reactiveSnap) {
        buildRgbMenuPalette(effectiveThemeStyle, reactiveSnap)
    }
    val rgbBorderBrush = remember(rgb) {
        if (rgb.isActive) {
            Brush.linearGradient(listOf(rgb.primary, rgb.secondary, rgb.tertiary))
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dismissOffsetY.value
                val dismissProgress = (dismissOffsetY.value / (dismissThresholdPx * 2.5f)).coerceIn(0f, 1f)
                alpha = 1f - dismissProgress * 0.25f
                val s = 1f - dismissProgress * 0.04f
                scaleX = s
                scaleY = s
            }
            .pointerInput(Unit) {
                detectTapGestures { /* consume stray tap */ }
            },
    ) {
        SonoraBackgroundLayer(
            config = backgroundConfig,
            lowPowerMode = lowPowerMode,
            disableBlur = lowPowerMode,
        )
        ReactiveThemeBackground(
            style = effectiveThemeStyle,
            snapshotProvider = { reactiveState.value },
            screenEdgeCornerRadius = screenEdgeCornerRadius,
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            val isCompactWindow = maxHeight < 680.dp
            val isUltraCompact = maxHeight < 520.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isCompactWindow) 14.dp else 20.dp, vertical = if (isCompactWindow) 4.dp else 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("now_playing_close")) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_close_player),
                        tint = SonoraTextPrimary,
                        modifier = Modifier.size(32.dp),
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "REPRODUCIENDO DESDE",
                        style = MaterialTheme.typography.labelSmall,
                        color = SonoraTextMuted,
                    )
                    Text(
                        text = track.folderName,
                        style = MaterialTheme.typography.labelLarge,
                        color = SonoraMintAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row {
                    IconButton(
                        onClick = onOpenLyrics,
                        modifier = Modifier.testTag("classic_lyrics_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lyrics,
                            contentDescription = "Letra sincronizada",
                            tint = if (rgb.isActive) rgb.primary else SonoraMintAccent,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                    IconButton(
                        onClick = onToggleStyle,
                        modifier = Modifier.testTag("classic_to_wave_toggle"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = "Cambiar a vista onda",
                            tint = SonoraMintAccent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("now_playing_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Configuración",
                            tint = if (rgb.isActive) rgb.secondary else SonoraIndigoBadge,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    IconButton(
                        onClick = onMinimizeBubble,
                        modifier = Modifier.testTag("now_playing_bubble_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BubbleChart,
                            contentDescription = stringResource(R.string.cd_minimize_bubble),
                            tint = SonoraMintAccent,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactWindow) 4.dp else 10.dp))

            // Swipeable Hero Album Art + Track Info (swipe left = next, swipe right = previous)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(track.id, swipeThresholdPx, dismissThresholdPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            var totalDx = 0f
                            var totalDy = 0f
                            var axis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical down
                            val slopChange = awaitTouchSlopOrCancellation(down.id) { change, over ->
                                totalDx += over.x
                                totalDy += over.y
                                if (abs(over.x) >= abs(over.y)) {
                                    axis = 1
                                    change.consume()
                                } else if (over.y > 0f) {
                                    axis = 2
                                    change.consume()
                                }
                            }
                            if (slopChange != null && axis != 0) {
                                if (axis == 1) {
                                    scope.launch { dragOffset.snapTo(totalDx.coerceIn(-280f, 280f)) }
                                } else if (axis == 2) {
                                    scope.launch { dismissOffsetY.snapTo(totalDy.coerceAtLeast(0f)) }
                                }
                                val pointerId = slopChange.id
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) break
                                    val delta = change.positionChange()
                                    if (axis == 1) {
                                        totalDx += delta.x
                                        change.consume()
                                        val target = totalDx.coerceIn(-280f, 280f)
                                        scope.launch { dragOffset.snapTo(target) }
                                    } else if (axis == 2) {
                                        totalDy = (totalDy + delta.y).coerceAtLeast(0f)
                                        change.consume()
                                        val target = totalDy.coerceAtMost(720f)
                                        scope.launch { dismissOffsetY.snapTo(target) }
                                    }
                                }
                                if (axis == 1) {
                                    when {
                                        totalDx < -swipeThresholdPx -> onNext()
                                        totalDx > swipeThresholdPx -> onPrevious()
                                    }
                                    scope.launch {
                                        dragOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                    }
                                } else if (axis == 2 && !isDismissing) {
                                    if (totalDy > dismissThresholdPx) {
                                        isDismissing = true
                                        scope.launch {
                                            dismissOffsetY.animateTo(
                                                targetValue = 1600f,
                                                animationSpec = androidx.compose.animation.core.tween(190),
                                            )
                                            onClose()
                                        }
                                    } else {
                                        scope.launch {
                                            dismissOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .testTag("now_playing_swipe_area"),
                contentAlignment = Alignment.Center,
            ) {
                val indicatorAlpha = (abs(dragOffset.value) / swipeThresholdPx).coerceIn(0f, 1f)
                if (dragOffset.value < -12f) {
                    Surface(
                        shape = CircleShape,
                        color = SonoraSurfacePill.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp)
                            .alpha(indicatorAlpha),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Siguiente",
                            tint = if (rgb.isActive) rgb.primary else SonoraMintAccent,
                            modifier = Modifier.padding(10.dp).size(26.dp),
                        )
                    }
                } else if (dragOffset.value > 12f) {
                    Surface(
                        shape = CircleShape,
                        color = SonoraSurfacePill.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 4.dp)
                            .alpha(indicatorAlpha),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Anterior",
                            tint = if (rgb.isActive) rgb.primary else SonoraMintAccent,
                            modifier = Modifier.padding(10.dp).size(26.dp),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = dragOffset.value * 0.48f
                            rotationZ = (dragOffset.value / 160f) * 2.2f
                        },
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        val coverSide = minOf(maxWidth, maxHeight, 286.dp).coerceAtLeast(96.dp)
                        Box(
                            modifier = Modifier
                                .size(coverSide)
                                .graphicsLayer {
                                    val snap = reactiveState.value
                                    val bassScale = if (effectiveThemeStyle != AnimatedThemeStyle.NONE && !snap.isSilent) {
                                        1f + snap.beat * 0.024f
                                    } else 1f
                                    scaleX = bassScale
                                    scaleY = bassScale
                                }
                                .then(
                                    if (!lowPowerMode) {
                                        Modifier.shadow(
                                            if (isCompactWindow) 14.dp else 28.dp,
                                            RoundedCornerShape(if (isCompactWindow) 22.dp else 34.dp),
                                            ambientColor = if (rgb.isActive) rgb.primary else SonoraIndigoBadge,
                                            spotColor = if (rgb.isActive) rgb.secondary else SonoraMintAccent,
                                        )
                                    } else Modifier,
                                )
                                .then(
                                    if (rgbBorderBrush != null) {
                                        Modifier.border(
                                            width = 2.5.dp,
                                            brush = rgbBorderBrush,
                                            shape = RoundedCornerShape(if (isCompactWindow) 22.dp else 34.dp),
                                        )
                                    } else Modifier,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            AlbumArtThumbnail(
                                track = track,
                                style = ThumbnailStyle.SQUARE,
                                width = 286.dp,
                                height = 286.dp,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(if (isCompactWindow) 22.dp else 34.dp)),
                            )
                        }
                    }

                    if (!isUltraCompact) {
                        Spacer(modifier = Modifier.height(if (isCompactWindow) 6.dp else 14.dp))

                        // Subtle audio format & metadata pill
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SonoraSurfacePill.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.5f)),
                        ) {
                            val yr = if (track.year > 0) " • ${track.year}" else ""
                            Text(
                                text = "${track.format.uppercase()}$yr • ${formatDurationMs(track.durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SonoraTextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactWindow) 6.dp else 14.dp))

                    // Track Title & Artist with automatic marquee scrolling animation when too long
                    key(track.id) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = SonoraTextPrimary,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    initialDelayMillis = 1200,
                                    repeatDelayMillis = 1800,
                                    velocity = 36.dp,
                                ),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${track.artist} — ${track.album}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = SonoraTextSecondary,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    initialDelayMillis = 1600,
                                    repeatDelayMillis = 2000,
                                    velocity = 30.dp,
                                ),
                        )
                    }
                }
            }

            if (!isUltraCompact) {
                Spacer(modifier = Modifier.height(if (isCompactWindow) 4.dp else 10.dp))

                // 5-Star Rating Row (powers "Por puntuación" sorting!)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (star in 1..5) {
                        val filled = star <= track.rating
                        IconButton(
                            onClick = { onSetRating(track.id, if (track.rating == star) 0 else star) },
                        ) {
                            Icon(
                                imageVector = if (filled) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Puntuar $star estrellas",
                                tint = if (filled) SonoraAmberStar else SonoraTextMuted,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactWindow) 4.dp else 12.dp))

            // Mirrored Neon Spectrum Waveform Strip (synced to live audio bands)
            NowPlayingWaveStrip(
                isPlaying = playback.isPlaying && !lowPowerMode,
                lowPowerMode = lowPowerMode,
                rgbPalette = rgb,
                reactiveSnapProvider = { waveReactiveState.value },
            )

            Spacer(modifier = Modifier.height(if (isCompactWindow) 4.dp else 8.dp))

            // Isolated seekbar + timestamps so 500ms ticks don't recompose artwork or controls
            ClassicSeekSection(
                positionMsFlow = positionMsFlow,
                fallbackPositionMs = playback.positionMs,
                durationMs = duration,
                displayDurationMs = playback.durationMs,
                onSeekTo = onSeekTo,
            )

            Spacer(modifier = Modifier.height(if (isCompactWindow) 6.dp else 16.dp))

            // Main Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (playback.shuffleEnabled) SonoraMintAccent else SonoraTextMuted,
                        modifier = Modifier.size(24.dp),
                    )
                }

                IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_prev_track),
                        tint = SonoraTextPrimary,
                        modifier = Modifier.size(38.dp),
                    )
                }

                Surface(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("now_playing_play_pause"),
                    color = SonoraMintAccent,
                    shape = CircleShape,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = Color(0xFF0A140F),
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }

                IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = SonoraTextPrimary,
                        modifier = Modifier.size(38.dp),
                    )
                }

                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (playback.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (playback.repeatMode != RepeatModeState.OFF) SonoraMintAccent else SonoraTextMuted,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Quick Feature Pills: Sleep Timer & Listening Time Counter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenSleepTimer),
                    color = if (playback.sleepTimer.isActive) SonoraIndigoBadge.copy(alpha = 0.28f) else SonoraSurfacePill.copy(alpha = 0.55f),
                    border = BorderStroke(
                        1.dp,
                        if (playback.sleepTimer.isActive) SonoraIndigoBadge else SonoraSurfacePillBorder.copy(alpha = 0.5f),
                    ),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bedtime,
                            contentDescription = null,
                            tint = if (playback.sleepTimer.isActive) SonoraMintAccent else SonoraTextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (playback.sleepTimer.isActive) {
                                if (playback.sleepTimer.stopAtEndOfTrack) "Fin de pista"
                                else formatDurationMs(playback.sleepTimer.remainingMs)
                            } else "Temporizador",
                            style = MaterialTheme.typography.labelLarge,
                            color = SonoraTextPrimary,
                            maxLines = 1,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenStats),
                    color = SonoraSurfacePill.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = SonoraMintAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formatListeningHuman(stats.todayMs),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = SonoraTextPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactWindow) 6.dp else 10.dp))
            }
        }
    }
}

@Composable
private fun ClassicSeekSection(
    positionMsFlow: StateFlow<Long>?,
    fallbackPositionMs: Long,
    durationMs: Long,
    displayDurationMs: Long,
    onSeekTo: (Long) -> Unit,
) {
    val positionMs = if (positionMsFlow != null) {
        val state by positionMsFlow.collectAsStateWithLifecycle()
        state
    } else {
        fallbackPositionMs
    }
    val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    Slider(
        value = progress,
        onValueChange = { onSeekTo((it * durationMs).toLong()) },
        colors = SliderDefaults.colors(
            thumbColor = SonoraMintAccent,
            activeTrackColor = SonoraMintAccent,
            inactiveTrackColor = SonoraSurfacePill,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("now_playing_slider"),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = formatDurationMs(positionMs),
            style = MaterialTheme.typography.labelMedium,
            color = SonoraTextSecondary,
        )
        Text(
            text = formatDurationMs(displayDurationMs),
            style = MaterialTheme.typography.labelMedium,
            color = SonoraTextSecondary,
        )
    }
}

@Composable
private fun NowPlayingWaveStrip(
    isPlaying: Boolean,
    lowPowerMode: Boolean,
    rgbPalette: RgbMenuPalette,
    reactiveSnapProvider: () -> AudioReactiveSnapshot,
) {
    val baseFactors = remember {
        FloatArray(32) { i ->
            val center = 15.5f
            val dist = abs(i - center) / center
            (0.28f - dist * 0.10f).coerceIn(0.14f, 0.28f)
        }
    }
    val activePrimary = if (rgbPalette.isActive) rgbPalette.primary else SonoraMintAccent
    val activeSecondary = if (rgbPalette.isActive) rgbPalette.secondary else SonoraIndigoBadge
    val activeTertiary = if (rgbPalette.isActive) rgbPalette.tertiary else SonoraMintAccent

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .padding(horizontal = 14.dp),
    ) {
        val count = 32
        val slotW = size.width / count
        val barW = (slotW * 0.56f).coerceIn(2.6.dp.toPx(), 4.8.dp.toPx())
        val minH = 5.dp.toPx()
        val maxH = (size.height - 4.dp.toPx()).coerceAtLeast(minH)
        val centerY = size.height / 2f
        val barCorner = CornerRadius(barW / 2f, barW / 2f)
        val glowExpandX = 2.dp.toPx()
        val glowExpandY = 2.5.dp.toPx()
        val glowCorner = CornerRadius((barW + glowExpandX * 2f) / 2f, (barW + glowExpandX * 2f) / 2f)
        val centerIdx = (count - 1) / 2f
        val halfSpan = count / 2f
        val snap = reactiveSnapProvider()

        for (i in 0 until count) {
            val normDist = abs(i - centerIdx) / halfSpan
            val x = i * slotW + (slotW - barW) * 0.5f

            if (isPlaying && !lowPowerMode) {
                val level = neonSpectrumBarLevel(
                    index = i,
                    normDistFromCenter = normDist,
                    snap = snap,
                    minFloor = 0.16f,
                )
                val bh = (maxH * level).coerceAtLeast(minH)
                val topY = centerY - bh * 0.5f
                val baseColor = when {
                    rgbPalette.isActive -> when (i % 3) {
                        0 -> activePrimary
                        1 -> activeSecondary
                        else -> activeTertiary
                    }
                    i % 2 == 0 -> activePrimary
                    else -> activeSecondary
                }
                val glowAlpha = (0.14f + level * 0.24f).coerceIn(0.10f, 0.38f)
                drawRoundRect(
                    color = baseColor.copy(alpha = glowAlpha),
                    topLeft = Offset(x - glowExpandX, topY - glowExpandY),
                    size = Size(barW + glowExpandX * 2f, bh + glowExpandY * 2f),
                    cornerRadius = glowCorner,
                )
                drawRoundRect(
                    color = baseColor.copy(alpha = (0.58f + level * 0.42f).coerceIn(0.58f, 1f)),
                    topLeft = Offset(x, topY),
                    size = Size(barW, bh),
                    cornerRadius = barCorner,
                )
            } else {
                val bh = (maxH * baseFactors[i]).coerceAtLeast(minH)
                val restingColor = if (rgbPalette.isActive) {
                    activePrimary.copy(alpha = 0.36f)
                } else {
                    SonoraSurfacePill.copy(alpha = 0.85f)
                }
                drawRoundRect(
                    color = restingColor,
                    topLeft = Offset(x, centerY - bh * 0.5f),
                    size = Size(barW, bh),
                    cornerRadius = barCorner,
                )
            }
        }
    }
}

