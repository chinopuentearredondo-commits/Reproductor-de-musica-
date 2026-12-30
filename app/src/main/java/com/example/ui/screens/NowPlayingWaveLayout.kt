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
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import com.example.R
import com.example.data.AnimatedThemeStyle
import com.example.data.BackgroundConfig
import com.example.data.NavTab
import com.example.data.PlaybackUiState
import com.example.data.RepeatModeState
import com.example.data.ThumbnailStyle
import com.example.playback.AudioReactiveEngine
import com.example.playback.WaveformExtractor
import com.example.ui.components.AlbumArtThumbnail
import com.example.ui.components.AudioReactiveSnapshot
import com.example.ui.components.ReactiveThemeBackground
import com.example.ui.components.RgbMenuPalette
import com.example.ui.components.SonoraBackgroundLayer
import com.example.ui.components.SonoraBottomNavBar
import com.example.ui.components.buildRgbMenuPalette
import com.example.ui.components.formatDurationMs
import com.example.ui.components.neonSpectrumBarLevel
import com.example.ui.components.rememberAudioReactiveSnapshot
import com.example.ui.components.rememberThrottledReactiveSnapshot
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraSurfaceSheet
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin

/**
 * Organized Poweramp-inspired Now Playing layout with:
 * - Bulletproof real audio waveform (works on OPUS, OGG, MP3, M4A, FLAC, WAV via MediaCodec + live PCM fallback)
 * - Silky-smooth continuous scrolling waveform & centered vertical playhead line
 * - Audio-reactive animated theme background (Pulso Bajo, Aurora Sónica, Espectro Neón, RGB Gamer)
 * - Full-menu animated RGB accents when RGB Gamer is selected
 * - Standard swipe gesture: swipe LEFT = next track, swipe RIGHT = previous track
 * - Quick access to organized Settings sheet
 */
