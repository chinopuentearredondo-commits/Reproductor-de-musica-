package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.ui.components.TrackArtModel
import com.example.ui.components.TrackScrollObserver
import kotlinx.coroutines.flow.distinctUntilChanged
import com.example.R
import com.example.data.AudioTrack
import com.example.data.ListDisplayOptions
import com.example.data.PlaybackUiState
import com.example.data.PlaylistSummary
import com.example.ui.components.AlbumArtThumbnail
import com.example.ui.components.AnimatedMiniEqualizer
import com.example.ui.components.SonoraCategoryBadge
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.SonoraDivider
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfaceCardActive
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary

@Composable
fun QueuePlaylistsScreen(
    playback: PlaybackUiState,
    playlists: List<PlaylistSummary>,
    mostPlayedCount: Int,
    displayOptions: ListDisplayOptions,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onOpenMostPlayed: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onImportPlaylists: () -> Unit,
    onExportAllPlaylists: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onRenamePlaylist: (PlaylistSummary) -> Unit,
    onExportPlaylistJson: (PlaylistSummary) -> Unit,
    onExportPlaylistM3u: (PlaylistSummary) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    preloadCount: Int = 10,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    TrackScrollObserver(listState)
    var initialScrollDoneForId by remember { mutableStateOf<String?>(null) }
    val queueStartOffset = 4 + playlists.size

    // Auto-scroll Queue directly to the active track on open and whenever the track changes
    LaunchedEffect(playback.currentTrack?.id, playback.currentIndex, playback.queue.size, playlists.size) {
        val trackId = playback.currentTrack?.id ?: return@LaunchedEffect
        if (playback.queue.isEmpty() || playback.currentIndex !in playback.queue.indices) return@LaunchedEffect
        val targetRow = queueStartOffset + playback.currentIndex
        val alreadyVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == targetRow }
        if (initialScrollDoneForId == null) {
            initialScrollDoneForId = trackId
            if (!alreadyVisible) {
                runCatching { listState.scrollToItem(targetRow) }
            }
        } else if (initialScrollDoneForId != trackId) {
            initialScrollDoneForId = trackId
            if (!alreadyVisible) {
                runCatching { listState.animateScrollToItem(targetRow) }
            }
        }
    }

    // Prefetch upcoming queue covers smoothly while scrolling
    LaunchedEffect(playback.queue, playlists.size, preloadCount) {
        if (preloadCount <= 0 || playback.queue.isEmpty()) return@LaunchedEffect
        val imageLoader = Coil.imageLoader(context)
        snapshotFlow {
            val info = listState.layoutInfo.visibleItemsInfo
            val firstRow = info.firstOrNull()?.index ?: 0
            val lastRow = info.lastOrNull()?.index ?: 0
            firstRow to lastRow
        }
            .distinctUntilChanged()
            .collect { (firstRow, lastRow) ->
                val qStart = (firstRow - queueStartOffset - 2).coerceAtLeast(0)
                val qEnd = (lastRow - queueStartOffset + preloadCount).coerceAtMost(playback.queue.lastIndex)
                if (qStart <= qEnd) {
                    for (i in qStart..qEnd) {
                        val t = playback.queue[i]
                        imageLoader.enqueue(
                            ImageRequest.Builder(context)
                                .data(TrackArtModel(t.id, t.contentUri, t.albumArtUri))
                                .size(160, 160)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .crossfade(false)
                                .build(),
                        )
                    }
                }
            }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "queue_screen_header", contentType = "screen_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SonoraCategoryBadge(size = 44.dp, icon = Icons.AutoMirrored.Rounded.QueueMusic)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.nav_queue),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SonoraTextPrimary,
                    )
                }
                if (playback.queue.isNotEmpty()) {
                    TextButton(onClick = onClearQueue) {
                        Text("Limpiar", color = SonoraTextSecondary)
                    }
                }
            }
        }

        // Shortcut card: Most Played Songs
        item(key = "queue_most_played_shortcut", contentType = "shortcut_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SonoraSurfaceCard,
                border = BorderStroke(1.dp, SonoraMintAccent.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenMostPlayed)
                    .testTag("queue_most_played_card"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TrendingUp,
                        contentDescription = null,
                        tint = SonoraMintAccent,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Canciones más escuchadas",
                            style = MaterialTheme.typography.titleMedium,
                            color = SonoraTextPrimary,
                        )
                        Text(
                            text = if (mostPlayedCount > 0) "$mostPlayedCount canciones en tu ranking"
                            else "Reproduce música para armar tu ranking",
                            style = MaterialTheme.typography.bodySmall,
                            color = SonoraTextSecondary,
                        )
                    }
                }
            }
        }

        // Custom playlists header + Create / Import / Export actions
        item(key = "playlists_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${stringResource(R.string.playlists_title)} (${playlists.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = SonoraTextSecondary,
                )
                Button(
                    onClick = onCreatePlaylist,
                    colors = ButtonDefaults.buttonColors(containerColor = SonoraIndigoBadge),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("create_playlist_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nueva")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onImportPlaylists,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("import_playlist_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = SonoraMintAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Importar", color = SonoraTextPrimary, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExportAllPlaylists,
                    enabled = playlists.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_all_playlists_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, tint = SonoraIndigoBadge, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Exportar todo", color = SonoraTextPrimary, maxLines = 1)
                }
            }
        }

        if (playlists.isNotEmpty()) {
            items(playlists, key = { it.id }, contentType = { "playlist_card" }) { pl ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SonoraSurfaceCard,
                    border = BorderStroke(1.dp, SonoraDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenPlaylist(pl) },
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = SonoraMintAccent,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SonoraTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${pl.trackCount} canciones",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonoraTextSecondary,
                                )
                            }
                            IconButton(onClick = { onRenamePlaylist(pl) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Renombrar lista",
                                    tint = SonoraTextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Eliminar lista",
                                    tint = SonoraTextMuted,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(
                                onClick = { onExportPlaylistJson(pl) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = null, tint = SonoraMintAccent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Exportar JSON", color = SonoraMintAccent, style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(
                                onClick = { onExportPlaylistM3u(pl) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = null, tint = SonoraIndigoBadge, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Exportar M3U8", color = SonoraIndigoBadge, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        item(key = "queue_section_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${stringResource(R.string.queue_title)} (${playback.queue.size})",
                style = MaterialTheme.typography.titleMedium,
                color = SonoraTextSecondary,
            )
        }

        if (playback.queue.isEmpty()) {
            item(key = "queue_empty_state", contentType = "empty_state") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SonoraSurfaceCard.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.queue_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SonoraTextSecondary,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        } else {
            itemsIndexed(
                items = playback.queue,
                key = { idx, t -> "${t.id}_$idx" },
                contentType = { _, _ -> "queue_row" },
            ) { index, track ->
                val isCurrent = index == playback.currentIndex
                QueueRow(
                    track = track,
                    isCurrent = isCurrent,
                    isPlaying = playback.isPlaying && isCurrent,
                    displayOptions = displayOptions,
                    onClick = { onPlayQueueIndex(index) },
                    onRemove = { onRemoveFromQueue(index) },
                )
            }
        }
    }
}

@Composable
private fun QueueRow(
    track: AudioTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    displayOptions: ListDisplayOptions,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = if (isCurrent) SonoraSurfaceCardActive else SonoraSurfaceCard.copy(alpha = 0.75f),
        border = if (isCurrent) BorderStroke(1.dp, SonoraMintAccent.copy(alpha = 0.4f)) else null,
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArtThumbnail(
                track = track,
                style = displayOptions.thumbnailStyle,
                width = 52.dp,
                height = 38.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrent) SonoraMintAccent else SonoraTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isCurrent) {
                        AnimatedMiniEqualizer(isPlaying = isPlaying)
                    }
                    val subtitle = remember(track.durationMs, track.format, track.artist) {
                        "${formatDurationMs(track.durationMs)} | ${track.format.lowercase()} • ${track.artist}"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = SonoraTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Quitar de la cola",
                    tint = SonoraTextMuted,
                )
            }
        }
    }
}
