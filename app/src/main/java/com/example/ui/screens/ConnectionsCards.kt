package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.connections.ConnectionProvider
import com.example.connections.ExternalMediaItem
import com.example.connections.ExternalPlaylist
import com.example.connections.OAuthPkceHelper
import com.example.connections.OAuthStatus
import com.example.connections.ProviderUiState
import com.example.connections.SharedLinkEntry
import com.example.connections.YtdlnisConnector
import com.example.connections.YtdlnisMediaType
import com.example.connections.YtdlnisPreferences
import com.example.data.AudioTrack
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.SonoraCoralAlert
import com.example.ui.theme.SonoraDivider
import com.example.ui.theme.SonoraIndigoBadge
import com.example.ui.theme.SonoraMintAccent
import com.example.ui.theme.SonoraOnAccentDark
import com.example.ui.theme.SonoraSpotifyGreen
import com.example.ui.theme.SonoraSurfaceCard
import com.example.ui.theme.SonoraSurfacePill
import com.example.ui.theme.SonoraSurfacePillBorder
import com.example.ui.theme.SonoraTextMuted
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import com.example.ui.theme.SonoraYouTubeRed

@Composable
internal fun SharedLinksInboxCard(
    pendingLink: SharedLinkEntry?,
    history: List<SharedLinkEntry>,
    localTracks: List<AudioTrack>,
    ytdlnisInstalled: Boolean,
    onSubmitUrl: (String) -> Boolean,
    onDismissPending: () -> Unit,
    onSendToYtdlnis: (url: String, title: String?, type: YtdlnisMediaType) -> Unit,
    onOpenExternal: (url: String, provider: ConnectionProvider) -> Unit,
    onPlayLocal: (AudioTrack) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    var manualInput by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SonoraSurfaceCard.copy(alpha = 0.94f),
        border = BorderStroke(
            1.dp,
            if (pendingLink != null) SonoraMintAccent.copy(alpha = 0.65f) else SonoraDivider,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(SonoraMintAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = SonoraMintAccent,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bandeja de enlaces compartidos",
                        style = MaterialTheme.typography.titleMedium,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = "Comparte desde YouTube o Spotify hacia Music 3000 o pega una URL",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                    )
                }
            }

            if (pendingLink != null) {
                Spacer(modifier = Modifier.height(12.dp))
                SharedLinkActionCard(
                    entry = pendingLink,
                    localMatch = remember(pendingLink.title, localTracks) {
                        YtdlnisConnector.findBestLocalMatch(pendingLink.title, null, localTracks)
                    },
                    highlighted = true,
                    ytdlnisInstalled = ytdlnisInstalled,
                    onSendAudio = { onSendToYtdlnis(pendingLink.url, pendingLink.title, YtdlnisMediaType.AUDIO) },
                    onSendVideo = { onSendToYtdlnis(pendingLink.url, pendingLink.title, YtdlnisMediaType.VIDEO) },
                    onOpenExternal = { onOpenExternal(pendingLink.url, pendingLink.provider) },
                    onPlayLocal = onPlayLocal,
                    onDismissOrRemove = onDismissPending,
                    dismissLabel = "Ocultar",
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = manualInput,
                    onValueChange = { manualInput = it },
                    placeholder = {
                        Text(
                            text = "Pega un enlace de YouTube o Spotify",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SonoraMintAccent,
                        unfocusedBorderColor = SonoraSurfacePillBorder,
                        focusedTextColor = SonoraTextPrimary,
                        unfocusedTextColor = SonoraTextPrimary,
                        focusedContainerColor = SonoraSurfacePill.copy(alpha = 0.6f),
                        unfocusedContainerColor = SonoraSurfacePill.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("connections_manual_url_input"),
                )
                Button(
                    onClick = {
                        if (onSubmitUrl(manualInput)) {
                            manualInput = ""
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SonoraMintAccent,
                        contentColor = SonoraOnAccentDark,
                    ),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("connections_add_url_button"),
                ) {
                    Text("Cargar", fontWeight = FontWeight.Bold)
                }
            }

            val recentItems = history.filterNot { it.id == pendingLink?.id }.take(6)
            if (recentItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Historial reciente (${history.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = SonoraTextSecondary,
                    )
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("connections_clear_history_button"),
                    ) {
                        Text("Limpiar", color = SonoraTextMuted)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentItems.forEach { entry ->
                        SharedLinkActionCard(
                            entry = entry,
                            localMatch = remember(entry.title, localTracks) {
                                YtdlnisConnector.findBestLocalMatch(entry.title, null, localTracks)
                            },
                            highlighted = false,
                            ytdlnisInstalled = ytdlnisInstalled,
                            onSendAudio = { onSendToYtdlnis(entry.url, entry.title, YtdlnisMediaType.AUDIO) },
                            onSendVideo = { onSendToYtdlnis(entry.url, entry.title, YtdlnisMediaType.VIDEO) },
                            onOpenExternal = { onOpenExternal(entry.url, entry.provider) },
                            onPlayLocal = onPlayLocal,
                            onDismissOrRemove = { onRemoveHistory(entry.id) },
                            dismissLabel = "Eliminar",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SharedLinkActionCard(
    entry: SharedLinkEntry,
    localMatch: AudioTrack?,
    highlighted: Boolean,
    ytdlnisInstalled: Boolean,
    onSendAudio: () -> Unit,
    onSendVideo: () -> Unit,
    onOpenExternal: () -> Unit,
    onPlayLocal: (AudioTrack) -> Unit,
    onDismissOrRemove: () -> Unit,
    dismissLabel: String,
) {
    val accent = when (entry.provider) {
        ConnectionProvider.SPOTIFY -> SonoraSpotifyGreen
        ConnectionProvider.YOUTUBE -> SonoraYouTubeRed
        ConnectionProvider.OTHER -> SonoraIndigoBadge
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) accent.copy(alpha = 0.12f) else SonoraSurfacePill.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, if (highlighted) accent.copy(alpha = 0.55f) else SonoraSurfacePillBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.2f),
                ) {
                    Text(
                        text = if (highlighted) "Nuevo · ${entry.provider.displayName}" else entry.provider.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                entry.lastSentType?.let { sentType ->
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Enviado: ${sentType.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SonoraMintAccent,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDismissOrRemove) {
                    Icon(
                        imageVector = if (highlighted) Icons.Rounded.Close else Icons.Outlined.DeleteOutline,
                        contentDescription = dismissLabel,
                        tint = SonoraTextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (!entry.title.isNullOrBlank()) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = SonoraTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = entry.url,
                style = MaterialTheme.typography.bodySmall,
                color = SonoraTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onSendAudio,
                    enabled = ytdlnisInstalled,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SonoraMintAccent,
                        contentColor = SonoraOnAccentDark,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Audiotrack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Audio", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSendVideo,
                    enabled = ytdlnisInstalled,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.VideoLibrary, contentDescription = null, tint = SonoraTextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Video", color = SonoraTextPrimary, maxLines = 1)
                }
                IconButton(
                    onClick = onOpenExternal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(SonoraSurfaceCard),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_external_link),
                        tint = SonoraTextPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (localMatch != null) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onPlayLocal(localMatch) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SonoraMintAccent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = SonoraMintAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ya está local: ${localMatch.title}",
                        color = SonoraMintAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun OAuthProviderCard(
    state: ProviderUiState,
    accentColor: Color,
    helperHint: String,
    localTracks: List<AudioTrack>,
    ytdlnisInstalled: Boolean,
    onSaveClientId: (String) -> Unit,
    onCopyRedirectUri: (String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRefreshPlaylists: () -> Unit,
    onSelectPlaylist: (ExternalPlaylist) -> Unit,
    onBackToPlaylists: () -> Unit,
    onSendToYtdlnis: (url: String, title: String?, type: YtdlnisMediaType) -> Unit,
    onOpenExternal: (url: String) -> Unit,
    onPlayLocal: (AudioTrack) -> Unit,
) {
    var clientIdDraft by remember(state.provider, state.clientId) { mutableStateOf(state.clientId) }
    val redirectUri = remember(state.provider) { OAuthPkceHelper.redirectUriFor(state.provider) }
    val isConnected = state.status == OAuthStatus.CONNECTED
    val isAuthorizing = state.status == OAuthStatus.AUTHORIZING
    val tagPrefix = state.provider.name.lowercase()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SonoraSurfaceCard.copy(alpha = 0.94f),
        border = BorderStroke(
            1.dp,
            if (isConnected) accentColor.copy(alpha = 0.58f) else SonoraDivider,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.provider == ConnectionProvider.SPOTIFY) {
                            Icons.Rounded.MusicNote
                        } else {
                            Icons.Rounded.PlayCircle
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.provider.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = when (state.status) {
                            OAuthStatus.CONNECTED -> "Conectado${state.displayName?.let { " · $it" }.orEmpty()}"
                            OAuthStatus.AUTHORIZING -> "Esperando autorización en el navegador…"
                            OAuthStatus.ERROR -> "Error de conexión"
                            OAuthStatus.DISCONNECTED -> "Sin conectar (OAuth2 PKCE)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = when (state.status) {
                            OAuthStatus.CONNECTED -> accentColor
                            OAuthStatus.ERROR -> SonoraCoralAlert
                            else -> SonoraTextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isConnected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Conectado",
                        tint = accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                } else if (isAuthorizing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = accentColor,
                        strokeWidth = 2.5.dp,
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SonoraCoralAlert.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SonoraCoralAlert.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = SonoraCoralAlert,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = SonoraTextPrimary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!isConnected) {
                Text(
                    text = helperHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = SonoraTextSecondary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = clientIdDraft,
                    onValueChange = {
                        clientIdDraft = it
                        onSaveClientId(it)
                    },
                    label = { Text("Client ID público de ${state.provider.displayName}") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = SonoraSurfacePillBorder,
                        focusedTextColor = SonoraTextPrimary,
                        unfocusedTextColor = SonoraTextPrimary,
                        focusedLabelColor = accentColor,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${tagPrefix}_client_id_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SonoraSurfacePill.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Redirect URI",
                                style = MaterialTheme.typography.labelSmall,
                                color = SonoraTextMuted,
                            )
                            Text(
                                text = redirectUri,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = SonoraTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onCopyRedirectUri(redirectUri) },
                            modifier = Modifier.testTag("${tagPrefix}_copy_redirect_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_redirect_uri),
                                tint = accentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSaveClientId(clientIdDraft)
                        onConnect()
                    },
                    enabled = !isAuthorizing,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = SonoraOnAccentDark,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}_connect_button"),
                ) {
                    Text(
                        text = if (isAuthorizing) "Abriendo navegador…" else "Conectar con ${state.provider.displayName}",
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                // Connected controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onRefreshPlaylists,
                        enabled = !state.isLoadingPlaylists,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_refresh_button"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Actualizar listas", color = accentColor, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onDisconnect,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_disconnect_button"),
                    ) {
                        Text("Desconectar", color = SonoraTextSecondary, maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val selectedPlaylist = state.selectedPlaylist
                if (selectedPlaylist == null) {
                    when {
                        state.isLoadingPlaylists -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(color = accentColor, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Cargando listas…", style = MaterialTheme.typography.bodySmall, color = SonoraTextSecondary)
                            }
                        }
                        state.playlists.isEmpty() -> {
                            Text(
                                text = "No se encontraron listas todavía. Pulsa «Actualizar listas».",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextMuted,
                            )
                        }
                        else -> {
                            Text(
                                text = "Tus listas (${state.playlists.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = SonoraTextSecondary,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.playlists.forEach { playlist ->
                                    ExternalPlaylistRow(
                                        playlist = playlist,
                                        accentColor = accentColor,
                                        onClick = { onSelectPlaylist(playlist) },
                                        onOpenExternal = { onOpenExternal(playlist.externalUrl) },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBackToPlaylists) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Volver a listas",
                                tint = SonoraTextPrimary,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedPlaylist.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SonoraTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${selectedPlaylist.itemCount} elementos",
                                style = MaterialTheme.typography.labelSmall,
                                color = SonoraTextSecondary,
                            )
                        }
                        IconButton(onClick = { onOpenExternal(selectedPlaylist.externalUrl) }) {
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = stringResource(R.string.cd_open_external_link),
                                tint = accentColor,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    when {
                        state.isLoadingItems -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(color = accentColor, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Cargando contenido…", style = MaterialTheme.typography.bodySmall, color = SonoraTextSecondary)
                            }
                        }
                        state.items.isEmpty() -> {
                            Text(
                                text = "Esta lista no tiene elementos visibles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SonoraTextMuted,
                            )
                        }
                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.items.forEach { item ->
                                    ExternalMediaItemRow(
                                        item = item,
                                        accentColor = accentColor,
                                        localMatch = remember(item.title, item.artistOrChannel, localTracks) {
                                            YtdlnisConnector.findBestLocalMatch(item.title, item.artistOrChannel, localTracks)
                                        },
                                        ytdlnisInstalled = ytdlnisInstalled,
                                        onSendAudio = { onSendToYtdlnis(item.externalUrl, item.title, YtdlnisMediaType.AUDIO) },
                                        onSendVideo = { onSendToYtdlnis(item.externalUrl, item.title, YtdlnisMediaType.VIDEO) },
                                        onOpenExternal = { onOpenExternal(item.externalUrl) },
                                        onPlayLocal = onPlayLocal,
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

@Composable
private fun ExternalPlaylistRow(
    playlist: ExternalPlaylist,
    accentColor: Color,
    onClick: () -> Unit,
    onOpenExternal: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SonoraSurfacePill.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!playlist.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = playlist.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = accentColor)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = SonoraTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${playlist.itemCount} elementos",
                    style = MaterialTheme.typography.labelSmall,
                    color = SonoraTextSecondary,
                )
            }
            IconButton(onClick = onOpenExternal) {
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = stringResource(R.string.cd_open_external_link),
                    tint = SonoraTextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ExternalMediaItemRow(
    item: ExternalMediaItem,
    accentColor: Color,
    localMatch: AudioTrack?,
    ytdlnisInstalled: Boolean,
    onSendAudio: () -> Unit,
    onSendVideo: () -> Unit,
    onOpenExternal: () -> Unit,
    onPlayLocal: (AudioTrack) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SonoraSurfacePill.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, SonoraSurfacePillBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!item.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SonoraTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(item.artistOrChannel)
                            if (item.durationMs > 0L) {
                                append(" · ")
                                append(formatDurationMs(item.durationMs))
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SonoraTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onOpenExternal) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_external_link),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onSendAudio,
                    enabled = ytdlnisInstalled,
                    label = { Text("Audio", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Outlined.Audiotrack, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SonoraSurfaceCard,
                        labelColor = SonoraTextPrimary,
                        iconColor = SonoraMintAccent,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                FilterChip(
                    selected = false,
                    onClick = onSendVideo,
                    enabled = ytdlnisInstalled,
                    label = { Text("Video", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Outlined.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SonoraSurfaceCard,
                        labelColor = SonoraTextPrimary,
                        iconColor = SonoraIndigoBadge,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                if (localMatch != null) {
                    FilterChip(
                        selected = true,
                        onClick = { onPlayLocal(localMatch) },
                        label = { Text("Local", maxLines = 1) },
                        leadingIcon = { Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SonoraMintAccent.copy(alpha = 0.22f),
                            selectedLabelColor = SonoraMintAccent,
                            selectedLeadingIconColor = SonoraMintAccent,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun YtdlnisConfigCard(
    installed: Boolean,
    prefs: YtdlnisPreferences,
    onSelectDefaultType: (YtdlnisMediaType) -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onRescanLibrary: () -> Unit,
    onOpenGitHub: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SonoraSurfaceCard.copy(alpha = 0.94f),
        border = BorderStroke(
            1.dp,
            if (installed) SonoraMintAccent.copy(alpha = 0.52f) else SonoraDivider,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (installed) SonoraMintAccent.copy(alpha = 0.18f) else SonoraSurfacePill,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = if (installed) SonoraMintAccent else SonoraTextSecondary,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "YTDLnis (app externa)",
                        style = MaterialTheme.typography.titleMedium,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = if (installed) "Detectado y listo para recibir enlaces"
                        else "No instalado en este dispositivo",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (installed) SonoraMintAccent else SonoraTextSecondary,
                    )
                }
                if (installed) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "YTDLnis instalado",
                        tint = SonoraMintAccent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Formato predeterminado",
                style = MaterialTheme.typography.labelLarge,
                color = SonoraTextSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YtdlnisMediaType.entries.forEach { type ->
                    val active = prefs.defaultMediaType == type
                    FilterChip(
                        selected = active,
                        onClick = { onSelectDefaultType(type) },
                        label = { Text(type.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SonoraSurfacePill,
                            labelColor = SonoraTextPrimary,
                            selectedContainerColor = SonoraMintAccent.copy(alpha = 0.24f),
                            selectedLabelColor = SonoraMintAccent,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ytdlnis_type_${type.intentValue}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Descargar en segundo plano",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = if (prefs.backgroundDownload) "Envía con BACKGROUND=true sin abrir el diálogo"
                        else "Abre la tarjeta de confirmación en YTDLnis",
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextMuted,
                    )
                }
                Switch(
                    checked = prefs.backgroundDownload,
                    onCheckedChange = onToggleBackground,
                    modifier = Modifier.testTag("ytdlnis_background_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SonoraTextPrimary,
                        checkedTrackColor = SonoraMintAccent.copy(alpha = 0.7f),
                    ),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            if (!installed) {
                Button(
                    onClick = onOpenGitHub,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SonoraIndigoBadge,
                        contentColor = SonoraTextPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("ytdlnis_open_github_button"),
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Abrir página oficial de YTDLnis (GitHub)")
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            OutlinedButton(
                onClick = onRescanLibrary,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SonoraSurfacePillBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("ytdlnis_rescan_button"),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = SonoraMintAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reescanear biblioteca tras descargar", color = SonoraTextPrimary)
            }
        }
    }
}
