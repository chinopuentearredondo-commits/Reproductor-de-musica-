package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioFolder
import com.example.data.AudioTrack
import com.example.data.LibraryViewMode
import com.example.data.ListDisplayOptions
import com.example.data.PlaybackUiState
import com.example.data.TrackListLayoutMode
import com.example.ui.LibraryHeaderState
import com.example.ui.components.PinchableTrackList
import com.example.ui.components.SonoraCategoryBadge
import com.example.ui.components.TrackScrollObserver
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary

@Composable
fun LibraryScreen(
    header: LibraryHeaderState,
    tracks: List<AudioTrack>,
    allRawTracks: List<AudioTrack>,
    folders: List<AudioFolder>,
    displayOptions: ListDisplayOptions,
    playback: PlaybackUiState,
    hasPermission: Boolean,
    isSelectionMode: Boolean,
    selectedTrackIds: Set<String>,
    onBackToCategories: () -> Unit,
    onOpenMode: (LibraryViewMode, String) -> Unit,
    onOpenAllSongs: () -> Unit,
    onOpenFolder: (AudioFolder) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenFormat: (String) -> Unit,
    onOpenRated: () -> Unit,
    onOpenMostPlayed: () -> Unit,
    onRemoveFromActivePlaylist: (Long, String) -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    onShufflePlay: () -> Unit,
    onPlayAll: () -> Unit,
    onOpenSearch: () -> Unit,
    onToggleSelectionMode: (Boolean) -> Unit,
    onSelectAll: () -> Unit,
    onEnqueueSelected: () -> Unit,
    onAddSelectedToPlaylist: () -> Unit,
    onOpenContextMenu: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenThemes: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenFolderPicker: () -> Unit,
    onCreateDemoTracks: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onChangeListLayoutMode: (TrackListLayoutMode) -> Unit = {},
    isInitialLoading: Boolean = false,
    preloadCount: Int = 10,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Top pill navigation matching screenshot 3 ("↑ Biblioteca")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (header.viewMode != LibraryViewMode.CATEGORIES) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .clickable {
                            if (header.activeFilterFolderPath != null ||
                                header.activeFilterAlbum != null ||
                                header.activeFilterArtist != null ||
                                header.activeFilterFormat != null ||
                                header.activeFilterRatedOnly ||
                                header.activeFilterMostPlayedOnly ||
                                header.activePlaylistId != null
                            ) {
                                onOpenAllSongs()
                            } else {
                                onBackToCategories()
                            }
                        }
                        .testTag("library_back_pill"),
                    color = SonoraSurfacePill.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(22.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (header.activeFilterFolderPath != null || header.activeFilterAlbum != null) {
                                Icons.AutoMirrored.Rounded.ArrowBack
                            } else Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = SonoraTextPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (header.activeFilterFolderPath != null || header.activeFilterAlbum != null) {
                                "Todas"
                            } else stringResource(R.string.library_back_chip),
                            style = MaterialTheme.typography.labelLarge,
                            color = SonoraTextPrimary,
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (header.viewMode == LibraryViewMode.SONGS && allRawTracks.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenContextMenu),
                        color = SonoraSurfacePill.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Text(
                            text = "${tracks.size} • ${stringResource(displayOptions.sortOption.labelRes).removePrefix("Por ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SonoraTextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("library_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Configuración",
                        tint = SonoraMintAccent,
                    )
                }
            }
        }

        // Large Category Header with purple music badge + title
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val badgeIcon = when (header.viewMode) {
                LibraryViewMode.FOLDERS -> Icons.Outlined.FolderOpen
                LibraryViewMode.ALBUMS -> Icons.Outlined.Album
                LibraryViewMode.ARTISTS -> Icons.Outlined.Person
                LibraryViewMode.FORMATS -> Icons.Outlined.AudioFile
                LibraryViewMode.RATED -> Icons.Outlined.Star
                LibraryViewMode.MOST_PLAYED -> Icons.Outlined.TrendingUp
                else -> if (header.activeFilterMostPlayedOnly) Icons.Outlined.TrendingUp else Icons.Rounded.MusicNote
            }
            SonoraCategoryBadge(size = 46.dp, icon = badgeIcon)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = header.title,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize * 1.15f),
                    color = SonoraTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                header.subtitle?.let { sub ->
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (header.viewMode == LibraryViewMode.SONGS) {
            // Action chip row matching screenshot 3
            if (isSelectionMode) {
                SelectionActionBar(
                    selectedCount = selectedTrackIds.size,
                    onSelectAll = onSelectAll,
                    onEnqueue = onEnqueueSelected,
                    onAddToPlaylist = onAddSelectedToPlaylist,
                    onCancel = { onToggleSelectionMode(false) },
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeaderIconPill(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tag = "header_shuffle_button",
                        onClick = onShufflePlay,
                    )
                    HeaderIconPill(
                        icon = Icons.Rounded.PlayArrow,
                        contentDescription = "Reproducir todo",
                        tag = "header_play_all_button",
                        onClick = onPlayAll,
                    )
                    HeaderIconPill(
                        icon = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.nav_search),
                        tag = "header_search_button",
                        onClick = onOpenSearch,
                    )
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onToggleSelectionMode(true) }
                            .testTag("header_select_button"),
                        color = SonoraSurfacePill.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(22.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.action_select),
                                style = MaterialTheme.typography.labelLarge,
                                color = SonoraTextPrimary,
                            )
                        }
                    }
                    HeaderIconPill(
                        icon = Icons.Outlined.AutoAwesome,
                        contentDescription = "Asistente IA",
                        tag = "header_ai_button",
                        onClick = onOpenAiAssistant,
                    )
                    HeaderIconPill(
                        icon = Icons.Outlined.Palette,
                        contentDescription = "Estilos",
                        tag = "header_themes_button",
                        onClick = onOpenThemes,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenContextMenu)
                            .testTag("header_overflow_button"),
                        color = SonoraSurfacePill.copy(alpha = 0.78f),
                        shape = CircleShape,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = SonoraTextPrimary,
                            )
                        }
                    }
                }
            }

            if (tracks.isEmpty()) {
                if (isInitialLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = SonoraMintAccent,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                text = "Cargando tu música…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SonoraTextSecondary,
                            )
                        }
                    }
                } else {
                    EmptyLibraryState(
                        hasPermission = hasPermission,
                        hasAnyRawTracks = allRawTracks.isNotEmpty(),
                        onRequestPermission = onRequestPermission,
                        onOpenFolderPicker = onOpenFolderPicker,
                        onCreateDemoTracks = onCreateDemoTracks,
                    )
                }
            } else {
                val activePlId = header.activePlaylistId
                PinchableTrackList(
                    tracks = tracks,
                    currentTrackId = playback.currentTrack?.id,
                    isPlaying = playback.isPlaying,
                    displayOptions = displayOptions,
                    onChangeLayoutMode = onChangeListLayoutMode,
                    onTrackClick = onTrackClick,
                    isSelectionMode = isSelectionMode,
                    selectedTrackIds = selectedTrackIds,
                    showRankNumbers = header.activeFilterMostPlayedOnly,
                    showPlayCount = header.activeFilterMostPlayedOnly,
                    onRemoveClick = if (activePlId != null) {
                        { track -> onRemoveFromActivePlaylist(activePlId, track.id) }
                    } else null,
                    preloadCount = preloadCount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }
        } else {
            val viewMode = header.viewMode
            val categoriesListState = rememberLazyListState()
            TrackScrollObserver(categoriesListState)

            // Compute stats/groups strictly for the active viewMode (never groupBy unused categories!)
            val categoryStats = remember(allRawTracks, viewMode) {
                if (viewMode != LibraryViewMode.CATEGORIES) {
                    IntArray(5)
                } else {
                    val formatSet = HashSet<String>(8)
                    val albumSet = HashSet<String>(64)
                    val artistSet = HashSet<String>(64)
                    var playedCount = 0
                    var ratedCount = 0
                    for (t in allRawTracks) {
                        if (t.playCount > 0 || t.totalListenedMs > 0L) playedCount++
                        if (t.rating > 0) ratedCount++
                        formatSet.add(t.format.uppercase())
                        albumSet.add(t.album)
                        artistSet.add(t.artist)
                    }
                    intArrayOf(playedCount, formatSet.size, albumSet.size, artistSet.size, ratedCount)
                }
            }
            val enabledFolderCount = remember(folders, viewMode) {
                if (viewMode == LibraryViewMode.CATEGORIES) folders.count { it.isEnabled } else 0
            }
            val albums = remember(allRawTracks, viewMode) {
                if (viewMode == LibraryViewMode.ALBUMS) {
                    allRawTracks.groupBy { it.album }.entries.sortedBy { it.key.lowercase() }
                } else emptyList()
            }
            val artists = remember(allRawTracks, viewMode) {
                if (viewMode == LibraryViewMode.ARTISTS) {
                    allRawTracks.groupBy { it.artist }.entries.sortedBy { it.key.lowercase() }
                } else emptyList()
            }
            val formats = remember(allRawTracks, viewMode) {
                if (viewMode == LibraryViewMode.FORMATS) {
                    allRawTracks.groupBy { it.format.uppercase() }.entries.sortedByDescending { it.value.size }
                } else emptyList()
            }

            // Categories / Folders / Albums / Artists / Formats view
            LazyColumn(
                state = categoriesListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (viewMode) {
                    LibraryViewMode.CATEGORIES -> {
                        val playedCount = categoryStats[0]
                        val formatCount = categoryStats[1]
                        val albumCount = categoryStats[2]
                        val artistCount = categoryStats[3]
                        val ratedCount = categoryStats[4]

                        item(key = "cat_all_songs", contentType = "category_card") {
                            CategoryCard(
                                title = "Todas las canciones",
                                subtitle = "${allRawTracks.size} pistas",
                                icon = Icons.Rounded.MusicNote,
                                accent = SonoraIndigoBadge,
                                onClick = onOpenAllSongs,
                            )
                        }
                        item(key = "cat_most_played", contentType = "category_card") {
                            CategoryCard(
                                title = "Más escuchadas",
                                subtitle = if (playedCount > 0) "$playedCount canciones en tu ranking" else "Empieza a reproducir para ver tu top",
                                icon = Icons.Outlined.TrendingUp,
                                accent = SonoraMintAccent,
                                onClick = onOpenMostPlayed,
                            )
                        }
                        item(key = "cat_folders", contentType = "category_card") {
                            CategoryCard(
                                title = "Carpetas",
                                subtitle = "$enabledFolderCount activas de ${folders.size}",
                                icon = Icons.Outlined.FolderOpen,
                                accent = SonoraMintAccent,
                                onClick = { onOpenMode(LibraryViewMode.FOLDERS, "Carpetas") },
                            )
                        }
                        item(key = "cat_formats", contentType = "category_card") {
                            CategoryCard(
                                title = "Tipos de archivo",
                                subtitle = "$formatCount formatos (MP3, WAV, FLAC…)",
                                icon = Icons.Outlined.AudioFile,
                                accent = Color(0xFF72C5F2),
                                onClick = { onOpenMode(LibraryViewMode.FORMATS, "Tipos de archivo") },
                            )
                        }
                        item(key = "cat_albums", contentType = "category_card") {
                            CategoryCard(
                                title = "Álbumes",
                                subtitle = "$albumCount álbumes",
                                icon = Icons.Outlined.Album,
                                accent = Color(0xFFC598F5),
                                onClick = { onOpenMode(LibraryViewMode.ALBUMS, "Álbumes") },
                            )
                        }
                        item(key = "cat_artists", contentType = "category_card") {
                            CategoryCard(
                                title = "Artistas",
                                subtitle = "$artistCount artistas",
                                icon = Icons.Outlined.Person,
                                accent = Color(0xFFF6C25B),
                                onClick = { onOpenMode(LibraryViewMode.ARTISTS, "Artistas") },
                            )
                        }
                        item(key = "cat_rated", contentType = "category_card") {
                            CategoryCard(
                                title = "Mejor puntuadas",
                                subtitle = "$ratedCount canciones con estrellas",
                                icon = Icons.Outlined.Star,
                                accent = Color(0xFFF27D72),
                                onClick = onOpenRated,
                            )
                        }
                        item(key = "cat_footer", contentType = "category_footer") {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = onOpenFolderPicker,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                            ) {
                                Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = SonoraMintAccent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Administrar carpetas seleccionadas", color = SonoraTextPrimary)
                            }
                            Spacer(modifier = Modifier.height(140.dp))
                        }
                    }

                    LibraryViewMode.FOLDERS -> {
                        items(folders, key = { it.path }, contentType = { "folder_card" }) { folder ->
                            val subtitle = remember(folder.trackCount, folder.formats) {
                                "${folder.trackCount} canciones • ${folder.formats.joinToString("/")}".trimEnd(' ', '•')
                            }
                            CategoryCard(
                                title = folder.name,
                                subtitle = subtitle,
                                icon = Icons.Outlined.FolderOpen,
                                accent = if (folder.isEnabled) SonoraMintAccent else SonoraTextSecondary,
                                onClick = { onOpenFolder(folder) },
                            )
                        }
                        item(key = "spacer_folders", contentType = "spacer") { Spacer(modifier = Modifier.height(140.dp)) }
                    }

                    LibraryViewMode.ALBUMS -> {
                        items(albums, key = { it.key }, contentType = { "album_card" }) { (album, list) ->
                            val subtitle = remember(list) {
                                "${list.firstOrNull()?.artist ?: ""} • ${list.size} canciones"
                            }
                            CategoryCard(
                                title = album,
                                subtitle = subtitle,
                                icon = Icons.Outlined.Album,
                                accent = Color(0xFFC598F5),
                                onClick = { onOpenAlbum(album) },
                            )
                        }
                        item(key = "spacer_albums", contentType = "spacer") { Spacer(modifier = Modifier.height(140.dp)) }
                    }

                    LibraryViewMode.ARTISTS -> {
                        items(artists, key = { it.key }, contentType = { "artist_card" }) { (artist, list) ->
                            CategoryCard(
                                title = artist,
                                subtitle = "${list.size} canciones",
                                icon = Icons.Outlined.Person,
                                accent = Color(0xFFF6C25B),
                                onClick = { onOpenArtist(artist) },
                            )
                        }
                        item(key = "spacer_artists", contentType = "spacer") { Spacer(modifier = Modifier.height(140.dp)) }
                    }

                    LibraryViewMode.FORMATS -> {
                        items(formats, key = { it.key }, contentType = { "format_card" }) { (fmt, list) ->
                            CategoryCard(
                                title = fmt,
                                subtitle = "${list.size} archivos de audio",
                                icon = Icons.Outlined.AudioFile,
                                accent = Color(0xFF72C5F2),
                                onClick = { onOpenFormat(fmt) },
                            )
                        }
                        item(key = "spacer_formats", contentType = "spacer") { Spacer(modifier = Modifier.height(140.dp)) }
                    }

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun HeaderIconPill(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(width = 48.dp, height = 42.dp)
            .clip(RoundedCornerShape(21.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        color = SonoraSurfacePill.copy(alpha = 0.78f),
        shape = RoundedCornerShape(21.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = SonoraTextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onEnqueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        color = SonoraIndigoBadge.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, SonoraIndigoBadge.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCancel) {
                Icon(Icons.Outlined.Close, contentDescription = "Cancelar selección", tint = SonoraTextPrimary)
            }
            Text(
                text = "$selectedCount",
                style = MaterialTheme.typography.titleMedium,
                color = SonoraTextPrimary,
            )
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onSelectAll) {
                Text("Todo", color = SonoraMintAccent)
            }
            IconButton(onClick = onEnqueue, enabled = selectedCount > 0) {
                Icon(Icons.Outlined.QueueMusic, contentDescription = "Añadir a cola", tint = SonoraTextPrimary)
            }
            IconButton(onClick = onAddToPlaylist, enabled = selectedCount > 0) {
                Icon(Icons.Outlined.PlaylistAdd, contentDescription = "Añadir a lista", tint = SonoraTextPrimary)
            }
        }
    }
}

@Composable
private fun CategoryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        color = SonoraSurfaceCard.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, Color(0xFF28322B)),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = SonoraTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SonoraTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    hasPermission: Boolean,
    hasAnyRawTracks: Boolean,
    onRequestPermission: () -> Unit,
    onOpenFolderPicker: () -> Unit,
    onCreateDemoTracks: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 140.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "empty_library_card", contentType = "empty_state") {
            val heroGradient = remember {
                Brush.verticalGradient(listOf(Color.Transparent, SonoraSurfaceCard))
            }
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SonoraSurfaceCard.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, Color(0xFF2B352E)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_music_hero),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(heroGradient),
                        )
                    }

                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (hasAnyRawTracks) "No hay canciones en las carpetas activas"
                            else stringResource(R.string.empty_library_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = SonoraTextPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (hasAnyRawTracks) {
                                "Activa una carpeta en \"Seleccionar carpetas\" o cambia el filtro de duración."
                            } else stringResource(R.string.empty_library_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SonoraTextSecondary,
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        if (!hasPermission && !hasAnyRawTracks) {
                            Button(
                                onClick = onRequestPermission,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("grant_permission_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = SonoraIndigoBadge),
                                shape = RoundedCornerShape(18.dp),
                            ) {
                                Icon(Icons.Outlined.LibraryMusic, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.grant_audio_permission))
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        Button(
                            onClick = onCreateDemoTracks,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("create_demo_tracks_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SonoraMintAccent,
                                contentColor = Color(0xFF0A140F),
                            ),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Icon(Icons.Outlined.GraphicEq, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.create_demo_tracks),
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = onOpenFolderPicker,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = SonoraTextPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.menu_select_folders), color = SonoraTextPrimary)
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}
