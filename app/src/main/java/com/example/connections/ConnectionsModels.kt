package com.example.connections

enum class ConnectionProvider(val displayName: String) {
    SPOTIFY("Spotify"),
    YOUTUBE("YouTube"),
    OTHER("Enlace web"),
}

enum class YtdlnisMediaType(
    val intentValue: String,
    val label: String,
) {
    AUDIO("audio", "Solo Audio"),
    VIDEO("video", "Video"),
}

data class YtdlnisPreferences(
    val defaultMediaType: YtdlnisMediaType = YtdlnisMediaType.AUDIO,
    val backgroundDownload: Boolean = false,
)

enum class OAuthStatus {
    DISCONNECTED,
    AUTHORIZING,
    CONNECTED,
    ERROR,
}

data class OAuthTokens(
    val accessToken: String,
    val refreshToken: String? = null,
    val expiresAtMs: Long = 0L,
    val displayName: String? = null,
) {
    fun isExpired(skewMs: Long = 60_000L): Boolean {
        return expiresAtMs > 0L && System.currentTimeMillis() + skewMs >= expiresAtMs
    }
}

data class PendingPkceSession(
    val provider: ConnectionProvider,
    val state: String,
    val codeVerifier: String,
    val clientId: String,
    val createdAtMs: Long,
)

data class ExternalPlaylist(
    val id: String,
    val provider: ConnectionProvider,
    val title: String,
    val itemCount: Int,
    val imageUrl: String? = null,
    val externalUrl: String,
)

data class ExternalMediaItem(
    val id: String,
    val provider: ConnectionProvider,
    val title: String,
    val artistOrChannel: String,
    val durationMs: Long = 0L,
    val imageUrl: String? = null,
    val externalUrl: String,
)

data class SharedLinkEntry(
    val id: String,
    val url: String,
    val title: String? = null,
    val provider: ConnectionProvider,
    val receivedAtMs: Long,
    val lastSentType: YtdlnisMediaType? = null,
)

data class ProviderUiState(
    val provider: ConnectionProvider,
    val status: OAuthStatus = OAuthStatus.DISCONNECTED,
    val clientId: String = "",
    val displayName: String? = null,
    val errorMessage: String? = null,
    val isLoadingPlaylists: Boolean = false,
    val isLoadingItems: Boolean = false,
    val playlists: List<ExternalPlaylist> = emptyList(),
    val selectedPlaylist: ExternalPlaylist? = null,
    val items: List<ExternalMediaItem> = emptyList(),
)

data class ConnectionsUiState(
    val spotify: ProviderUiState = ProviderUiState(provider = ConnectionProvider.SPOTIFY),
    val youtube: ProviderUiState = ProviderUiState(provider = ConnectionProvider.YOUTUBE),
    val ytdlnisInstalled: Boolean = false,
    val ytdlnisPrefs: YtdlnisPreferences = YtdlnisPreferences(),
    val pendingSharedLink: SharedLinkEntry? = null,
    val sharedHistory: List<SharedLinkEntry> = emptyList(),
)
