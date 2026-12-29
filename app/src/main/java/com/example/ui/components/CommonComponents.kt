package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.data.AudioFolder
import com.example.data.AudioTrack
import com.example.data.ListDisplayOptions
import com.example.data.SortOption
import com.example.data.ThumbnailStyle
import com.example.ui.theme.SonoraAmberStar
import com.example.ui.theme.SonoraDivider
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCardActive
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraSurfaceSheet
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import java.util.Locale
import kotlin.math.abs

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.US, "%d:%02d", mins, secs)
    }
}

fun formatListeningHuman(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

fun formatClockHms(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

private val ThumbPillShape = RoundedCornerShape(16.dp)
private val ThumbSquareShape = RoundedCornerShape(10.dp)
private val RowCurrentShape = RoundedCornerShape(20.dp)
private val RowNormalShape = RoundedCornerShape(14.dp)
private val PlayCountBadgeShape = RoundedCornerShape(8.dp)

@Composable
fun SonoraCategoryBadge(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    icon: ImageVector = Icons.Rounded.MusicNote,
) {
    val badgeColor = SonoraIndigoBadge
    val badgeBrush = remember(badgeColor) {
        Brush.linearGradient(
            listOf(badgeColor.copy(alpha = 0.85f), badgeColor, badgeColor.copy(alpha = 0.72f)),
        )
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(badgeBrush),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF0E1325),
            modifier = Modifier.size(size * 0.56f),
        )
    }
}

