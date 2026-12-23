package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.ui.components.AlbumArtThumbnail
import com.example.ui.components.SonoraBackgroundLayer
import com.example.ui.components.SonoraBottomNavBar
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraSurfaceSheet
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import kotlinx.coroutines.launch
import kotlin.math.abs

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
    val progress = (playback.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 64.dp.toPx() }
    val dragOffset = remember { Animatable(0f) }
    var showOverflowMenu by remember { mutableStateOf(false) }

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

            Spacer(modifier = Modifier.weight(0.55f))

            // Hero Waveform Seekbar with Overlaid Centered Circular Transport Cluster
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                InteractiveWaveformSeekbar(
                    trackId = track.id,
                    progress = progress,
                    durationMs = duration,
                    onSeekTo = onSeekTo,
                    modifier = Modifier.fillMaxSize(),
                )

                // Time badges tucked beneath the waveform edges
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 4.dp, bottom = 10.dp),
                ) {
                    Text(
                        text = formatDurationMs(playback.positionMs),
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
                        .padding(end = 4.dp, bottom = 10.dp),
                ) {
                    Text(
                        text = formatDurationMs(playback.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = SonoraTextPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }

                // Overlaid 5-button circular transport cluster (matching photo #2!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Outer left: -10s rewind
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.42f),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSeekTo((playback.positionMs - 10_000L).coerceAtLeast(0L)) }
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
                            .size(56.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPrevious)
                            .testTag("wave_prev_track"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_prev_track),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }

                    // Center hero: Play / Pause
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.94f),
                        border = BorderStroke(1.5.dp, SonoraMintAccent.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .size(78.dp)
                            .shadow(16.dp, CircleShape, ambientColor = SonoraMintAccent, spotColor = SonoraMintAccent)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("wave_play_pause"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = Color.White,
                                modifier = Modifier.size(44.dp),
                            )
                        }
                    }

                    // Inner right: Next track
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onNext)
                            .testTag("wave_next_track"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.cd_next_track),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }

                    // Outer right: +10s forward
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.42f),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSeekTo((playback.positionMs + 10_000L).coerceAtMost(duration)) }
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

@Composable
private fun InteractiveWaveformSeekbar(
    trackId: String,
    progress: Float,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val barCount = 54
    val amplitudes = remember(trackId) {
        var seed = trackId.hashCode().toLong() * 1103515245L + 12345L
        List(barCount) { idx ->
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            val pseudo = ((seed ushr 33) and 0x7FFFFFFFL).toFloat() / Int.MAX_VALUE.toFloat()
            val envelope = when {
                idx < 4 || idx > barCount - 5 -> 0.25f + pseudo * 0.22f
                idx % 12 in 4..8 -> 0.65f + pseudo * 0.35f
                else -> 0.35f + pseudo * 0.52f
            }
            envelope.coerceIn(0.14f, 1.0f)
        }
    }

    val playedColor = SonoraMintAccent.copy(alpha = 0.52f)
    val unplayedColor = SonoraTextPrimary.copy(alpha = 0.72f)
    val markerColor = SonoraMintAccent

    Canvas(
        modifier = modifier
            .pointerInput(trackId, durationMs) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekTo((frac * durationMs).toLong())
                }
            }
            .pointerInput(trackId, durationMs) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekTo((frac * durationMs).toLong())
                }
            }
            .testTag("wave_seekbar"),
    ) {
        val totalW = size.width
        val totalH = size.height
        val slotW = totalW / barCount
        val barW = (slotW * 0.58f).coerceAtLeast(2.dp.toPx())
        val maxBarH = totalH * 0.88f
        val centerY = totalH / 2f
        val activeIndex = (progress * barCount).toInt()

        amplitudes.forEachIndexed { idx, amp ->
            val x = idx * slotW + (slotW - barW) / 2f
            val h = (maxBarH * amp).coerceAtLeast(6.dp.toPx())
            val y = centerY - h / 2f
            val color = when {
                idx < activeIndex -> playedColor
                idx == activeIndex -> markerColor
                else -> unplayedColor
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}
