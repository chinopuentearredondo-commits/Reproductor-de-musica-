package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudioTrack
import com.example.data.LyricsRepository
import com.example.data.LyricsSearchCandidate
import com.example.data.TrackLyrics
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraSurfaceSheet
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import kotlinx.coroutines.launch

/**
 * Full-height Synced Lyrics viewer and search sheet.
 * - Auto-fetches & caches time-synced LRC lyrics via LRCLIB
 * - Smoothly scrolls & highlights the active line in real time with playback
 * - Tap any lyric line to jump straight to that timestamp
 * - Built-in Search tab to find/pick exact lyrics + local .lrc file import
 * - Fine sync offset adjustment (-0.5s / 0.0s / +0.5s)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsBottomSheet(
    track: AudioTrack,
    positionMs: Long,
    accentColor: Color = SonoraMintAccent,
    externalLyrics: TrackLyrics? = null,
    onConsumeExternalLyrics: () -> Unit = {},
    onSeekTo: (Long) -> Unit,
    onImportLocalLrc: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Letra, 1 = Buscar
    var currentLyrics by remember(track.id) {
        mutableStateOf(LyricsRepository.loadCachedLyrics(context, track.id))
    }
    var isLoadingAuto by remember(track.id) { mutableStateOf(false) }
    var autoError by remember(track.id) { mutableStateOf<String?>(null) }
    var offsetMs by remember(track.id) { mutableLongStateOf(0L) }

    val initialQuery = remember(track.id) {
        val (cleanTitle, cleanArtist) = LyricsRepository.cleanTrackQuery(track.title, track.artist)
        listOf(cleanTitle, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")
    }
    var searchQuery by remember(track.id) { mutableStateOf(initialQuery) }
    var isSearching by remember(track.id) { mutableStateOf(false) }
    var searchResults by remember(track.id) { mutableStateOf<List<LyricsSearchCandidate>>(emptyList()) }
    var searchAttempted by remember(track.id) { mutableStateOf(false) }

    LaunchedEffect(externalLyrics) {
        if (externalLyrics != null && externalLyrics.trackId == track.id) {
            currentLyrics = externalLyrics
            autoError = null
            activeTab = 0
            onConsumeExternalLyrics()
        }
    }

    LaunchedEffect(track.id) {
        if (currentLyrics == null) {
            isLoadingAuto = true
            autoError = null
            val found = LyricsRepository.autoFetchForTrack(context, track)
            isLoadingAuto = false
            if (found != null && found.hasContent) {
                currentLyrics = found
            } else {
                autoError = "No encontramos la letra automáticamente. Prueba buscarla manualmente."
            }
        }
    }

    val performSearch: () -> Unit = {
        val q = searchQuery.trim()
        if (q.length >= 2) {
            scope.launch {
                isSearching = true
                searchAttempted = true
                searchResults = LyricsRepository.searchLyrics(q)
                isSearching = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SonoraSurfaceSheet,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp, max = 660.dp)
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lyrics,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = SonoraTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(track.artist)
                            currentLyrics?.let {
                                append(" • ")
                                append(it.sourceLabel)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (currentLyrics?.isSynced == true) accentColor else SonoraTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onImportLocalLrc, modifier = Modifier.testTag("lyrics_import_lrc")) {
                    Icon(
                        imageVector = Icons.Outlined.FileOpen,
                        contentDescription = "Importar archivo .lrc",
                        tint = SonoraIndigoBadge,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar letras",
                        tint = SonoraTextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mode toggle pills: Letra | Buscar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LyricsTabPill(
                    label = "Letra sincronizada",
                    selected = activeTab == 0,
                    accent = accentColor,
                    onClick = { activeTab = 0 },
                    modifier = Modifier.weight(1f).testTag("lyrics_tab_reader"),
                )
                LyricsTabPill(
                    label = "Buscar otra letra",
                    selected = activeTab == 1,
                    accent = accentColor,
                    onClick = {
                        activeTab = 1
                        if (!searchAttempted && searchQuery.isNotBlank()) {
                            performSearch()
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("lyrics_tab_search"),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(tween(190, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(160, easing = FastOutSlowInEasing))
                },
                label = "lyrics_tab_transition",
                modifier = Modifier.weight(1f),
            ) { tab ->
                if (tab == 0) {
                    LyricsReaderContent(
                        lyrics = currentLyrics,
                        positionMs = positionMs + offsetMs,
                        isLoading = isLoadingAuto,
                        errorText = autoError,
                        accentColor = accentColor,
                        onSeekTo = { lineTimeMs ->
                            onSeekTo((lineTimeMs - offsetMs).coerceAtLeast(0L))
                        },
                        onRetry = {
                            scope.launch {
                                LyricsRepository.clearCachedLyrics(context, track.id)
                                isLoadingAuto = true
                                autoError = null
                                val found = LyricsRepository.autoFetchForTrack(context, track)
                                isLoadingAuto = false
                                currentLyrics = found
                                if (found == null) {
                                    autoError = "No encontramos resultados automáticos. Usa la pestaña Buscar."
                                }
                            }
                        },
                        onOpenSearch = {
                            activeTab = 1
                            if (!searchAttempted && searchQuery.isNotBlank()) performSearch()
                        },
                    )
                } else {
                    LyricsSearchContent(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onSearch = performSearch,
                        isSearching = isSearching,
                        searchAttempted = searchAttempted,
                        results = searchResults,
                        accentColor = accentColor,
                        onPickCandidate = { candidate ->
                            val saved = LyricsRepository.candidateToTrackLyrics(track, candidate)
                            LyricsRepository.saveCachedLyrics(context, saved)
                            currentLyrics = saved
                            autoError = null
                            activeTab = 0
                        },
                    )
                }
            }

            // Bottom sync nudge bar when synced lyrics are active
            if (activeTab == 0 && currentLyrics?.isSynced == true) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SonoraSurfaceCard,
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Sincronía: ${if (offsetMs >= 0) "+" else ""}${offsetMs / 1000.0}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = SonoraTextSecondary,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { offsetMs -= 500L },
                                modifier = Modifier.testTag("lyrics_offset_minus"),
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Adelantar 0.5s", tint = SonoraTextPrimary)
                            }
                            TextButton(onClick = { offsetMs = 0L }) {
                                Text("0.0s", color = accentColor, style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(
                                onClick = { offsetMs += 500L },
                                modifier = Modifier.testTag("lyrics_offset_plus"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Retrasar 0.5s", tint = SonoraTextPrimary)
                            }
                            IconButton(
                                onClick = {
                                    LyricsRepository.clearCachedLyrics(context, track.id)
                                    currentLyrics = null
                                    autoError = null
                                    activeTab = 1
                                },
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Quitar letra", tint = SonoraTextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsTabPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.20f) else SonoraSurfacePill,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) accent.copy(alpha = 0.8f) else SonoraSurfacePillBorder,
        ),
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) accent else SonoraTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LyricsReaderContent(
    lyrics: TrackLyrics?,
    positionMs: Long,
    isLoading: Boolean,
    errorText: String?,
    accentColor: Color,
    onSeekTo: (Long) -> Unit,
    onRetry: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    when {
        isLoading -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = accentColor)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Buscando letra sincronizada…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SonoraTextSecondary,
                )
            }
        }

        lyrics == null || !lyrics.hasContent -> {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lyrics,
                    contentDescription = null,
                    tint = SonoraTextMuted,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorText ?: "Aún no hay letra guardada para esta canción.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SonoraTextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onOpenSearch,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A140F)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buscar letra", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = SonoraTextPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reintentar", color = SonoraTextPrimary)
                    }
                }
            }
        }

        lyrics.isSynced -> {
            val lines = lyrics.syncedLines
            val listState = rememberLazyListState()
            val activeIndex = remember(lines, positionMs) {
                var idx = 0
                for (i in lines.indices) {
                    if (lines[i].timeMs <= positionMs) idx = i else break
                }
                idx
            }

            LaunchedEffect(activeIndex) {
                if (lines.isNotEmpty() && !listState.isScrollInProgress) {
                    val target = (activeIndex - 3).coerceAtLeast(0)
                    listState.animateScrollToItem(target)
                }
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().testTag("synced_lyrics_list"),
            ) {
                itemsIndexed(lines, key = { idx, item -> "${idx}_${item.timeMs}" }) { idx, line ->
                    val isActive = idx == activeIndex
                    val isPast = idx < activeIndex
                    val alpha by animateFloatAsState(
                        targetValue = when {
                            isActive -> 1f
                            isPast -> 0.42f
                            else -> 0.65f
                        },
                        animationSpec = tween(220),
                        label = "lyric_alpha",
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isActive) accentColor.copy(alpha = 0.14f) else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSeekTo(line.timeMs) }
                            .padding(horizontal = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = if (isActive) 10.dp else 6.dp)
                                .alpha(alpha),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = if (isActive) 21.sp else 16.sp,
                                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
                                    lineHeight = if (isActive) 28.sp else 22.sp,
                                ),
                                color = if (isActive) accentColor else SonoraTextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            if (isActive) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = formatDurationMs(line.timeMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }
            }
        }

        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp, horizontal = 6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SonoraSurfaceCard,
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    Text(
                        text = "Texto sin marcas de tiempo — puedes buscar una versión sincronizada",
                        style = MaterialTheme.typography.labelSmall,
                        color = SonoraTextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Text(
                    text = lyrics.plainText,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp),
                    color = SonoraTextPrimary,
                )
            }
        }
    }
}

@Composable
private fun LyricsSearchContent(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    isSearching: Boolean,
    searchAttempted: Boolean,
    results: List<LyricsSearchCandidate>,
    accentColor: Color,
    onPickCandidate: (LyricsSearchCandidate) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Canción o artista", color = SonoraTextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = SonoraSurfacePillBorder,
                    focusedTextColor = SonoraTextPrimary,
                    unfocusedTextColor = SonoraTextPrimary,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.weight(1f).testTag("lyrics_search_input"),
            )
            Button(
                onClick = onSearch,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color(0xFF0A140F)),
                modifier = Modifier.heightIn(min = 52.dp).testTag("lyrics_search_button"),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = "Buscar")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accentColor)
                }
            }
            results.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (searchAttempted) "Sin resultados. Intenta con solo el nombre de la canción."
                        else "Escribe el título y artista para buscar la letra.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SonoraTextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(results, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SonoraSurfaceCard,
                            border = BorderStroke(
                                1.dp,
                                if (item.isSynced) accentColor.copy(alpha = 0.45f) else SonoraSurfacePillBorder,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onPickCandidate(item) },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.trackName,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = SonoraTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = listOf(item.artistName, item.albumName)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SonoraTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (item.isSynced) accentColor.copy(alpha = 0.2f) else SonoraSurfacePill,
                                ) {
                                    Text(
                                        text = buildString {
                                            append(if (item.isSynced) "SYNC" else "TXT")
                                            if (item.durationSec > 0) {
                                                append(" ")
                                                append(formatDurationMs(item.durationSec * 1000L))
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (item.isSynced) accentColor else SonoraTextSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
