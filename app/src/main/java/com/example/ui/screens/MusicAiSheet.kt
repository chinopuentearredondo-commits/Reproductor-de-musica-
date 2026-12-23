package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiPlaylistUiState
import com.example.ai.AiTextUiState
import com.example.ai.SmartPlaylistSuggestion
import com.example.data.AudioTrack
import com.example.ui.theme.SonoraCoralAlert
import com.example.ui.theme.SonoraDivider
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraSurfaceSheet
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicAiBottomSheet(
    assistantState: AiTextUiState,
    playlistState: AiPlaylistUiState,
    currentTrack: AudioTrack?,
    trackCount: Int,
    onAskPrompt: (String) -> Unit,
    onAnalyzeStats: () -> Unit,
    onAnalyzeCurrentTrack: () -> Unit,
    onGeneratePlaylist: (String) -> Unit,
    onSaveSmartPlaylist: (SmartPlaylistSuggestion) -> Unit,
    onRetryAssistant: () -> Unit = {},
    onRetryPlaylist: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var userInput by remember { mutableStateOf("") }
    var playlistMood by remember { mutableStateOf("") }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(SonoraIndigoBadge, SonoraMintAccent))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF0A140F),
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Asistente IA",
                        style = MaterialTheme.typography.titleLarge,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = "Listas inteligentes, análisis y consejos de audio",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Section 1: Smart Playlist Generator (structured JSON)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SonoraSurfaceCard,
                border = BorderStroke(1.dp, SonoraIndigoBadge.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Crear lista inteligente ($trackCount canciones)",
                        style = MaterialTheme.typography.titleMedium,
                        color = SonoraTextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    val quickMoods = listOf("Para dormir", "Concentración", "Energía", "Noche tranquila")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickMoods) { mood ->
                            FilterChip(
                                selected = playlistMood == mood,
                                onClick = {
                                    playlistMood = mood
                                    onGeneratePlaylist(mood)
                                },
                                label = { Text(mood) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SonoraSurfacePill,
                                    labelColor = SonoraTextPrimary,
                                    selectedContainerColor = SonoraIndigoBadge.copy(alpha = 0.4f),
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = playlistMood,
                            onValueChange = { playlistMood = it },
                            placeholder = { Text("Ej. lluvia relajante y bajos suaves", color = SonoraTextMuted) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SonoraMintAccent,
                                unfocusedBorderColor = SonoraSurfacePillBorder,
                                focusedTextColor = SonoraTextPrimary,
                                unfocusedTextColor = SonoraTextPrimary,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_playlist_input"),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { onGeneratePlaylist(playlistMood) },
                            enabled = playlistMood.isNotBlank() && playlistState !is AiPlaylistUiState.Loading,
                            modifier = Modifier.testTag("ai_playlist_send"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlaylistAdd,
                                contentDescription = "Generar lista",
                                tint = SonoraMintAccent,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    when (playlistState) {
                        AiPlaylistUiState.Idle -> Unit
                        AiPlaylistUiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = SonoraMintAccent,
                                )
                                Text(
                                    text = "Analizando tu biblioteca…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonoraTextSecondary,
                                )
                            }
                        }
                        is AiPlaylistUiState.Error -> {
                            Column(modifier = Modifier.padding(top = 4.dp)) {
                                Text(
                                    text = playlistState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SonoraCoralAlert,
                                )
                                androidx.compose.material3.TextButton(
                                    onClick = onRetryPlaylist,
                                    modifier = Modifier.testTag("ai_playlist_retry"),
                                ) {
                                    Text("Reintentar", color = SonoraMintAccent)
                                }
                            }
                        }
                        is AiPlaylistUiState.Success -> {
                            val s = playlistState.suggestion
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SonoraMintAccent.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, SonoraMintAccent.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = s.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SonoraMintAccent,
                                    )
                                    Text(
                                        text = s.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SonoraTextPrimary,
                                    )
                                    if (s.recommendedEqTip.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "EQ sugerido: ${s.recommendedEqTip}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SonoraTextSecondary,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Button(
                                        onClick = { onSaveSmartPlaylist(s) },
                                        enabled = s.matchedTrackIds.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SonoraMintAccent,
                                            contentColor = Color(0xFF0A140F),
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 44.dp)
                                            .testTag("ai_save_playlist_button"),
                                    ) {
                                        Text(
                                            text = if (s.matchedTrackIds.isNotEmpty()) {
                                                "Guardar lista (${s.matchedTrackIds.size} canciones)"
                                            } else "Sin coincidencias en tu biblioteca",
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = SonoraDivider)
            Spacer(modifier = Modifier.height(14.dp))

            // Section 2: Quick Actions & Streaming Assistant
            Text(
                text = "Consultas rápidas",
                style = MaterialTheme.typography.titleMedium,
                color = SonoraTextPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAnalyzeStats,
                    colors = ButtonDefaults.buttonColors(containerColor = SonoraSurfacePill),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_analyze_stats_button"),
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = SonoraMintAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mi escucha", color = SonoraTextPrimary, maxLines = 1)
                }

                Button(
                    onClick = onAnalyzeCurrentTrack,
                    enabled = currentTrack != null,
                    colors = ButtonDefaults.buttonColors(containerColor = SonoraSurfacePill),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_analyze_track_button"),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = SonoraIndigoBadge)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pista actual", color = SonoraTextPrimary, maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = userInput,
                    onValueChange = { userInput = it },
                    placeholder = { Text("Pregunta sobre música, EQ o artistas…", color = SonoraTextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SonoraIndigoBadge,
                        unfocusedBorderColor = SonoraSurfacePillBorder,
                        focusedTextColor = SonoraTextPrimary,
                        unfocusedTextColor = SonoraTextPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input"),
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        onAskPrompt(userInput)
                        userInput = ""
                    },
                    enabled = userInput.isNotBlank() && assistantState !is AiTextUiState.Loading,
                    modifier = Modifier.testTag("ai_prompt_send"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = "Enviar pregunta",
                        tint = SonoraMintAccent,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            when (assistantState) {
                AiTextUiState.Idle -> Unit
                AiTextUiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = SonoraIndigoBadge,
                        )
                        Text(
                            text = "Pensando…",
                            style = MaterialTheme.typography.bodySmall,
                            color = SonoraTextSecondary,
                        )
                    }
                }
                is AiTextUiState.Streaming -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SonoraSurfaceCard,
                        border = BorderStroke(1.dp, SonoraDivider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = assistantState.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SonoraTextPrimary,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                is AiTextUiState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SonoraSurfaceCard,
                        border = BorderStroke(1.dp, SonoraIndigoBadge.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = assistantState.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SonoraTextPrimary,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                is AiTextUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SonoraCoralAlert.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, SonoraCoralAlert.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = assistantState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraCoralAlert,
                            )
                            androidx.compose.material3.TextButton(
                                onClick = onRetryAssistant,
                                modifier = Modifier.testTag("ai_assistant_retry"),
                            ) {
                                Text("Reintentar", color = SonoraMintAccent)
                            }
                        }
                    }
                }
            }
        }
    }
}