@Composable
fun AlbumArtThumbnail(
    track: AudioTrack?,
    style: ThumbnailStyle = ThumbnailStyle.PILL,
    width: Dp = 64.dp,
    height: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val shape = when (style) {
        ThumbnailStyle.PILL -> ThumbPillShape
        ThumbnailStyle.SQUARE -> ThumbSquareShape
        ThumbnailStyle.CIRCLE -> CircleShape
    }
    val actualWidth = when (style) {
        ThumbnailStyle.PILL -> width
        ThumbnailStyle.SQUARE -> height.coerceAtLeast(46.dp)
        ThumbnailStyle.CIRCLE -> height.coerceAtLeast(46.dp)
    }
    val actualHeight = when (style) {
        ThumbnailStyle.PILL -> height
        ThumbnailStyle.SQUARE -> height.coerceAtLeast(46.dp)
        ThumbnailStyle.CIRCLE -> height.coerceAtLeast(46.dp)
    }
    val fallbackRes = if (track != null && abs(track.id.hashCode()) % 2 == 0) {
        R.drawable.img_album_fallback_emerald
    } else {
        R.drawable.img_album_fallback_indigo
    }

    val fallbackPainter = painterResource(id = fallbackRes)
    Box(
        modifier = modifier
            .size(width = actualWidth, height = actualHeight)
            .clip(shape)
            .background(SonoraSurfacePill),
        contentAlignment = Alignment.Center,
    ) {
        if (track != null && (track.contentUri.isNotBlank() || track.albumArtUri != null)) {
            val context = LocalContext.current
            val density = androidx.compose.ui.platform.LocalDensity.current
            val requestedPx = with(density) { maxOf(actualWidth, actualHeight).roundToPx() }
            // Snap to 3 stable size tiers so pinch-to-zoom between NORMAL/GRID_3/GRID_2 avoids re-decoding bitmaps
            val bucketPx = when {
                requestedPx <= 180 -> 160
                requestedPx <= 460 -> 360
                else -> 768
            }
            val model = remember(track.id, track.contentUri, track.albumArtUri) {
                TrackArtModel(
                    trackId = track.id,
                    contentUri = track.contentUri,
                    albumArtUri = track.albumArtUri,
                )
            }
            val request = remember(context, model, bucketPx) {
                ImageRequest.Builder(context)
                    .data(model)
                    .size(bucketPx, bucketPx)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                placeholder = fallbackPainter,
                error = fallbackPainter,
                fallback = fallbackPainter,
                contentDescription = stringResource(R.string.cd_album_art, track.title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = fallbackPainter,
                contentDescription = track?.let { stringResource(R.string.cd_album_art, it.title) },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun AnimatedMiniEqualizer(
    isPlaying: Boolean,
    tint: Color = SonoraMintAccent,
    modifier: Modifier = Modifier,
) {
    if (isPlaying) {
        PlayingMiniEqualizerCanvas(tint = tint, modifier = modifier)
    } else {
        Canvas(modifier = modifier.size(width = 12.dp, height = 14.dp)) {
            val barW = 2.5.dp.toPx()
            val gap = 2.dp.toPx()
            val minH = 3.dp.toPx()
            val maxH = size.height
            val corner = CornerRadius(barW / 2f, barW / 2f)

            val h1 = (maxH * 0.35f).coerceAtLeast(minH)
            val h2 = (maxH * 0.65f).coerceAtLeast(minH)
            val h3 = (maxH * 0.45f).coerceAtLeast(minH)

            drawRoundRect(tint, Offset(0f, maxH - h1), Size(barW, h1), corner)
            drawRoundRect(tint, Offset(barW + gap, maxH - h2), Size(barW, h2), corner)
            drawRoundRect(tint, Offset((barW + gap) * 2f, maxH - h3), Size(barW, h3), corner)
        }
    }
}

@Composable
private fun PlayingMiniEqualizerCanvas(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    // Isolated in its own composable and read strictly in Canvas draw scope so parent rows never recompose
    val transition = rememberInfiniteTransition(label = "eq_bars")
    val bar1 = transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1",
    )
    val bar2 = transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2",
    )
    val bar3 = transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3",
    )

    Canvas(modifier = modifier.size(width = 12.dp, height = 14.dp)) {
        val barW = 2.5.dp.toPx()
        val gap = 2.dp.toPx()
        val minH = 3.dp.toPx()
        val maxH = size.height
        val corner = CornerRadius(barW / 2f, barW / 2f)

        val h1 = (maxH * bar1.value).coerceAtLeast(minH)
        val h2 = (maxH * bar2.value).coerceAtLeast(minH)
        val h3 = (maxH * bar3.value).coerceAtLeast(minH)

        drawRoundRect(tint, Offset(0f, maxH - h1), Size(barW, h1), corner)
        drawRoundRect(tint, Offset(barW + gap, maxH - h2), Size(barW, h2), corner)
        drawRoundRect(tint, Offset((barW + gap) * 2f, maxH - h3), Size(barW, h3), corner)
    }
}

@Composable
fun SongListRow(
    track: AudioTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    displayOptions: ListDisplayOptions,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    rankNumber: Int? = null,
    showPlayCount: Boolean = false,
    onRemoveClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentBgColor = SonoraSurfaceCardActive
    val currentBorderColor = SonoraSurfacePillBorder
    val selectedAccent = SonoraIndigoBadge
    val containerColor = remember(isCurrent, isSelected, currentBgColor, selectedAccent) {
        when {
            isCurrent -> currentBgColor.copy(alpha = if (currentBgColor == Color.Black) 1f else 0.92f)
            isSelected -> selectedAccent.copy(alpha = 0.16f)
            else -> Color.Transparent
        }
    }
    val border = remember(isCurrent, isSelected, currentBorderColor, selectedAccent) {
        when {
            isCurrent -> BorderStroke(1.dp, currentBorderColor)
            isSelected -> BorderStroke(1.dp, selectedAccent.copy(alpha = 0.5f))
            else -> null
        }
    }
    val rowShape = if (isCurrent) RowCurrentShape else RowNormalShape

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (isCurrent) 10.dp else 14.dp, vertical = if (isCurrent) 4.dp else 2.dp)
            .clip(rowShape)
            .clickable(onClick = onClick)
            .testTag("song_row_${track.id}"),
        color = containerColor,
        border = border,
        shape = rowShape,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isCurrent) 12.dp else 8.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSelectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) SonoraMintAccent else SonoraTextMuted,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(22.dp),
                )
            } else if (rankNumber != null) {
                Box(
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .width(26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$rankNumber",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (rankNumber <= 3) SonoraMintAccent else SonoraTextMuted,
                    )
                }
            }

            AlbumArtThumbnail(
                track = track,
                style = displayOptions.thumbnailStyle,
                width = 62.dp,
                height = 44.dp,
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = if (isCurrent) SonoraTextPrimary else SonoraTextPrimary.copy(alpha = 0.94f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                val artistAlbumText = remember(track.artist, track.album) {
                    "${track.artist} - ${track.album}"
                }
                Text(
                    text = artistAlbumText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SonoraTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (isCurrent) {
                        AnimatedMiniEqualizer(
                            isPlaying = isPlaying,
                            tint = SonoraMintAccent,
                            modifier = Modifier.padding(end = 2.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = SonoraTextMuted,
                            modifier = Modifier.size(13.dp),
                        )
                    }

                    val metaText = remember(track.durationMs, track.format, displayOptions.showFormatBadge) {
                        if (displayOptions.showFormatBadge) {
                            "${formatDurationMs(track.durationMs)} | ${track.format.lowercase()}"
                        } else {
                            formatDurationMs(track.durationMs)
                        }
                    }
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isCurrent) SonoraMintAccent.copy(alpha = 0.9f) else SonoraTextMuted,
                        maxLines = 1,
                    )

                    if (showPlayCount && track.playCount > 0) {
                        val playCountLabel = remember(track.playCount, track.totalListenedMs) {
                            "${track.playCount}× • ${formatListeningHuman(track.totalListenedMs)}"
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Surface(
                            shape = PlayCountBadgeShape,
                            color = SonoraMintAccent.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = playCountLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = SonoraMintAccent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                            )
                        }
                    }

                    if (track.rating > 0) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.Star,
                            contentDescription = null,
                            tint = SonoraAmberStar,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "${track.rating}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SonoraAmberStar,
                        )
                    }
                }
            }

            if (onRemoveClick != null && !isSelectionMode) {
                IconButton(onClick = onRemoveClick) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Quitar de la lista",
                        tint = SonoraTextMuted,
                    )
                }
            }
        }
    }
}

