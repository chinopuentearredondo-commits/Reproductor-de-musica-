package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.connections.ConnectionProvider
import com.example.connections.ConnectionsUiState
import com.example.connections.ExternalPlaylist
import com.example.connections.YtdlnisMediaType
import com.example.data.AudioTrack
import com.example.ui.components.SonoraCategoryBadge
import com.example.ui.theme.SonoraSpotifyGreen
import com.example.ui.theme.SonoraTextPrimary
import com.example.ui.theme.SonoraTextSecondary
import com.example.ui.theme.SonoraYouTubeRed

/**
 * Dedicated Conexiones sub-screen opened from Settings (or automatically when a
 * YouTube/Spotify link is shared into Music 3000 or an OAuth redirect arrives).
 */
@Composable
fun ConnectionsScreen(
    state: ConnectionsUiState,
    localTracks: List<AudioTrack>,
    onBack: () -> Unit,
    onRefreshEnvironment: () -> Unit,
    onSubmitManualUrl: (String) -> Boolean,
    onDismissPendingLink: () -> Unit,
    onRemoveHistoryEntry: (String) -> Unit,
    onClearHistory: () -> Unit,
    onSaveClientId: (ConnectionProvider, String) -> Unit,
    onCopyRedirectUri: (String) -> Unit,
    onConnectProvider: (ConnectionProvider) -> Unit,
    onDisconnectProvider: (ConnectionProvider) -> Unit,
    onRefreshPlaylists: (ConnectionProvider) -> Unit,
    onSelectPlaylist: (ConnectionProvider, ExternalPlaylist) -> Unit,
    onBackToPlaylists: (ConnectionProvider) -> Unit,
    onSelectYtdlnisType: (YtdlnisMediaType) -> Unit,
    onToggleYtdlnisBackground: (Boolean) -> Unit,
    onSendToYtdlnis: (url: String, title: String?, type: YtdlnisMediaType) -> Unit,
    onOpenExternal: (url: String, provider: ConnectionProvider) -> Unit,
    onOpenYtdlnisGitHub: () -> Unit,
    onRescanLibrary: () -> Unit,
    onPlayLocalTrack: (AudioTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        onRefreshEnvironment()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("connections_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 152.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header with Back arrow
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("connections_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_connections),
                        tint = SonoraTextPrimary,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                SonoraCategoryBadge(size = 42.dp, icon = Icons.Outlined.Hub)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.connections_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SonoraTextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.connections_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = SonoraTextSecondary,
                    )
                }
            }
        }

        // 1. Incoming shared links inbox + manual paste + recent history
        item {
            SharedLinksInboxCard(
                pendingLink = state.pendingSharedLink,
                history = state.sharedHistory,
                localTracks = localTracks,
                ytdlnisInstalled = state.ytdlnisInstalled,
                onSubmitUrl = onSubmitManualUrl,
                onDismissPending = onDismissPendingLink,
                onSendToYtdlnis = onSendToYtdlnis,
                onOpenExternal = onOpenExternal,
                onPlayLocal = onPlayLocalTrack,
                onRemoveHistory = onRemoveHistoryEntry,
                onClearHistory = onClearHistory,
            )
        }

        // 2. Spotify OAuth2 PKCE
        item {
            OAuthProviderCard(
                state = state.spotify,
                accentColor = SonoraSpotifyGreen,
                helperHint = "Crea una app en Spotify Developer Dashboard, registra la Redirect URI de abajo y pega tu Client ID público (sin Client Secret).",
                localTracks = localTracks,
                ytdlnisInstalled = state.ytdlnisInstalled,
                onSaveClientId = { onSaveClientId(ConnectionProvider.SPOTIFY, it) },
                onCopyRedirectUri = onCopyRedirectUri,
                onConnect = { onConnectProvider(ConnectionProvider.SPOTIFY) },
                onDisconnect = { onDisconnectProvider(ConnectionProvider.SPOTIFY) },
                onRefreshPlaylists = { onRefreshPlaylists(ConnectionProvider.SPOTIFY) },
                onSelectPlaylist = { onSelectPlaylist(ConnectionProvider.SPOTIFY, it) },
                onBackToPlaylists = { onBackToPlaylists(ConnectionProvider.SPOTIFY) },
                onSendToYtdlnis = onSendToYtdlnis,
                onOpenExternal = { url -> onOpenExternal(url, ConnectionProvider.SPOTIFY) },
                onPlayLocal = onPlayLocalTrack,
            )
        }

        // 3. YouTube OAuth2 PKCE
        item {
            OAuthProviderCard(
                state = state.youtube,
                accentColor = SonoraYouTubeRed,
                helperHint = "En Google Cloud Console activa YouTube Data API v3, crea un cliente OAuth con la Redirect URI de abajo y pega tu Client ID.",
                localTracks = localTracks,
                ytdlnisInstalled = state.ytdlnisInstalled,
                onSaveClientId = { onSaveClientId(ConnectionProvider.YOUTUBE, it) },
                onCopyRedirectUri = onCopyRedirectUri,
                onConnect = { onConnectProvider(ConnectionProvider.YOUTUBE) },
                onDisconnect = { onDisconnectProvider(ConnectionProvider.YOUTUBE) },
                onRefreshPlaylists = { onRefreshPlaylists(ConnectionProvider.YOUTUBE) },
                onSelectPlaylist = { onSelectPlaylist(ConnectionProvider.YOUTUBE, it) },
                onBackToPlaylists = { onBackToPlaylists(ConnectionProvider.YOUTUBE) },
                onSendToYtdlnis = onSendToYtdlnis,
                onOpenExternal = { url -> onOpenExternal(url, ConnectionProvider.YOUTUBE) },
                onPlayLocal = onPlayLocalTrack,
            )
        }

        // 4. YTDLnis external connector
        item {
            YtdlnisConfigCard(
                installed = state.ytdlnisInstalled,
                prefs = state.ytdlnisPrefs,
                onSelectDefaultType = onSelectYtdlnisType,
                onToggleBackground = onToggleYtdlnisBackground,
                onRescanLibrary = onRescanLibrary,
                onOpenGitHub = onOpenYtdlnisGitHub,
            )
        }
    }
}