@Composable
fun NowPlayingWaveLayout(
    playback: PlaybackUiState,
    backgroundConfig: BackgroundConfig,
    animatedThemeStyle: AnimatedThemeStyle = AnimatedThemeStyle.BASS_PULSE,
    selectedTab: NavTab,
    lowPowerMode: Boolean = false,
    screenEdgeCornerRadius: Dp = 28.dp,
    onSelectTab: (NavTab) -> Unit,
    onClose: () -> Unit,
    onToggleStyle: () -> Unit,
    onMinimizeBubble: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenSettings: () -> Unit = onOpenThemes,
    onOpenLyrics: () -> Unit = {},
    onOpenAiTrackInsight: () -> Unit,
    onAddCurrentTrackToPlaylist: () -> Unit,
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 64.dp.toPx() }
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val dragOffset = remember { Animatable(0f) }
    val dismissOffsetY = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val effectiveThemeStyle = if (lowPowerMode) AnimatedThemeStyle.NONE else animatedThemeStyle

    // Full 60-120Hz state read strictly inside Canvas & graphicsLayer lambdas (zero full-screen recomposition!)
    val reactiveState = rememberAudioReactiveSnapshot(
        style = effectiveThemeStyle,
        isPlaying = playback.isPlaying && !lowPowerMode,
        lowPowerMode = lowPowerMode,
    )
    // Always feed live Neon Spectrum audio bands to the mirrored waveform seekbar while playing,
    // even when the background animated theme is set to NONE / Classic.
    val waveReactiveState = if (effectiveThemeStyle != AnimatedThemeStyle.NONE) {
        reactiveState
    } else {
        rememberAudioReactiveSnapshot(
            style = if (playback.isPlaying && !lowPowerMode) AnimatedThemeStyle.NEON_SPECTRUM else AnimatedThemeStyle.NONE,
            isPlaying = playback.isPlaying && !lowPowerMode,
            lowPowerMode = lowPowerMode,
        )
    }
    // Throttled ~18fps state for Compose UI chrome (RGB borders, pills, buttons)
    val uiReactiveState = rememberThrottledReactiveSnapshot(
        source = reactiveState,
        style = effectiveThemeStyle,
        isPlaying = playback.isPlaying && !lowPowerMode,
    )
    val reactiveSnap = uiReactiveState.value
    val rgb = remember(effectiveThemeStyle, reactiveSnap) {
        buildRgbMenuPalette(effectiveThemeStyle, reactiveSnap)
    }
    val accentColor = if (rgb.isActive) rgb.primary else SonoraMintAccent
    val secondaryAccent = if (rgb.isActive) rgb.secondary else SonoraIndigoBadge

    // Keep live PCM fallback engine linked to active track
    LaunchedEffect(track.id, duration) {
        AudioReactiveEngine.setActiveTrack(track.id, duration)
    }

    // Real audio waveform extracted from the file (frame-0 synchronous LRU peek + fast sequential decode)
    val cachedWaveform = remember(track.id, track.contentUri, duration, track.fileSizeBytes) {
        WaveformExtractor.peekMemoryCache(
            trackId = track.id,
            contentUri = track.contentUri,
            durationMs = duration,
            fileSizeBytes = track.fileSizeBytes,
        )
    }
    var waveformAmplitudes by remember(track.id) { mutableStateOf(cachedWaveform) }
    var isWaveformRealFile by remember(track.id) { mutableStateOf(cachedWaveform != null) }
    var waveformFailed by remember(track.id) { mutableStateOf(false) }

    LaunchedEffect(track.id, track.contentUri, duration, track.fileSizeBytes) {
        if (isWaveformRealFile && waveformAmplitudes != null) return@LaunchedEffect
        val existingReal = WaveformExtractor.peekMemoryCache(
            trackId = track.id,
            contentUri = track.contentUri,
            durationMs = duration,
            fileSizeBytes = track.fileSizeBytes,
        )
        if (existingReal != null) {
            waveformAmplitudes = existingReal
            isWaveformRealFile = true
            waveformFailed = false
            return@LaunchedEffect
        }
        val result = WaveformExtractor.extractWaveform(
            context = context,
            trackId = track.id,
            contentUri = track.contentUri,
            durationMs = duration,
            fileSizeBytes = track.fileSizeBytes,
            formatHint = track.format,
            mimeTypeHint = track.mimeType,
            onPartialResult = { partial ->
                if (!isWaveformRealFile && partial.any { it > 0.02f }) {
                    waveformAmplitudes = partial
                }
            },
        )
        if (result.isReal) {
            waveformAmplitudes = result.amplitudes
            isWaveformRealFile = true
            waveformFailed = false
        } else {
            if (result.amplitudes.any { it > 0.02f }) {
                waveformAmplitudes = result.amplitudes
            }
            waveformFailed = true
        }
    }

    // Silky-smooth frame-interpolated playback clock (avoids 500ms/1s discrete jumps)
    var isDraggingWaveform by remember(track.id) { mutableStateOf(false) }
    var anchorPosMs by remember(track.id) { mutableDoubleStateOf(playback.positionMs.toDouble()) }
    var anchorTimeNanos by remember(track.id) { mutableLongStateOf(SystemClock.elapsedRealtimeNanos()) }
    var smoothPosMs by remember(track.id) { mutableDoubleStateOf(playback.positionMs.toDouble()) }

    val latestIsPlaying by rememberUpdatedState(playback.isPlaying)
    val syncClockToPosition: (Long) -> Unit = remember(track.id, duration) {
        { targetPosMs ->
            if (!isDraggingWaveform) {
                val nowNanos = SystemClock.elapsedRealtimeNanos()
                val playingNow = latestIsPlaying
                val extrapolated = if (playingNow) {
                    (anchorPosMs + (nowNanos - anchorTimeNanos) / 1_000_000.0)
                        .coerceIn(0.0, duration.toDouble())
                } else {
                    anchorPosMs
                }
                val target = targetPosMs.toDouble().coerceIn(0.0, duration.toDouble())
                val drift = abs(target - extrapolated)
                if (!playingNow || drift >= 220.0) {
                    anchorPosMs = target
                    anchorTimeNanos = nowNanos
                    smoothPosMs = target
                } else {
                    anchorPosMs = extrapolated + (target - extrapolated) * 0.35
                    anchorTimeNanos = nowNanos
                }
            }
        }
    }

    LaunchedEffect(track.id, playback.positionMs, playback.isPlaying) {
        syncClockToPosition(positionMsFlow?.value ?: playback.positionMs)
    }

    LaunchedEffect(track.id, positionMsFlow) {
        positionMsFlow?.collectLatest { livePos ->
            syncClockToPosition(livePos)
        }
    }

    LaunchedEffect(track.id, playback.isPlaying, isDraggingWaveform, lowPowerMode, duration) {
        if (!playback.isPlaying || isDraggingWaveform) return@LaunchedEffect
        val minFrameStepNanos = if (lowPowerMode) 32_000_000L else 0L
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

    // Real-time PCM bucket recorder: guarantees real audio waves even on exotic codecs where MediaExtractor fails,
    // and persists captured fallback waveforms to disk so they never disappear after screen-off/close.
    LaunchedEffect(track.id, playback.isPlaying, isWaveformRealFile, waveformFailed) {
        if (!playback.isPlaying) return@LaunchedEffect
        val scratch = FloatArray(WaveformExtractor.DEFAULT_BUCKETS)
        var ticksSinceSave = 0
        while (latestIsPlaying) {
            AudioReactiveEngine.recordLiveBucketAtPosition(
                trackId = track.id,
                positionMs = smoothPosMs.toLong(),
                durationMs = duration,
            )
            if (!isWaveformRealFile) {
                val hasAny = AudioReactiveEngine.copyLiveWaveform(track.id, scratch)
                if (hasAny && (waveformFailed || waveformAmplitudes == null)) {
                    val copy = scratch.copyOf()
                    waveformAmplitudes = copy
                    ticksSinceSave++
                    if (ticksSinceSave >= 35) {
                        ticksSinceSave = 0
                        WaveformExtractor.saveLiveWaveformToCache(
                            context = context,
                            trackId = track.id,
                            contentUri = track.contentUri,
                            durationMs = duration,
                            fileSizeBytes = track.fileSizeBytes,
                            amplitudes = copy,
                        )
                    }
                }
            }
            delay(110L)
        }
    }

    val displaySeconds by remember(track.id) {
        derivedStateOf { (smoothPosMs.toLong().coerceIn(0L, duration)) / 1000L }
    }

    val liked = track.rating >= 4
    val disliked = track.rating == 1

    val coverBorderBrush = remember(rgb) {
        if (rgb.isActive) {
            Brush.linearGradient(listOf(rgb.primary, rgb.secondary, rgb.tertiary))
        } else {
            null
        }
    }

    val pillBorderColor = if (rgb.isActive) {
        rgb.primary.copy(alpha = (0.45f + reactiveSnap.beat * 0.35f).coerceIn(0.35f, 0.9f))
    } else {
        SonoraSurfacePillBorder.copy(alpha = 0.45f)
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
                detectTapGestures { /* absorb stray taps */ }
            },
    ) {
        SonoraBackgroundLayer(
            config = backgroundConfig,
            lowPowerMode = lowPowerMode,
            disableBlur = lowPowerMode,
        )

        // Audio-reactive animated theme overlay (Pulso Bajo / Aurora / Espectro / RGB Gamer)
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
            val waveHeight = when {
                isUltraCompact -> 82.dp
                isCompactWindow -> 104.dp
                else -> 138.dp
            }
            val playSize = if (isCompactWindow) 64.dp else 78.dp
            val skipSize = if (isCompactWindow) 48.dp else 56.dp
            val playIconSize = if (isCompactWindow) 36.dp else 44.dp
            val skipIconSize = if (isCompactWindow) 24.dp else 30.dp
            val sectionGap = if (isUltraCompact) 4.dp else if (isCompactWindow) 6.dp else 10.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Compact organized top bar: Close | Toggle Layout | Settings & Bubble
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
                        tint = if (rgb.isActive) rgb.primary else SonoraTextPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SonoraSurfacePill.copy(alpha = 0.58f),
                    border = BorderStroke(if (rgb.isActive) 1.4.dp else 1.dp, pillBorderColor),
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
                            tint = accentColor,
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
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("wave_player_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Configuración",
                            tint = secondaryAccent,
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
                            tint = accentColor,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactWindow) 2.dp else 4.dp))

            // Large Square Poweramp-style Album Cover with corner-overlaid Like/Dislike & More menu
            // Bounded via BoxWithConstraints so it never overlaps title or controls in small floating windows!
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = if (isCompactWindow) 12.dp else 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                val maxCoverSide = minOf(maxWidth, maxHeight).coerceAtLeast(108.dp)
                Box(
                    modifier = Modifier
                        .size(maxCoverSide)
                        .graphicsLayer {
                            val snap = reactiveState.value
                            val bassScale = if (effectiveThemeStyle != AnimatedThemeStyle.NONE && !snap.isSilent) {
                                1f + snap.beat * 0.024f
                            } else 1f
                            translationX = dragOffset.value * 0.48f
                            rotationZ = (dragOffset.value / 180f) * 2.0f
                            scaleX = bassScale
                            scaleY = bassScale
                        }
                        .then(
                            if (!lowPowerMode) {
                                Modifier.shadow(
                                    elevation = if (isCompactWindow) 12.dp else 20.dp,
                                    shape = RoundedCornerShape(if (isCompactWindow) 18.dp else 24.dp),
                                    ambientColor = if (rgb.isActive) rgb.primary else Color.Black,
                                    spotColor = if (rgb.isActive) rgb.secondary else SonoraIndigoBadge,
                                )
                            } else Modifier,
                        )
                        .then(
                            if (coverBorderBrush != null) {
                                Modifier.border(
                                    width = 2.5.dp,
                                    brush = coverBorderBrush,
                                    shape = RoundedCornerShape(24.dp),
                                )
                            } else Modifier,
                        )
                        .clip(RoundedCornerShape(24.dp)),
                ) {
                    // Dedicated gesture surface behind corner buttons so button taps never trigger drags
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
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
                                            scope.launch {
                                                dragOffset.snapTo(totalDx.coerceIn(-280f, 280f))
                                            }
                                        } else if (axis == 2) {
                                            scope.launch {
                                                dismissOffsetY.snapTo(totalDy.coerceAtLeast(0f))
                                            }
                                        }
                                        var pointerId = slopChange.id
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
                                                        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                                                    )
                                                    // Keep off-screen while AnimatedVisibility removes this composable to avoid jump/restart glitch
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
                            .testTag("wave_cover_swipe_area"),
                    ) {
                        AlbumArtThumbnail(
                            track = track,
                            style = ThumbnailStyle.SQUARE,
                            width = 512.dp,
                            height = 512.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp)),
                        )

                        // Subtle bottom gradient scrim so overlaid corner pills stay crisp on bright covers
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                                    ),
                                ),
                        )
                    }

                    // Bottom-left overlaid Like / Dislike pill (matches reference screenshot)
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.46f),
                        border = BorderStroke(if (rgb.isActive) 1.3.dp else 1.dp, Color.White.copy(alpha = 0.24f)),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 8.dp, bottom = 8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onSetRating(track.id, if (liked) 0 else 5) },
                                modifier = Modifier.testTag("wave_like_button"),
                            ) {
                                Icon(
                                    imageVector = if (liked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                                    contentDescription = "Me gusta",
                                    tint = if (liked) accentColor else Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(22.dp)
                                    .background(Color.White.copy(alpha = 0.28f)),
                            )
                            IconButton(
                                onClick = { onSetRating(track.id, if (disliked) 0 else 1) },
                                modifier = Modifier.testTag("wave_dislike_button"),
                            ) {
                                Icon(
                                    imageVector = if (disliked) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                                    contentDescription = "No me gusta",
                                    tint = if (disliked) secondaryAccent else Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    // Bottom-right overlaid overflow menu button
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 8.dp, bottom = 8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.46f),
                            border = BorderStroke(if (rgb.isActive) 1.3.dp else 1.dp, Color.White.copy(alpha = 0.24f)),
                        ) {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("wave_more_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Más opciones",
                                    tint = if (rgb.isActive) rgb.primary else Color.White,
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
                                text = { Text("Configuración", color = SonoraTextPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.Settings, null, tint = accentColor) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSettings()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Letra sincronizada", color = SonoraTextPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.Lyrics, null, tint = accentColor) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenLyrics()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Temas animados y fondos", color = SonoraTextPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.Palette, null, tint = secondaryAccent) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenThemes()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Cambiar a vista clásica", color = SonoraTextPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.ViewAgenda, null, tint = accentColor) },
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
                                text = { Text("Analizar con IA", color = SonoraTextPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null, tint = secondaryAccent) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenAiTrackInsight()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Burbuja flotante", color = SonoraTextPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.BubbleChart, null, tint = accentColor) },
                                onClick = {
                                    showOverflowMenu = false
                                    onMinimizeBubble()
                                },
                            )
                        }
                    }

                    // Horizontal swipe skip indicator overlay
                    val indicatorAlpha = (abs(dragOffset.value) / swipeThresholdPx).coerceIn(0f, 1f)
                    if (dragOffset.value < -12f) {
                        Surface(
                            shape = CircleShape,
                            color = SonoraSurfacePill.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 12.dp)
                                .alpha(indicatorAlpha),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Siguiente",
                                tint = accentColor,
                                modifier = Modifier.padding(10.dp).size(26.dp),
                            )
                        }
                    } else if (dragOffset.value > 12f) {
                        Surface(
                            shape = CircleShape,
                            color = SonoraSurfacePill.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 12.dp)
                                .alpha(indicatorAlpha),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Anterior",
                                tint = accentColor,
                                modifier = Modifier.padding(10.dp).size(26.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(sectionGap))

            // Track title & artist/album with automatic marquee scrolling animation when too long
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.44f),
                    border = if (rgb.isActive) BorderStroke(1.dp, rgb.primary.copy(alpha = 0.55f)) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    key(track.id) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = SonoraTextPrimary,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    initialDelayMillis = 1200,
                                    repeatDelayMillis = 1800,
                                    velocity = 36.dp,
                                )
                                .testTag("wave_track_title"),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.36f),
                    border = if (rgb.isActive) BorderStroke(1.dp, rgb.secondary.copy(alpha = 0.45f)) else null,
                ) {
                    key(track.id) {
                        Text(
                            text = "${track.artist} — ${track.album}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (rgb.isActive) rgb.secondary.copy(alpha = 0.92f) else SonoraTextSecondary,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 4.dp)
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

            Spacer(modifier = Modifier.height(sectionGap))

            // Row 2: [EQ] [Sleep Timer]   ----   [Repeat] [Shuffle]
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
                        accentColor = accentColor,
                        secondaryAccent = secondaryAccent,
                        rgbActive = rgb.isActive,
                        onClick = onOpenEqualizer,
                        contentDescription = "Ecualizador",
                        testTag = "wave_eq_button",
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = if (rgb.isActive) rgb.primary else SonoraTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    CompactActionPill(
                        active = playback.sleepTimer.isActive,
                        accentColor = accentColor,
                        secondaryAccent = secondaryAccent,
                        rgbActive = rgb.isActive,
                        onClick = onOpenSleepTimer,
                        contentDescription = "Temporizador para dormir",
                        testTag = "wave_sleep_button",
                    ) {
                        Icon(
                            imageVector = if (playback.sleepTimer.isActive) Icons.Outlined.Bedtime else Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = if (playback.sleepTimer.isActive || rgb.isActive) accentColor else SonoraTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    CompactActionPill(
                        active = false,
                        accentColor = accentColor,
                        secondaryAccent = secondaryAccent,
                        rgbActive = rgb.isActive,
                        onClick = onOpenLyrics,
                        contentDescription = "Letra sincronizada",
                        testTag = "wave_lyrics_button",
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lyrics,
                            contentDescription = null,
                            tint = if (rgb.isActive) rgb.secondary else SonoraTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactActionPill(
                        active = playback.repeatMode != RepeatModeState.OFF,
                        accentColor = accentColor,
                        secondaryAccent = secondaryAccent,
                        rgbActive = rgb.isActive,
                        onClick = onCycleRepeat,
                        contentDescription = stringResource(R.string.cd_repeat),
                        testTag = "wave_repeat_button",
                    ) {
                        Icon(
                            imageVector = if (playback.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = if (playback.repeatMode != RepeatModeState.OFF || rgb.isActive) secondaryAccent else SonoraTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    CompactActionPill(
                        active = playback.shuffleEnabled,
                        accentColor = accentColor,
                        secondaryAccent = secondaryAccent,
                        rgbActive = rgb.isActive,
                        onClick = onToggleShuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        testTag = "wave_shuffle_button",
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = if (playback.shuffleEnabled || rgb.isActive) accentColor else SonoraTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(sectionGap))

            // Poweramp-style tall scrolling waveform seekbar with 5 overlaid circular controls.
            // Horizontal drag scrubbing works ANYWHERE across the entire box (even starting over buttons),
            // while quick taps trigger each circular button or jump-seek on open waveform space.
            val waveBarPitchPx = with(density) { 5.4.dp.toPx() }
            val waveBucketCount = waveformAmplitudes?.size ?: WaveformExtractor.DEFAULT_BUCKETS
            val totalWaveWidthPx = (waveBucketCount * waveBarPitchPx).coerceAtLeast(1f)
            val latestSmoothPos by rememberUpdatedState(smoothPosMs)
            val latestOnSeekTo by rememberUpdatedState(onSeekTo)
            val controlsAlpha by animateFloatAsState(
                targetValue = if (isDraggingWaveform) 0f else 1f,
                animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
                label = "wave_controls_alpha",
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(waveHeight)
                    .padding(horizontal = 6.dp)
                    .pointerInput(track.id, duration, totalWaveWidthPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var dragPosMs = latestSmoothPos
                            val startChange = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                change.consume()
                                isDraggingWaveform = true
                            }
                            if (startChange != null) {
                                try {
                                    val initialDeltaMs = (-startChange.positionChange().x / totalWaveWidthPx) * duration
                                    dragPosMs = (dragPosMs + initialDeltaMs).coerceIn(0.0, duration.toDouble())
                                    smoothPosMs = dragPosMs
                                    horizontalDrag(startChange.id) { change ->
                                        val dx = change.positionChange().x
                                        change.consume()
                                        val deltaMs = (-dx / totalWaveWidthPx) * duration
                                        dragPosMs = (dragPosMs + deltaMs).coerceIn(0.0, duration.toDouble())
                                        smoothPosMs = dragPosMs
                                    }
                                    val clamped = dragPosMs.toLong().coerceIn(0L, duration)
                                    val nowNanos = SystemClock.elapsedRealtimeNanos()
                                    anchorPosMs = clamped.toDouble()
                                    anchorTimeNanos = nowNanos
                                    smoothPosMs = clamped.toDouble()
                                    latestOnSeekTo(clamped)
                                } finally {
                                    isDraggingWaveform = false
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                InteractiveWaveformSeekbar(
                    trackId = track.id,
                    amplitudes = waveformAmplitudes,
                    smoothPosMsProvider = { smoothPosMs },
                    reactiveSnapProvider = { waveReactiveState.value },
                    rgbPalette = rgb,
                    isPlaying = playback.isPlaying,
                    lowPowerMode = lowPowerMode,
                    durationMs = duration,
                    isDragging = isDraggingWaveform,
                    onCommitSeek = { targetMs ->
                        val clamped = targetMs.coerceIn(0L, duration)
                        val nowNanos = SystemClock.elapsedRealtimeNanos()
                        anchorPosMs = clamped.toDouble()
                        anchorTimeNanos = nowNanos
                        smoothPosMs = clamped.toDouble()
                        isDraggingWaveform = false
                        onSeekTo(clamped)
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // Overlaid 5-button circular transport cluster (fades invisible while scrubbing so waveform is unobstructed)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer { alpha = controlsAlpha },
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.42f),
                        border = BorderStroke(
                            1.dp,
                            if (rgb.isActive) rgb.tertiary.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f),
                        ),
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
                                tint = if (rgb.isActive) rgb.tertiary.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.92f),
                        border = BorderStroke(
                            if (rgb.isActive) 1.5.dp else 1.dp,
                            if (rgb.isActive) rgb.secondary else Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier
                            .size(skipSize)
                            .then(
                                if (!lowPowerMode) {
                                    Modifier.shadow(10.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                                } else Modifier,
                            )
                            .clip(CircleShape)
                            .clickable(onClick = onPrevious)
                            .testTag("wave_prev_track"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_prev_track),
                                tint = Color.White,
                                modifier = Modifier.size(skipIconSize),
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.96f),
                        border = BorderStroke(
                            width = if (rgb.isActive) 2.5.dp else 1.5.dp,
                            color = if (rgb.isActive) rgb.primary else Color.White.copy(alpha = 0.22f),
                        ),
                        modifier = Modifier
                            .size(playSize)
                            .graphicsLayer {
                                val snap = reactiveState.value
                                val playScale = if (effectiveThemeStyle != AnimatedThemeStyle.NONE && !snap.isSilent) {
                                    1f + snap.beat * 0.065f
                                } else 1f
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .then(
                                if (!lowPowerMode) {
                                    Modifier.shadow(
                                        elevation = 18.dp,
                                        shape = CircleShape,
                                        ambientColor = if (rgb.isActive) accentColor else Color.Black,
                                        spotColor = if (rgb.isActive) secondaryAccent else Color.Black,
                                    )
                                } else Modifier,
                            )
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("wave_play_pause"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = if (rgb.isActive) rgb.primary else Color.White,
                                modifier = Modifier.size(playIconSize),
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.92f),
                        border = BorderStroke(
                            if (rgb.isActive) 1.5.dp else 1.dp,
                            if (rgb.isActive) rgb.tertiary else Color.White.copy(alpha = 0.16f),
                        ),
                        modifier = Modifier
                            .size(skipSize)
                            .then(
                                if (!lowPowerMode) {
                                    Modifier.shadow(10.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                                } else Modifier,
                            )
                            .clip(CircleShape)
                            .clickable(onClick = onNext)
                            .testTag("wave_next_track"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.cd_next_track),
                                tint = Color.White,
                                modifier = Modifier.size(skipIconSize),
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.42f),
                        border = BorderStroke(
                            1.dp,
                            if (rgb.isActive) rgb.secondary.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f),
                        ),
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
                                tint = if (rgb.isActive) rgb.secondary.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    border = if (rgb.isActive) BorderStroke(1.dp, rgb.primary.copy(alpha = 0.5f)) else null,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 2.dp),
                ) {
                    Text(
                        text = formatDurationMs(displaySeconds * 1000L),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (rgb.isActive) rgb.primary else SonoraTextPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    border = if (rgb.isActive) BorderStroke(1.dp, rgb.secondary.copy(alpha = 0.5f)) else null,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 2.dp),
                ) {
                    Text(
                        text = formatDurationMs(playback.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (rgb.isActive) rgb.secondary else SonoraTextPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }

            if (!isUltraCompact) {
                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, pillBorderColor),
                ) {
                    val yr = if (track.year > 0) " • ${track.year}" else ""
                    val badgeTag = if (effectiveThemeStyle == AnimatedThemeStyle.RGB_FULL) " • RGB" else ""
                    Text(
                        text = "${track.format.uppercase()}$yr • ${formatDurationMs(track.durationMs)}$badgeTag",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (rgb.isActive) rgb.primary else SonoraTextPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactWindow) 4.dp else 6.dp))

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
}

@Composable
private fun CompactActionPill(
    active: Boolean,
    accentColor: Color,
    secondaryAccent: Color,
    rgbActive: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) secondaryAccent.copy(alpha = 0.30f) else SonoraSurfacePill.copy(alpha = 0.54f),
        border = BorderStroke(
            if (active || rgbActive) 1.3.dp else 1.dp,
            when {
                active -> accentColor.copy(alpha = 0.85f)
                rgbActive -> secondaryAccent.copy(alpha = 0.55f)
                else -> SonoraSurfacePillBorder.copy(alpha = 0.45f)
            },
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
 * (via WaveformExtractor + live AudioReactiveEngine PCM fallback so OPUS and every codec ALWAYS show waves).
 * Smoothly glides pixel-by-pixel with a crisp centered vertical hairline playhead line.
 */
@Composable
private fun InteractiveWaveformSeekbar(
    trackId: String,
    amplitudes: FloatArray?,
    smoothPosMsProvider: () -> Double,
    reactiveSnapProvider: () -> AudioReactiveSnapshot,
    rgbPalette: RgbMenuPalette,
    isPlaying: Boolean,
    lowPowerMode: Boolean,
    durationMs: Long,
    isDragging: Boolean,
    onCommitSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val barPitchPx = with(density) { 5.4.dp.toPx() }
    val barWidthPx = with(density) { 3.2.dp.toPx() }
    val glowBarWidthPx = with(density) { 6.2.dp.toPx() }
    val glowBarExtraHPx = with(density) { 4.dp.toPx() }
    val edgeFadePx = with(density) { 26.dp.toPx() }
    val minBarHeightPx = with(density) { 7.dp.toPx() }
    val playheadWidthPx = with(density) { 1.8.dp.toPx() }
    val playheadHaloWidthPx = with(density) { 4.2.dp.toPx() }

    val bucketCount = amplitudes?.size ?: WaveformExtractor.DEFAULT_BUCKETS
    val totalWaveWidthPx = (bucketCount * barPitchPx).coerceAtLeast(1f)

    val reveal by animateFloatAsState(
        targetValue = if (amplitudes != null) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "waveform_reveal",
    )

    val latestPosProvider by rememberUpdatedState(smoothPosMsProvider)
    val latestReactiveProvider by rememberUpdatedState(reactiveSnapProvider)
    val latestOnCommitSeek by rememberUpdatedState(onCommitSeek)

    val corner = remember(barWidthPx) { CornerRadius(barWidthPx / 2f, barWidthPx / 2f) }
    val glowCorner = remember(glowBarWidthPx) { CornerRadius(glowBarWidthPx / 2f, glowBarWidthPx / 2f) }
    val hasPopulatedWave = remember(amplitudes) { amplitudes != null && amplitudes.any { it > 0.01f } }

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
            .testTag("wave_seekbar"),
    ) {
        val totalW = size.width
        val totalH = size.height
        val centerX = totalW / 2f
        val centerY = totalH / 2f
        val maxBarH = totalH * 0.92f
        val halfW = (totalW * 0.5f).coerceAtLeast(1f)

        val currentMs = latestPosProvider()
        val snap = latestReactiveProvider()
        val smoothProgress = (currentMs / durationMs.coerceAtLeast(1L).toDouble())
            .coerceIn(0.0, 1.0)
            .toFloat()

        val themeAccent = SonoraMintAccent
        val themeSecondary = SonoraIndigoBadge
        val playedColor = if (rgbPalette.isActive) {
            rgbPalette.secondary.copy(alpha = 0.36f)
        } else {
            themeSecondary.copy(alpha = 0.34f)
        }
        val unplayedColor = if (rgbPalette.isActive) {
            rgbPalette.primary.copy(alpha = 0.94f)
        } else {
            themeAccent.copy(alpha = 0.92f)
        }
        val playheadColor = when {
            isDragging -> if (rgbPalette.isActive) rgbPalette.tertiary else themeAccent
            rgbPalette.isActive -> rgbPalette.primary
            else -> SonoraTextPrimary.copy(alpha = 0.94f)
        }
        val playheadHaloColor = Color.Black.copy(alpha = 0.38f)

        val wave = amplitudes
        val liveActive = isPlaying && !lowPowerMode && !snap.isSilent

        if (!hasPopulatedWave || wave == null) {
            // Instant live Neon Spectrum mirrored bars while file envelope loads (never blank dots!)
            val n = 220
            val scrollOffsetPx = smoothProgress * totalWaveWidthPx
            val firstFrac = (scrollOffsetPx - centerX - barWidthPx) / totalWaveWidthPx
            val lastFrac = (scrollOffsetPx + (totalW - centerX) + barWidthPx) / totalWaveWidthPx
            val firstIdx = floor(firstFrac * n).toInt().coerceIn(0, n - 1)
            val lastIdx = ceil(lastFrac * n).toInt().coerceIn(0, n - 1)

            fun drawLiveSpectrumBars(baseColor: Color, useRgbSweep: Boolean, withGlow: Boolean) {
                for (idx in firstIdx..lastIdx) {
                    val barCenterFrac = (idx + 0.5f) / n
                    val barCenterX = centerX + (barCenterFrac - smoothProgress) * totalWaveWidthPx
                    val leftEdgeFactor = (barCenterX / edgeFadePx).coerceIn(0f, 1f)
                    val rightEdgeFactor = ((totalW - barCenterX) / edgeFadePx).coerceIn(0f, 1f)
                    val edgeAlpha = leftEdgeFactor.coerceAtMost(rightEdgeFactor)
                    if (edgeAlpha <= 0.01f) continue

                    val distCenter = (abs(barCenterX - centerX) / halfW).coerceIn(0f, 1f)
                    val specAmp = if (liveActive) {
                        neonSpectrumBarLevel(idx, distCenter, snap, minFloor = 0.14f)
                    } else {
                        0.16f + 0.06f * sin(idx * 0.65f)
                    }
                    val barH = (maxBarH * specAmp).coerceAtLeast(minBarHeightPx)
                    val barColor = if (useRgbSweep) {
                        val barHue = (snap.hueDeg + idx * 5.5f) % 360f
                        Color.hsv(
                            hue = barHue,
                            saturation = if (snap.isSilent) 0.55f else 0.88f,
                            value = if (snap.isSilent) 0.72f else 0.96f,
                            alpha = baseColor.alpha * edgeAlpha,
                        )
                    } else if (edgeAlpha < 0.99f) {
                        baseColor.copy(alpha = baseColor.alpha * edgeAlpha)
                    } else {
                        baseColor
                    }
                    if (withGlow && !lowPowerMode) {
                        val glowH = (barH + glowBarExtraHPx).coerceAtMost(totalH)
                        drawRoundRect(
                            color = barColor.copy(alpha = barColor.alpha * 0.24f),
                            topLeft = Offset(barCenterX - glowBarWidthPx / 2f, centerY - glowH / 2f),
                            size = Size(glowBarWidthPx, glowH),
                            cornerRadius = glowCorner,
                        )
                    }
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(barCenterX - barWidthPx / 2f, centerY - barH / 2f),
                        size = Size(barWidthPx, barH),
                        cornerRadius = corner,
                    )
                }
            }
            clipRect(left = 0f, top = 0f, right = centerX, bottom = totalH) {
                drawLiveSpectrumBars(playedColor, useRgbSweep = rgbPalette.isActive, withGlow = false)
            }
            clipRect(left = centerX, top = 0f, right = totalW, bottom = totalH) {
                drawLiveSpectrumBars(unplayedColor, useRgbSweep = rgbPalette.isActive, withGlow = true)
            }
        } else {
            val n = wave.size
            val scrollOffsetPx = smoothProgress * totalWaveWidthPx

            val firstFrac = (scrollOffsetPx - centerX - barWidthPx) / totalWaveWidthPx
            val lastFrac = (scrollOffsetPx + (totalW - centerX) + barWidthPx) / totalWaveWidthPx
            val firstIdx = floor(firstFrac * n).toInt().coerceIn(0, n - 1)
            val lastIdx = ceil(lastFrac * n).toInt().coerceIn(0, n - 1)

            fun drawVisibleBars(baseColor: Color, useRgbSweep: Boolean, withGlow: Boolean) {
                for (idx in firstIdx..lastIdx) {
                    val barCenterFrac = (idx + 0.5f) / n
                    val barCenterX = centerX + (barCenterFrac - smoothProgress) * totalWaveWidthPx
                    val leftEdgeFactor = (barCenterX / edgeFadePx).coerceIn(0f, 1f)
                    val rightEdgeFactor = ((totalW - barCenterX) / edgeFadePx).coerceIn(0f, 1f)
                    val edgeAlpha = leftEdgeFactor.coerceAtMost(rightEdgeFactor)
                    if (edgeAlpha <= 0.01f) continue

                    val distCenter = (abs(barCenterX - centerX) / halfW).coerceIn(0f, 1f)
                    val rawAmp = wave[idx].coerceIn(0f, 1f)
                    val baseAmp = if (rawAmp <= 0.01f) 0.14f else rawAmp.coerceAtLeast(0.14f)

                    // Fuse continuous song envelope with live multi-band Neon Spectrum energy so every bar
                    // rides the exact beat without dead gaps or dots.
                    val effAmp = if (liveActive && !isDragging) {
                        val specAmp = neonSpectrumBarLevel(idx, distCenter, snap, minFloor = 0.14f)
                        val pulseWeight = (0.58f - distCenter * 0.22f).coerceIn(0.32f, 0.58f)
                        val fused = baseAmp * (1f - pulseWeight) + (baseAmp * 0.42f + specAmp * 0.85f) * pulseWeight
                        (fused * reveal * (1f + snap.beat * 0.14f)).coerceIn(0.14f, 1f)
                    } else {
                        (baseAmp * reveal).coerceIn(0.14f, 1f)
                    }

                    val barH = (maxBarH * effAmp).coerceAtLeast(minBarHeightPx)
                    val barColor = if (useRgbSweep) {
                        val barHue = (snap.hueDeg + idx * 5.5f) % 360f
                        Color.hsv(
                            hue = barHue,
                            saturation = if (snap.isSilent) 0.55f else 0.88f,
                            value = if (snap.isSilent) 0.72f else 0.96f,
                            alpha = baseColor.alpha * edgeAlpha,
                        )
                    } else if (edgeAlpha < 0.99f) {
                        baseColor.copy(alpha = baseColor.alpha * edgeAlpha)
                    } else {
                        baseColor
                    }

                    if (withGlow && !lowPowerMode) {
                        val glowH = (barH + glowBarExtraHPx).coerceAtMost(totalH)
                        val glowAlpha = if (liveActive) 0.24f + snap.beat * 0.12f else 0.16f
                        drawRoundRect(
                            color = barColor.copy(alpha = (barColor.alpha * glowAlpha).coerceIn(0f, 0.5f)),
                            topLeft = Offset(barCenterX - glowBarWidthPx / 2f, centerY - glowH / 2f),
                            size = Size(glowBarWidthPx, glowH),
                            cornerRadius = glowCorner,
                        )
                    }
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(barCenterX - barWidthPx / 2f, centerY - barH / 2f),
                        size = Size(barWidthPx, barH),
                        cornerRadius = corner,
                    )
                }
            }

            clipRect(left = 0f, top = 0f, right = centerX, bottom = totalH) {
                drawVisibleBars(playedColor, useRgbSweep = rgbPalette.isActive, withGlow = false)
            }
            clipRect(left = centerX, top = 0f, right = totalW, bottom = totalH) {
                drawVisibleBars(unplayedColor, useRgbSweep = rgbPalette.isActive, withGlow = true)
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
            strokeWidth = playheadWidthPx + (if (rgbPalette.isActive) snap.beat * 1.2.dp.toPx() else 0f),
            cap = StrokeCap.Round,
        )
    }
}
