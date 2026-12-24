package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioTrack
import com.example.data.ListDisplayOptions
import com.example.data.PlaybackUiState
import com.example.ui.components.SonoraCategoryBadge
import com.example.ui.components.SongListRow
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary

@Composable
fun SearchScreen(
    query: String,
    formatFilter: String?,
    availableFormats: List<String>,
    results: List<AudioTrack>,
    displayOptions: ListDisplayOptions,
    playback: PlaybackUiState,
    onQueryChange: (String) -> Unit,
    onSelectFormat: (String) -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SonoraCategoryBadge(size = 44.dp, icon = Icons.Rounded.Search)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Buscar música",
                style = MaterialTheme.typography.headlineMedium,
                color = SonoraTextPrimary,
            )
        }

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.search_hint), color = SonoraTextSecondary) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SonoraTextSecondary) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda", tint = SonoraTextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SonoraSurfaceCard,
                unfocusedContainerColor = SonoraSurfaceCard,
                focusedBorderColor = SonoraMintAccent.copy(alpha = 0.7f),
                unfocusedBorderColor = SonoraSurfacePillBorder,
                focusedTextColor = SonoraTextPrimary,
                unfocusedTextColor = SonoraTextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("search_input"),
        )

        if (availableFormats.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(availableFormats, key = { it }, contentType = { "format_chip" }) { fmt ->
                    val selected = formatFilter.equals(fmt, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFormat(fmt) },
                        label = { Text(fmt.uppercase()) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SonoraSurfacePill,
                            labelColor = SonoraTextPrimary,
                            selectedContainerColor = SonoraIndigoBadge.copy(alpha = 0.45f),
                            selectedLabelColor = SonoraTextPrimary,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "${results.size} resultados",
            style = MaterialTheme.typography.labelSmall,
            color = SonoraTextSecondary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 150.dp),
        ) {
            items(results, key = { it.id }, contentType = { "search_song_row" }) { track ->
                SongListRow(
                    track = track,
                    isCurrent = playback.currentTrack?.id == track.id,
                    isPlaying = playback.isPlaying && playback.currentTrack?.id == track.id,
                    displayOptions = displayOptions,
                    onClick = { onTrackClick(track) },
                )
            }
        }
    }
}