@Composable
fun SonoraContextMenuDialog(
    title: String,
    onDismiss: () -> Unit,
    onSelectFolders: () -> Unit,
    onRescan: () -> Unit,
    onAddShortcut: () -> Unit,
    onListOptions: () -> Unit,
    onSleepTimer: () -> Unit,
    onListeningStats: () -> Unit,
    onOpenThemes: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("context_menu_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = SonoraSurfaceSheet,
            border = BorderStroke(1.dp, SonoraDivider),
            tonalElevation = 12.dp,
        ) {
            Column(modifier = Modifier.padding(vertical = 18.dp, horizontal = 10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SonoraCategoryBadge(size = 42.dp)
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = SonoraTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                ContextMenuRow(
                    icon = Icons.Outlined.FolderOpen,
                    label = stringResource(R.string.menu_select_folders),
                    tag = "menu_select_folders",
                    onClick = {
                        onDismiss()
                        onSelectFolders()
                    },
                )
                ContextMenuRow(
                    icon = Icons.Outlined.Refresh,
                    label = stringResource(R.string.menu_rescan),
                    tag = "menu_rescan",
                    onClick = {
                        onDismiss()
                        onRescan()
                    },
                )
                ContextMenuRow(
                    icon = Icons.Outlined.AddToHomeScreen,
                    label = stringResource(R.string.menu_add_shortcut),
                    tag = "menu_add_shortcut",
                    onClick = {
                        onDismiss()
                        onAddShortcut()
                    },
                )
                ContextMenuRow(
                    icon = Icons.Outlined.Tune,
                    label = stringResource(R.string.menu_list_options),
                    tag = "menu_list_options",
                    onClick = {
                        onDismiss()
                        onListOptions()
                    },
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    color = SonoraDivider,
                )

                ContextMenuRow(
                    icon = Icons.Outlined.Bedtime,
                    label = stringResource(R.string.menu_sleep_timer),
                    tag = "menu_sleep_timer",
                    onClick = {
                        onDismiss()
                        onSleepTimer()
                    },
                )
                ContextMenuRow(
                    icon = Icons.Outlined.Schedule,
                    label = stringResource(R.string.menu_listening_stats),
                    tag = "menu_listening_stats",
                    onClick = {
                        onDismiss()
                        onListeningStats()
                    },
                )
                ContextMenuRow(
                    icon = Icons.Outlined.Palette,
                    label = "Estilos y temas",
                    tag = "menu_themes",
                    onClick = {
                        onDismiss()
                        onOpenThemes()
                    },
                )
            }
        }
    }
}

@Composable
private fun ContextMenuRow(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SonoraTextPrimary.copy(alpha = 0.9f),
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = SonoraTextPrimary,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListOptionsBottomSheet(
    listTitle: String,
    options: ListDisplayOptions,
    onSelectSort: (SortOption) -> Unit,
    onToggleReverse: (Boolean) -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SonoraSurfaceSheet,
        contentColor = SonoraTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.list_options_header, listTitle),
                    style = MaterialTheme.typography.titleLarge,
                    color = SonoraTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = {
                        onDismiss()
                        onOpenDisplaySettings()
                    },
                    modifier = Modifier.testTag("list_display_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Ajustes de visualización",
                        tint = SonoraTextPrimary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 390.dp),
            ) {
                items(
                    items = SortOption.entries,
                    key = { it.name },
                    contentType = { "sort_option" },
                ) { option ->
                    val selected = option == options.sortOption
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectSort(option) }
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("sort_option_${option.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectSort(option) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = SonoraTextPrimary,
                                unselectedColor = SonoraTextSecondary,
                            ),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(option.labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                                color = SonoraTextPrimary,
                            )
                            option.subtitleRes?.let { subRes ->
                                Text(
                                    text = stringResource(subRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonoraTextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = SonoraDivider)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.sort_reverse),
                        style = MaterialTheme.typography.bodyLarge,
                        color = SonoraTextPrimary,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = options.reverseOrder,
                        onCheckedChange = onToggleReverse,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = SonoraTextPrimary,
                            checkedTrackColor = SonoraIndigoBadge,
                        ),
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SonoraSurfacePill,
                        contentColor = SonoraTextPrimary,
                    ),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.testTag("close_list_options_button"),
                ) {
                    Text(text = stringResource(R.string.action_close))
                }
            }
        }
    }
}

