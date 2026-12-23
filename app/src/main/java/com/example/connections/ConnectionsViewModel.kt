package com.example.connections

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class ConnectionsViewModel(
    private val appContext: Context,
    private val repository: ConnectionsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<ConnectionsUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _openConnectionsRequested = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val openConnectionsRequested: SharedFlow<Unit> = _openConnectionsRequested.asSharedFlow()

    private var lastHandledIntentFingerprint: String? = null

    private fun buildInitialState(): ConnectionsUiState {
        val spotifyId = repository.loadClientId(ConnectionProvider.SPOTIFY)
        val youtubeId = repository.loadClientId(ConnectionProvider.YOUTUBE)
        val spotifyTokens = repository.loadTokens(ConnectionProvider.SPOTIFY)
        val youtubeTokens = repository.loadTokens(ConnectionProvider.YOUTUBE)
        return ConnectionsUiState(
            spotify = ProviderUiState(
                provider = ConnectionProvider.SPOTIFY,
                clientId = spotifyId,
                status = if (spotifyTokens != null) OAuthStatus.CONNECTED else OAuthStatus.DISCONNECTED,
                displayName = spotifyTokens?.displayName,
            ),
            youtube = ProviderUiState(
                provider = ConnectionProvider.YOUTUBE,
                clientId = youtubeId,
                status = if (youtubeTokens != null) OAuthStatus.CONNECTED else OAuthStatus.DISCONNECTED,
                displayName = youtubeTokens?.displayName,
            ),
            ytdlnisInstalled = YtdlnisConnector.isYtdlnisInstalled(appContext),
            ytdlnisPrefs = repository.loadYtdlnisPrefs(),
            sharedHistory = repository.loadSharedHistory(),
        )
    }

    fun refreshEnvironment() {
        val installed = YtdlnisConnector.isYtdlnisInstalled(appContext)
        _uiState.update { it.copy(ytdlnisInstalled = installed) }
    }

    fun loadInitialPlaylistsIfConnected() {
        val state = _uiState.value
        if (state.spotify.status == OAuthStatus.CONNECTED && state.spotify.playlists.isEmpty() && !state.spotify.isLoadingPlaylists) {
            refreshPlaylists(ConnectionProvider.SPOTIFY)
        }
        if (state.youtube.status == OAuthStatus.CONNECTED && state.youtube.playlists.isEmpty() && !state.youtube.isLoadingPlaylists) {
            refreshPlaylists(ConnectionProvider.YOUTUBE)
        }
    }

    /**
     * Handles incoming ACTION_SEND (text/plain) links and OAuth2 redirect callbacks.
     * Returns true if the intent targeted Connections and should open the Connections screen.
     */
    fun handleIncomingIntent(intent: Intent?): Boolean {
        intent ?: return false
        val action = intent.action ?: return false

        // Deduplicate repeated delivery of the exact same intent instance data
        val fingerprint = when (action) {
            Intent.ACTION_VIEW -> "${action}|${intent.dataString}"
            Intent.ACTION_SEND -> "${action}|${intent.getStringExtra(Intent.EXTRA_TEXT)}"
            else -> return false
        }
        if (fingerprint == lastHandledIntentFingerprint) return false

        if (action == Intent.ACTION_VIEW && OAuthPkceHelper.isOAuthCallbackUri(intent.data)) {
            lastHandledIntentFingerprint = fingerprint
            val uri = intent.data ?: return false
            handleOAuthCallback(OAuthPkceHelper.parseCallbackUri(uri))
            _openConnectionsRequested.tryEmit(Unit)
            return true
        }

        if (action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val raw = intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
            val url = YtdlnisConnector.extractFirstHttpUrl(raw)
            if (url != null) {
                lastHandledIntentFingerprint = fingerprint
                val title = YtdlnisConnector.extractShareTitle(raw, url)
                val entry = addOrPromoteSharedLink(url = url, title = title, setAsPending = true)
                _messages.tryEmit("Enlace recibido de ${entry.provider.displayName}")
                _openConnectionsRequested.tryEmit(Unit)
                return true
            }
        }
        return false
    }

    fun submitManualLink(rawInput: String): Boolean {
        val url = YtdlnisConnector.extractFirstHttpUrl(rawInput)
        if (url == null) {
            _messages.tryEmit("Pega un enlace válido de YouTube, Spotify o web (https://…)")
            return false
        }
        val title = YtdlnisConnector.extractShareTitle(rawInput, url)
        addOrPromoteSharedLink(url = url, title = title, setAsPending = true)
        return true
    }

    fun dismissPendingLink() {
        _uiState.update { it.copy(pendingSharedLink = null) }
    }

    fun removeHistoryEntry(id: String) {
        val updated = _uiState.value.sharedHistory.filterNot { it.id == id }
        repository.saveSharedHistory(updated)
        _uiState.update {
            it.copy(
                sharedHistory = updated,
                pendingSharedLink = it.pendingSharedLink?.takeUnless { p -> p.id == id },
            )
        }
    }

    fun clearHistory() {
        repository.saveSharedHistory(emptyList())
        _uiState.update { it.copy(sharedHistory = emptyList(), pendingSharedLink = null) }
        _messages.tryEmit("Historial de enlaces vaciado")
    }

    fun setYtdlnisDefaultType(type: YtdlnisMediaType) {
        val updated = _uiState.value.ytdlnisPrefs.copy(defaultMediaType = type)
        repository.saveYtdlnisPrefs(updated)
        _uiState.update { it.copy(ytdlnisPrefs = updated) }
    }

    fun setYtdlnisBackground(enabled: Boolean) {
        val updated = _uiState.value.ytdlnisPrefs.copy(backgroundDownload = enabled)
        repository.saveYtdlnisPrefs(updated)
        _uiState.update { it.copy(ytdlnisPrefs = updated) }
    }

    fun sendLinkToYtdlnis(
        context: Context,
        url: String,
        title: String? = null,
        mediaType: YtdlnisMediaType = _uiState.value.ytdlnisPrefs.defaultMediaType,
        background: Boolean = _uiState.value.ytdlnisPrefs.backgroundDownload,
    ): ExternalLaunchResult {
        val result = YtdlnisConnector.sendToYtdlnis(context, url, mediaType, background)
        when (result) {
            is ExternalLaunchResult.Launched -> {
                markLinkSent(url, title, mediaType)
                _messages.tryEmit(
                    if (background) "Enviado a YTDLnis en segundo plano (${mediaType.label})"
                    else "Abriendo YTDLnis (${mediaType.label})…",
                )
            }
            is ExternalLaunchResult.Failed -> {
                _messages.tryEmit(result.message)
            }
        }
        return result
    }

    fun saveClientId(provider: ConnectionProvider, clientId: String) {
        val trimmed = clientId.trim()
        repository.saveClientId(provider, trimmed)
        updateProvider(provider) { it.copy(clientId = trimmed, errorMessage = null) }
    }

    fun buildAuthorizationIntent(provider: ConnectionProvider): Intent? {
        val clientId = providerState(provider).clientId.trim()
        if (clientId.isBlank()) {
            val msg = "Ingresa tu Client ID público de ${provider.displayName} antes de conectar."
            updateProvider(provider) { it.copy(status = OAuthStatus.ERROR, errorMessage = msg) }
            _messages.tryEmit(msg)
            return null
        }
        repository.saveClientId(provider, clientId)
        val verifier = OAuthPkceHelper.generateCodeVerifier()
        val state = OAuthPkceHelper.generateState()
        val challenge = OAuthPkceHelper.computeCodeChallengeS256(verifier)
        repository.savePendingPkce(
            PendingPkceSession(
                provider = provider,
                state = state,
                codeVerifier = verifier,
                clientId = clientId,
                createdAtMs = System.currentTimeMillis(),
            ),
        )
        updateProvider(provider) { it.copy(status = OAuthStatus.AUTHORIZING, errorMessage = null) }
        val authUri = OAuthPkceHelper.buildAuthorizationUri(
            provider = provider,
            clientId = clientId,
            state = state,
            codeChallenge = challenge,
        )
        return Intent(Intent.ACTION_VIEW, authUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun handleOAuthCallback(result: OAuthCallbackResult) {
        when (result) {
            is OAuthCallbackResult.Failure -> {
                repository.clearPendingPkce()
                result.provider?.let { p ->
                    updateProvider(p) { it.copy(status = OAuthStatus.ERROR, errorMessage = result.message) }
                }
                _messages.tryEmit(result.message)
            }
            is OAuthCallbackResult.Success -> {
                val pending = repository.loadPendingPkce()
                repository.clearPendingPkce()
                if (pending == null ||
                    pending.provider != result.provider ||
                    pending.state != result.state ||
                    System.currentTimeMillis() - pending.createdAtMs > PKCE_MAX_AGE_MS
                ) {
                    val msg = "No se pudo verificar la sesión OAuth (seguridad). Intenta conectar de nuevo."
                    updateProvider(result.provider) { it.copy(status = OAuthStatus.ERROR, errorMessage = msg) }
                    _messages.tryEmit(msg)
                    return
                }
                exchangeCode(pending, result.code)
            }
        }
    }

    private fun exchangeCode(pending: PendingPkceSession, code: String) {
        updateProvider(pending.provider) { it.copy(status = OAuthStatus.AUTHORIZING, errorMessage = null) }
        viewModelScope.launch {
            when (
                val tokenRes = SpotifyYouTubeApi.exchangeCodeForTokens(
                    provider = pending.provider,
                    clientId = pending.clientId,
                    code = code,
                    codeVerifier = pending.codeVerifier,
                )
            ) {
                is ApiResult.Err -> {
                    updateProvider(pending.provider) {
                        it.copy(status = OAuthStatus.ERROR, errorMessage = tokenRes.message)
                    }
                    _messages.tryEmit(tokenRes.message)
                }
                is ApiResult.Ok -> {
                    val displayName = if (pending.provider == ConnectionProvider.SPOTIFY) {
                        SpotifyYouTubeApi.fetchSpotifyProfileName(tokenRes.value.accessToken)
                    } else {
                        "Cuenta de Google"
                    }
                    val saved = tokenRes.value.copy(displayName = displayName)
                    repository.saveTokens(pending.provider, saved)
                    updateProvider(pending.provider) {
                        it.copy(
                            status = OAuthStatus.CONNECTED,
                            displayName = displayName,
                            errorMessage = null,
                        )
                    }
                    _messages.tryEmit("${pending.provider.displayName} conectado correctamente")
                    refreshPlaylists(pending.provider)
                }
            }
        }
    }

    fun disconnect(provider: ConnectionProvider) {
        repository.clearTokens(provider)
        updateProvider(provider) {
            it.copy(
                status = OAuthStatus.DISCONNECTED,
                displayName = null,
                errorMessage = null,
                isLoadingPlaylists = false,
                isLoadingItems = false,
                playlists = emptyList(),
                selectedPlaylist = null,
                items = emptyList(),
            )
        }
        _messages.tryEmit("${provider.displayName} desconectado")
    }

    fun refreshPlaylists(provider: ConnectionProvider) {
        viewModelScope.launch {
            val accessToken = getValidAccessToken(provider) ?: return@launch
            updateProvider(provider) { it.copy(isLoadingPlaylists = true, errorMessage = null) }
            val result = when (provider) {
                ConnectionProvider.SPOTIFY -> SpotifyYouTubeApi.fetchSpotifyPlaylists(accessToken)
                ConnectionProvider.YOUTUBE -> SpotifyYouTubeApi.fetchYouTubePlaylists(accessToken)
                ConnectionProvider.OTHER -> ApiResult.Err("Proveedor no compatible.")
            }
            when (result) {
                is ApiResult.Ok -> {
                    updateProvider(provider) {
                        it.copy(
                            status = OAuthStatus.CONNECTED,
                            isLoadingPlaylists = false,
                            playlists = result.value,
                            errorMessage = null,
                        )
                    }
                }
                is ApiResult.Err -> {
                    updateProvider(provider) {
                        it.copy(
                            status = if (result.isAuthError) OAuthStatus.ERROR else it.status,
                            isLoadingPlaylists = false,
                            errorMessage = result.message,
                        )
                    }
                    _messages.tryEmit(result.message)
                }
            }
        }
    }

    fun selectPlaylist(provider: ConnectionProvider, playlist: ExternalPlaylist) {
        updateProvider(provider) {
            it.copy(selectedPlaylist = playlist, items = emptyList(), isLoadingItems = true, errorMessage = null)
        }
        viewModelScope.launch {
            val accessToken = getValidAccessToken(provider) ?: return@launch
            val result = when (provider) {
                ConnectionProvider.SPOTIFY -> SpotifyYouTubeApi.fetchSpotifyPlaylistItems(accessToken, playlist.id)
                ConnectionProvider.YOUTUBE -> SpotifyYouTubeApi.fetchYouTubePlaylistItems(accessToken, playlist.id)
                ConnectionProvider.OTHER -> ApiResult.Err("Proveedor no compatible.")
            }
            when (result) {
                is ApiResult.Ok -> {
                    updateProvider(provider) {
                        it.copy(isLoadingItems = false, items = result.value, errorMessage = null)
                    }
                }
                is ApiResult.Err -> {
                    updateProvider(provider) {
                        it.copy(isLoadingItems = false, errorMessage = result.message)
                    }
                    _messages.tryEmit(result.message)
                }
            }
        }
    }

    fun clearSelectedPlaylist(provider: ConnectionProvider) {
        updateProvider(provider) { it.copy(selectedPlaylist = null, items = emptyList(), isLoadingItems = false) }
    }

    private suspend fun getValidAccessToken(provider: ConnectionProvider): String? {
        val tokens = repository.loadTokens(provider) ?: run {
            updateProvider(provider) {
                it.copy(
                    status = OAuthStatus.DISCONNECTED,
                    isLoadingPlaylists = false,
                    isLoadingItems = false,
                    errorMessage = null,
                )
            }
            return null
        }
        if (!tokens.isExpired()) return tokens.accessToken

        val refreshToken = tokens.refreshToken
        val clientId = repository.loadClientId(provider)
        if (refreshToken.isNullOrBlank() || clientId.isBlank()) {
            val msg = "Tu sesión de ${provider.displayName} expiró. Vuelve a conectar."
            updateProvider(provider) {
                it.copy(
                    status = OAuthStatus.ERROR,
                    isLoadingPlaylists = false,
                    isLoadingItems = false,
                    errorMessage = msg,
                )
            }
            _messages.tryEmit(msg)
            return null
        }

        return when (val refreshed = SpotifyYouTubeApi.refreshTokens(provider, clientId, refreshToken)) {
            is ApiResult.Ok -> {
                val merged = refreshed.value.copy(displayName = tokens.displayName)
                repository.saveTokens(provider, merged)
                merged.accessToken
            }
            is ApiResult.Err -> {
                updateProvider(provider) {
                    it.copy(
                        status = OAuthStatus.ERROR,
                        isLoadingPlaylists = false,
                        isLoadingItems = false,
                        errorMessage = refreshed.message,
                    )
                }
                _messages.tryEmit(refreshed.message)
                null
            }
        }
    }

    private fun markLinkSent(url: String, title: String?, mediaType: YtdlnisMediaType) {
        val existing = _uiState.value.sharedHistory
        val matchIdx = existing.indexOfFirst { it.url == url }
        val updatedEntry = if (matchIdx >= 0) {
            existing[matchIdx].copy(
                title = title ?: existing[matchIdx].title,
                lastSentType = mediaType,
                receivedAtMs = System.currentTimeMillis(),
            )
        } else {
            SharedLinkEntry(
                id = UUID.randomUUID().toString(),
                url = url,
                title = title,
                provider = YtdlnisConnector.detectProvider(url),
                receivedAtMs = System.currentTimeMillis(),
                lastSentType = mediaType,
            )
        }
        val updatedList = listOf(updatedEntry) + existing.filterNot { it.url == url }
        repository.saveSharedHistory(updatedList)
        _uiState.update { state ->
            state.copy(
                sharedHistory = updatedList,
                pendingSharedLink = state.pendingSharedLink?.let {
                    if (it.url == url) updatedEntry else it
                },
            )
        }
    }

    private fun addOrPromoteSharedLink(
        url: String,
        title: String?,
        setAsPending: Boolean,
    ): SharedLinkEntry {
        val existing = _uiState.value.sharedHistory
        val previous = existing.firstOrNull { it.url == url }
        val entry = SharedLinkEntry(
            id = previous?.id ?: UUID.randomUUID().toString(),
            url = url,
            title = title ?: previous?.title,
            provider = YtdlnisConnector.detectProvider(url),
            receivedAtMs = System.currentTimeMillis(),
            lastSentType = previous?.lastSentType,
        )
        val updated = listOf(entry) + existing.filterNot { it.url == url }
        repository.saveSharedHistory(updated)
        _uiState.update {
            it.copy(
                sharedHistory = updated,
                pendingSharedLink = if (setAsPending) entry else it.pendingSharedLink,
            )
        }
        return entry
    }

    private fun providerState(provider: ConnectionProvider): ProviderUiState {
        return when (provider) {
            ConnectionProvider.SPOTIFY -> _uiState.value.spotify
            ConnectionProvider.YOUTUBE -> _uiState.value.youtube
            ConnectionProvider.OTHER -> _uiState.value.spotify
        }
    }

    private fun updateProvider(
        provider: ConnectionProvider,
        transform: (ProviderUiState) -> ProviderUiState,
    ) {
        _uiState.update { state ->
            when (provider) {
                ConnectionProvider.SPOTIFY -> state.copy(spotify = transform(state.spotify))
                ConnectionProvider.YOUTUBE -> state.copy(youtube = transform(state.youtube))
                ConnectionProvider.OTHER -> state
            }
        }
    }

    class Factory(private val appContext: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ConnectionsViewModel(
                appContext = appContext.applicationContext,
                repository = ConnectionsRepository(appContext.applicationContext),
            ) as T
        }
    }

    companion object {
        private const val PKCE_MAX_AGE_MS = 10 * 60 * 1000L
    }
}
