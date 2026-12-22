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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioTrack
import com.example.data.ListDisplayOptions
import com.example.data.PlaybackUiState
import com.example.data.PlaylistSummary
import com.example.ui.components.AlbumArtThumbnail
import com.example.ui.components.AnimatedMiniEqualizer
import com.example.ui.components.SonoraCategoryBadge
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfaceCardActive
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary

@Composable
fun QueuePlaylistsScreen(
    playback: PlaybackUiState,
    playlists: List<PlaylistSummary>,
    displayOptions: ListDisplayOptions,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SonoraCategoryBadge(size = 44.dp, icon = Icons.Outlined.QueueMusic)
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

        // Custom playlists section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.playlists_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = SonoraTextSecondary,
                )
                Button(
                    onClick = onCreatePlaylist,
                    colors = ButtonDefaults.buttonColors(containerColor = SonoraIndigoBadge),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nueva")
                }
            }
        }

        if (playlists.isNotEmpty()) {
            items(playlists, key = { it.id }) { pl ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SonoraSurfaceCard,
                    border = BorderStroke(1.dp, Color(0xFF28322B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenPlaylist(pl) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = SonoraMintAccent,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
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
                        IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Eliminar lista",
                                tint = SonoraTextMuted,
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${stringResource(R.string.queue_title)} (${playback.queue.size})",
                style = MaterialTheme.typography.titleMedium,
                color = SonoraTextSecondary,
            )
        }

        if (playback.queue.isEmpty()) {
            item {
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
            itemsIndexed(playback.queue, key = { idx, t -> "${t.id}_$idx" }) { index, track ->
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
                    Text(
                        text = "${formatDurationMs(track.durationMs)} | ${track.format.lowercase()} • ${track.artist}",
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