@Composable
fun DisplaySettingsDialog(
    options: ListDisplayOptions,
    onSetShowFormat: (Boolean) -> Unit,
    onSetThumbStyle: (ThumbnailStyle) -> Unit,
    onSetHideShort: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SonoraSurfaceSheet,
            border = BorderStroke(1.dp, SonoraDivider),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Visualización de lista",
                    style = MaterialTheme.typography.titleLarge,
                    color = SonoraTextPrimary,
                )
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Forma de miniatura",
                    style = MaterialTheme.typography.labelLarge,
                    color = SonoraTextSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ThumbnailStyle.PILL to "Cápsula",
                        ThumbnailStyle.SQUARE to "Cuadrada",
                        ThumbnailStyle.CIRCLE to "Circular",
                    ).forEach { (style, label) ->
                        val active = options.thumbnailStyle == style
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSetThumbStyle(style) },
                            color = if (active) SonoraIndigoBadge.copy(alpha = 0.28f) else SonoraSurfacePill,
                            border = BorderStroke(1.dp, if (active) SonoraIndigoBadge else SonoraSurfacePillBorder),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SonoraTextPrimary,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Mostrar tipo de archivo",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SonoraTextPrimary,
                    )
                    Switch(
                        checked = options.showFormatBadge,
                        onCheckedChange = onSetShowFormat,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Ocultar audios < 20 s",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SonoraTextPrimary,
                    )
                    Switch(
                        checked = options.hideShortClips,
                        onCheckedChange = onSetHideShort,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = SonoraIndigoBadge),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text(stringResource(R.string.action_done))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderPickerSheet(
    folders: List<AudioFolder>,
    onToggleFolder: (String, Boolean) -> Unit,
    onAddSafFolder: () -> Unit,
    onRemoveSafFolder: (String) -> Unit,
    onImportAudioFiles: () -> Unit,
    onCreateDemoTracks: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SonoraSurfaceSheet,
        contentColor = SonoraTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.folders_title),
                style = MaterialTheme.typography.titleLarge,
                color = SonoraTextPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.folders_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = SonoraTextSecondary,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onAddSafFolder,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("add_saf_folder_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SonoraIndigoBadge.copy(alpha = 0.6f)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = null,
                        tint = SonoraIndigoBadge,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Carpeta", color = SonoraTextPrimary, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onImportAudioFiles,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("import_audio_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AudioFile,
                        contentDescription = null,
                        tint = SonoraMintAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importar", color = SonoraTextPrimary, maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (folders.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SonoraSurfacePill.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LibraryMusic,
                            contentDescription = null,
                            tint = SonoraTextSecondary,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No se detectaron carpetas de música",
                            style = MaterialTheme.typography.titleMedium,
                            color = SonoraTextPrimary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onCreateDemoTracks,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SonoraIndigoBadge,
                                contentColor = SonoraTextPrimary,
                            ),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.GraphicEq,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.create_demo_tracks))
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = folders,
                        key = { it.path },
                        contentType = { "folder_row" },
                    ) { folder ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SonoraSurfacePill.copy(alpha = 0.55f),
                            border = BorderStroke(
                                1.dp,
                                if (folder.isEnabled) SonoraMintAccent.copy(alpha = 0.35f) else SonoraDivider,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleFolder(folder.path, !folder.isEnabled) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SonoraIndigoBadge.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FolderOpen,
                                        contentDescription = null,
                                        tint = if (folder.isEnabled) SonoraMintAccent else SonoraTextMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SonoraTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val fmt = if (folder.formats.isNotEmpty()) " • ${folder.formats.take(3).joinToString("/")}" else ""
                                    Text(
                                        text = "${folder.trackCount} canciones$fmt",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SonoraTextSecondary,
                                        maxLines = 1,
                                    )
                                }
                                if (folder.isSafFolder) {
                                    IconButton(onClick = { onRemoveSafFolder(folder.path) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Quitar carpeta",
                                            tint = SonoraTextMuted,
                                        )
                                    }
                                }
                                Switch(
                                    checked = folder.isEnabled,
                                    onCheckedChange = { onToggleFolder(folder.path, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = SonoraTextPrimary,
                                        checkedTrackColor = SonoraMintAccent.copy(alpha = 0.7f),
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCreateDemoTracks) {
                    Text("Añadir pistas demo", color = SonoraTextSecondary)
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = SonoraSurfacePill),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Text(stringResource(R.string.action_done), color = SonoraTextPrimary)
                }
            }
        }
    }
}
