package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlinx.coroutines.flow.distinctUntilChanged
import com.example.data.AudioTrack
import com.example.data.ListDisplayOptions
import com.example.data.ThumbnailStyle
import com.example.data.TrackListLayoutMode
import com.example.ui.theme.SonoraDivider
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfaceCardActive
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import kotlinx.coroutines.delay

/**
 * Reusable track list supporting two-finger pinch gestures (like Poweramp videos 2 & 3):
 *   - Pinch OUT (spread fingers) -> bigger covers: COMPACT -> NORMAL -> GRID_3 -> GRID_2
 *   - Pinch IN  (pinch fingers)  -> denser list:   GRID_2 -> GRID_3 -> NORMAL -> COMPACT
 *
 * Single-finger scrolling and row clicks are NEVER intercepted or delayed.
 */
@Composable
fun PinchableTrackList(
    tracks: List<AudioTrack>,
    currentTrackId: String?,
    isPlaying: Boolean,
    displayOptions: ListDisplayOptions,
    onChangeLayoutMode: (TrackListLayoutMode) -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier,
    isSelectionMode: Boolean = false,
    selectedTrackIds: Set<String> = emptySet(),
    showRankNumbers: Boolean = false,
    showPlayCount: Boolean = false,
    onRemoveClick: ((AudioTrack) -> Unit)? = null,
    preloadCount: Int = 10,
    contentPadding: PaddingValues = PaddingValues(top = 4.dp, bottom = 150.dp),
) {
    val context = LocalContext.current
    val mode = displayOptions.listLayoutMode
    val latestMode by rememberUpdatedState(mode)
    val latestOnChange by rememberUpdatedState(onChangeLayoutMode)

    var badgeText by remember { mutableStateOf<String?>(null) }
    var badgeNonce by remember { mutableStateOf(0) }
    var lastZoomIn by remember { mutableStateOf(true) }

    LaunchedEffect(badgeNonce) {
        if (badgeNonce > 0) {
            delay(1_250L)
            badgeText = null
        }
    }

    val listState = rememberLazyListState()
    TrackScrollObserver(listState)
    var initialScrollDoneForId by remember { mutableStateOf<String?>(null) }

    // Scroll to the active track automatically when opening the list and whenever the track changes
    LaunchedEffect(currentTrackId, tracks.size, mode) {
        val targetId = currentTrackId ?: return@LaunchedEffect
        if (tracks.isEmpty()) return@LaunchedEffect
        val trackIdx = tracks.indexOfFirst { it.id == targetId }
        if (trackIdx < 0) return@LaunchedEffect
        val rowIdx = when (mode) {
            TrackListLayoutMode.GRID_2 -> trackIdx / 2
            TrackListLayoutMode.GRID_3 -> trackIdx / 3
            else -> trackIdx
        }
        val alreadyVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == rowIdx }
        if (initialScrollDoneForId == null) {
            initialScrollDoneForId = targetId
            if (!alreadyVisible) {
                runCatching { listState.scrollToItem(rowIdx) }
            }
        } else if (initialScrollDoneForId != targetId) {
            initialScrollDoneForId = targetId
            if (!alreadyVisible) {
                runCatching { listState.animateScrollToItem(rowIdx) }
            }
        }
    }

    // Proactive cover art prefetching ahead of the viewport (configurable count, default 10)
    LaunchedEffect(tracks, mode, preloadCount) {
        if (preloadCount <= 0 || tracks.isEmpty()) return@LaunchedEffect
        val imageLoader = Coil.imageLoader(context)
        val bucketPx = when (mode) {
            TrackListLayoutMode.GRID_2, TrackListLayoutMode.GRID_3 -> 360
            TrackListLayoutMode.NORMAL -> 160
            TrackListLayoutMode.COMPACT -> return@LaunchedEffect
        }
        val cols = when (mode) {
            TrackListLayoutMode.GRID_2 -> 2
            TrackListLayoutMode.GRID_3 -> 3
            else -> 1
        }
        snapshotFlow {
            val info = listState.layoutInfo.visibleItemsInfo
            val firstRow = info.firstOrNull()?.index ?: 0
            val lastRow = info.lastOrNull()?.index ?: 0
            firstRow to lastRow
        }
            .distinctUntilChanged()
            .collect { (firstRow, lastRow) ->
                val startTrack = ((firstRow * cols) - 3).coerceAtLeast(0)
                val endTrack = (((lastRow + 1) * cols) + preloadCount).coerceAtMost(tracks.lastIndex)
                for (i in startTrack..endTrack) {
                    val t = tracks[i]
                    val req = ImageRequest.Builder(context)
                        .data(TrackArtModel(t.id, t.contentUri, t.albumArtUri))
                        .size(bucketPx, bucketPx)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .crossfade(false)
                        .build()
                    imageLoader.enqueue(req)
                }
            }
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                awaitEachGesture {
                    var accumulatedZoom = 1f
                    var cooldownActive = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 0) {
                            break
                        }
                        if (pressedCount >= 2) {
                            val zoomFactor = event.calculateZoom()
                            if (zoomFactor.isFinite() && zoomFactor > 0f && !cooldownActive) {
                                accumulatedZoom *= zoomFactor
                                event.changes.forEach { it.consume() }
                                when {
                                    accumulatedZoom >= 1.24f -> {
                                        val next = latestMode.step(zoomIn = true)
                                        if (next != latestMode) {
                                            lastZoomIn = true
                                            latestOnChange(next)
                                            badgeText = next.displayName
                                            badgeNonce++
                                        }
                                        accumulatedZoom = 1f
                                        cooldownActive = true
                                    }
                                    accumulatedZoom <= 0.80f -> {
                                        val next = latestMode.step(zoomIn = false)
                                        if (next != latestMode) {
                                            lastZoomIn = false
                                            latestOnChange(next)
                                            badgeText = next.displayName
                                            badgeNonce++
                                        }
                                        accumulatedZoom = 1f
                                        cooldownActive = true
                                    }
                                }
                            } else if (cooldownActive) {
                                event.changes.forEach { it.consume() }
                            }
                        } else {
                            // Reset cooldown once fingers lift back to <= 1 so another pinch triggers cleanly
                            accumulatedZoom = 1f
                            cooldownActive = false
                        }
                    }
                }
            }
            .testTag("pinchable_track_list"),
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                val enterScale = if (lastZoomIn) 0.93f else 1.05f
                val exitScale = if (lastZoomIn) 1.05f else 0.93f
                (fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = enterScale, animationSpec = tween(210, easing = FastOutSlowInEasing))) togetherWith
                    (fadeOut(tween(120, easing = FastOutSlowInEasing)) +
                        scaleOut(targetScale = exitScale, animationSpec = tween(140, easing = FastOutSlowInEasing)))
            },
            label = "list_layout_mode_transition",
        ) { targetMode ->
            val chunkedTracks = remember(tracks, targetMode) {
                when (targetMode) {
                    TrackListLayoutMode.GRID_2 -> tracks.chunked(2)
                    TrackListLayoutMode.GRID_3 -> tracks.chunked(3)
                    else -> emptyList()
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
            ) {
                when (targetMode) {
                    TrackListLayoutMode.GRID_2 -> {
                        items(
                            count = chunkedTracks.size,
                            key = { rowIdx -> "g2_${chunkedTracks[rowIdx].first().id}" },
                            contentType = { "grid2_row" },
                        ) { rowIdx ->
                            val rowItems = chunkedTracks[rowIdx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                            rowItems.forEach { track ->
                                TrackGridCard(
                                    track = track,
                                    isCurrent = currentTrackId == track.id,
                                    isPlaying = isPlaying && currentTrackId == track.id,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = track.id in selectedTrackIds,
                                    compact = false,
                                    showFormatBadge = displayOptions.showFormatBadge,
                                    onClick = { onTrackClick(track) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowItems.size < 2) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                TrackListLayoutMode.GRID_3 -> {
                    items(
                        count = chunkedTracks.size,
                        key = { rowIdx -> "g3_${chunkedTracks[rowIdx].first().id}" },
                        contentType = { "grid3_row" },
                    ) { rowIdx ->
                        val rowItems = chunkedTracks[rowIdx]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { track ->
                                TrackGridCard(
                                    track = track,
                                    isCurrent = currentTrackId == track.id,
                                    isPlaying = isPlaying && currentTrackId == track.id,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = track.id in selectedTrackIds,
                                    compact = true,
                                    showFormatBadge = displayOptions.showFormatBadge,
                                    onClick = { onTrackClick(track) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                TrackListLayoutMode.NORMAL -> {
                    items(
                        count = tracks.size,
                        key = { idx -> tracks[idx].id },
                        contentType = { "song_row" },
                    ) { index ->
                        val track = tracks[index]
                        SongListRow(
                            track = track,
                            isCurrent = currentTrackId == track.id,
                            isPlaying = isPlaying && currentTrackId == track.id,
                            displayOptions = displayOptions,
                            isSelectionMode = isSelectionMode,
                            isSelected = track.id in selectedTrackIds,
                            rankNumber = if (showRankNumbers) index + 1 else null,
                            showPlayCount = showPlayCount,
                            onRemoveClick = onRemoveClick?.let { cb -> { cb(track) } },
                            onClick = { onTrackClick(track) },
                        )
                    }
                }

                TrackListLayoutMode.COMPACT -> {
                    items(
                        count = tracks.size,
                        key = { idx -> "cmp_${tracks[idx].id}" },
                        contentType = { "compact_song_row" },
                    ) { index ->
                        val track = tracks[index]
                        CompactTextSongRow(
                            track = track,
                            isCurrent = currentTrackId == track.id,
                            isPlaying = isPlaying && currentTrackId == track.id,
                            showFormatBadge = displayOptions.showFormatBadge,
                            isSelectionMode = isSelectionMode,
                            isSelected = track.id in selectedTrackIds,
                            rankNumber = if (showRankNumbers) index + 1 else null,
                            onRemoveClick = onRemoveClick?.let { cb -> { cb(track) } },
                            onClick = { onTrackClick(track) },
                        )
                    }
                }
            }
        }
        }

        // Transient pill feedback showing active view mode on pinch
        AnimatedVisibility(
            visible = badgeText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp),
        ) {
            val icon = when (mode) {
                TrackListLayoutMode.GRID_2, TrackListLayoutMode.GRID_3 -> Icons.Rounded.GridView
                TrackListLayoutMode.NORMAL -> Icons.Rounded.ViewAgenda
                TrackListLayoutMode.COMPACT -> Icons.Rounded.ViewList
            }
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.84f),
                border = BorderStroke(1.dp, SonoraMintAccent.copy(alpha = 0.65f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = SonoraMintAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = badgeText ?: mode.displayName,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = SonoraTextPrimary,
                    )
                }
            }
        }
    }
}

private val GridScrimBrush = Brush.verticalGradient(
    listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
)
private val GridFormatBadgeShape = RoundedCornerShape(6.dp)
private val GridCompactCardShape = RoundedCornerShape(14.dp)
private val GridNormalCardShape = RoundedCornerShape(18.dp)
private val GridCompactTopClip = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
private val GridNormalTopClip = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)

@Composable
private fun TrackGridCard(
    track: AudioTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    compact: Boolean,
    showFormatBadge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = if (compact) GridCompactCardShape else GridNormalCardShape
    val topClip = if (compact) GridCompactTopClip else GridNormalTopClip
    val borderColor = SonoraSurfacePillBorder
    val accentColor = SonoraMintAccent
    val cardBg = SonoraSurfaceCard
    val isPureBlackOled = cardBg == Color.Black
    val cardBorder = remember(isSelected, isCurrent, borderColor, accentColor, isPureBlackOled) {
        when {
            isSelected -> BorderStroke(1.5.dp, accentColor)
            isCurrent -> BorderStroke(1.2.dp, accentColor.copy(alpha = 0.7f))
            else -> BorderStroke(
                if (isPureBlackOled) 0.9.dp else 0.6.dp,
                borderColor.copy(alpha = if (isPureBlackOled) 0.55f else 0.25f),
            )
        }
    }
    Surface(
        shape = cardShape,
        color = when {
            isSelected -> accentColor.copy(alpha = 0.16f)
            isCurrent -> SonoraSurfaceCardActive
            isPureBlackOled -> Color.Black
            else -> cardBg.copy(alpha = 0.65f)
        },
        border = cardBorder,
        modifier = modifier
            .clip(cardShape)
            .clickable(onClick = onClick)
            .testTag("track_grid_card_${track.id}"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(topClip),
            ) {
                AlbumArtThumbnail(
                    track = track,
                    style = ThumbnailStyle.SQUARE,
                    width = if (compact) 140.dp else 220.dp,
                    height = if (compact) 140.dp else 220.dp,
                    modifier = Modifier.fillMaxSize(),
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .align(Alignment.BottomCenter)
                        .background(GridScrimBrush),
                )

                if (showFormatBadge && !compact) {
                    val badgeLabel = remember(track.durationMs, track.format) {
                        "${formatDurationMs(track.durationMs)} • ${track.format.uppercase()}"
                    }
                    Surface(
                        shape = GridFormatBadgeShape,
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp),
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = SonoraTextPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                if (isSelectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "Seleccionada" else "Sin seleccionar",
                        tint = if (isSelected) SonoraMintAccent else Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(22.dp),
                    )
                } else if (isPlaying) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp),
                    ) {
                        Box(modifier = Modifier.padding(5.dp)) {
                            AnimatedMiniEqualizer(isPlaying = true)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 6.dp else 8.dp),
            ) {
                Text(
                    text = track.title,
                    style = if (compact) {
                        MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    } else {
                        MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    },
                    color = if (isCurrent) SonoraMintAccent else SonoraTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = SonoraTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactTextSongRow(
    track: AudioTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    showFormatBadge: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    rankNumber: Int?,
    onRemoveClick: (() -> Unit)?,
    onClick: () -> Unit,
) {
    val bgColor = when {
        isSelected -> SonoraMintAccent.copy(alpha = 0.14f)
        isCurrent -> SonoraSurfaceCardActive.copy(alpha = 0.72f)
        else -> Color.Transparent
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .clickable(onClick = onClick)
            .testTag("compact_song_row_${track.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = if (onRemoveClick != null) 4.dp else 16.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSelectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (isSelected) "Seleccionada" else "Sin seleccionar",
                    tint = if (isSelected) SonoraMintAccent else SonoraTextMuted,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
            } else if (rankNumber != null) {
                Text(
                    text = "$rankNumber",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (rankNumber <= 3) SonoraMintAccent else SonoraTextMuted,
                    modifier = Modifier.width(24.dp),
                )
            } else if (isPlaying) {
                AnimatedMiniEqualizer(isPlaying = true)
                Spacer(modifier = Modifier.width(8.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (isCurrent) SonoraMintAccent else SonoraTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            val metaText = remember(track.durationMs, track.format, showFormatBadge) {
                if (showFormatBadge) {
                    "${formatDurationMs(track.durationMs)} | ${track.format.lowercase()}"
                } else {
                    formatDurationMs(track.durationMs)
                }
            }
            Text(
                text = metaText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isCurrent) SonoraIndigoBadge else SonoraTextSecondary,
                maxLines = 1,
            )

            if (onRemoveClick != null && !isSelectionMode) {
                IconButton(onClick = onRemoveClick) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Quitar de la lista",
                        tint = SonoraTextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        HorizontalDivider(
            color = SonoraDivider.copy(alpha = 0.25f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
