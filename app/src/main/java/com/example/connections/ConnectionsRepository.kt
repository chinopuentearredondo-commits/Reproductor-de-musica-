package com.example.connections

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists public Client IDs, YTDLnis preferences, and shared link history separately
 * from OAuth tokens (which live in sonora_connections_tokens.xml, excluded from backup).
 */
class ConnectionsRepository(context: Context) {

    private val configPrefs = context.getSharedPreferences(PREFS_CONFIG, Context.MODE_PRIVATE)
    private val tokenPrefs = context.getSharedPreferences(PREFS_TOKENS, Context.MODE_PRIVATE)

    fun loadClientId(provider: ConnectionProvider): String {
        return configPrefs.getString(clientIdKey(provider), "").orEmpty()
    }

    fun saveClientId(provider: ConnectionProvider, clientId: String) {
        configPrefs.edit().putString(clientIdKey(provider), clientId.trim()).apply()
    }

    fun loadTokens(provider: ConnectionProvider): OAuthTokens? {
        val prefix = provider.name.lowercase()
        val access = tokenPrefs.getString("${prefix}_access_token", null) ?: return null
        if (access.isBlank()) return null
        val refresh = tokenPrefs.getString("${prefix}_refresh_token", null)?.takeIf { it.isNotBlank() }
        val expiresAt = tokenPrefs.getLong("${prefix}_expires_at_ms", 0L)
        val displayName = tokenPrefs.getString("${prefix}_display_name", null)?.takeIf { it.isNotBlank() }
        return OAuthTokens(
            accessToken = access,
            refreshToken = refresh,
            expiresAtMs = expiresAt,
            displayName = displayName,
        )
    }

    fun saveTokens(provider: ConnectionProvider, tokens: OAuthTokens) {
        val prefix = provider.name.lowercase()
        tokenPrefs.edit()
            .putString("${prefix}_access_token", tokens.accessToken)
            .putString("${prefix}_refresh_token", tokens.refreshToken.orEmpty())
            .putLong("${prefix}_expires_at_ms", tokens.expiresAtMs)
            .putString("${prefix}_display_name", tokens.displayName.orEmpty())
            .apply()
    }

    fun clearTokens(provider: ConnectionProvider) {
        val prefix = provider.name.lowercase()
        tokenPrefs.edit()
            .remove("${prefix}_access_token")
            .remove("${prefix}_refresh_token")
            .remove("${prefix}_expires_at_ms")
            .remove("${prefix}_display_name")
            .apply()
    }

    fun savePendingPkce(session: PendingPkceSession) {
        tokenPrefs.edit()
            .putString(KEY_PKCE_PROVIDER, session.provider.name)
            .putString(KEY_PKCE_STATE, session.state)
            .putString(KEY_PKCE_VERIFIER, session.codeVerifier)
            .putString(KEY_PKCE_CLIENT_ID, session.clientId)
            .putLong(KEY_PKCE_CREATED_AT, session.createdAtMs)
            .apply()
    }

    fun loadPendingPkce(): PendingPkceSession? {
        val providerName = tokenPrefs.getString(KEY_PKCE_PROVIDER, null) ?: return null
        val provider = runCatching { ConnectionProvider.valueOf(providerName) }.getOrNull() ?: return null
        val state = tokenPrefs.getString(KEY_PKCE_STATE, null)?.takeIf { it.isNotBlank() } ?: return null
        val verifier = tokenPrefs.getString(KEY_PKCE_VERIFIER, null)?.takeIf { it.isNotBlank() } ?: return null
        val clientId = tokenPrefs.getString(KEY_PKCE_CLIENT_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val createdAt = tokenPrefs.getLong(KEY_PKCE_CREATED_AT, 0L)
        return PendingPkceSession(
            provider = provider,
            state = state,
            codeVerifier = verifier,
            clientId = clientId,
            createdAtMs = createdAt,
        )
    }

    fun clearPendingPkce() {
        tokenPrefs.edit()
            .remove(KEY_PKCE_PROVIDER)
            .remove(KEY_PKCE_STATE)
            .remove(KEY_PKCE_VERIFIER)
            .remove(KEY_PKCE_CLIENT_ID)
            .remove(KEY_PKCE_CREATED_AT)
            .apply()
    }

    fun loadYtdlnisPrefs(): YtdlnisPreferences {
        val typeName = configPrefs.getString(KEY_YTDLNIS_TYPE, YtdlnisMediaType.AUDIO.name)
        val type = runCatching { YtdlnisMediaType.valueOf(typeName ?: YtdlnisMediaType.AUDIO.name) }
            .getOrDefault(YtdlnisMediaType.AUDIO)
        val background = configPrefs.getBoolean(KEY_YTDLNIS_BACKGROUND, false)
        return YtdlnisPreferences(defaultMediaType = type, backgroundDownload = background)
    }

    fun saveYtdlnisPrefs(prefs: YtdlnisPreferences) {
        configPrefs.edit()
            .putString(KEY_YTDLNIS_TYPE, prefs.defaultMediaType.name)
            .putBoolean(KEY_YTDLNIS_BACKGROUND, prefs.backgroundDownload)
            .apply()
    }

    fun loadSharedHistory(): List<SharedLinkEntry> {
        val raw = configPrefs.getString(KEY_SHARED_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url").takeIf { it.isNotBlank() } ?: continue
                    val provider = runCatching {
                        ConnectionProvider.valueOf(obj.optString("provider"))
                    }.getOrDefault(YtdlnisConnector.detectProvider(url))
                    val lastType = obj.optString("lastSentType")
                        .takeIf { it.isNotBlank() }
                        ?.let { runCatching { YtdlnisMediaType.valueOf(it) }.getOrNull() }
                    add(
                        SharedLinkEntry(
                            id = obj.optString("id").ifBlank { "${url.hashCode()}_$i" },
                            url = url,
                            title = obj.optString("title").takeIf { it.isNotBlank() },
                            provider = provider,
                            receivedAtMs = obj.optLong("receivedAtMs", 0L),
                            lastSentType = lastType,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSharedHistory(entries: List<SharedLinkEntry>) {
        val arr = JSONArray()
        entries.take(MAX_HISTORY_ITEMS).forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("url", entry.url)
                    put("title", entry.title.orEmpty())
                    put("provider", entry.provider.name)
                    put("receivedAtMs", entry.receivedAtMs)
                    put("lastSentType", entry.lastSentType?.name.orEmpty())
                },
            )
        }
        configPrefs.edit().putString(KEY_SHARED_HISTORY, arr.toString()).apply()
    }

    private fun clientIdKey(provider: ConnectionProvider): String = "${provider.name.lowercase()}_client_id"

    companion object {
        private const val PREFS_CONFIG = "sonora_connections_config"
        private const val PREFS_TOKENS = "sonora_connections_tokens"
        private const val KEY_PKCE_PROVIDER = "pkce_provider"
        private const val KEY_PKCE_STATE = "pkce_state"
        private const val KEY_PKCE_VERIFIER = "pkce_verifier"
        private const val KEY_PKCE_CLIENT_ID = "pkce_client_id"
        private const val KEY_PKCE_CREATED_AT = "pkce_created_at"
        private const val KEY_YTDLNIS_TYPE = "ytdlnis_default_type"
        private const val KEY_YTDLNIS_BACKGROUND = "ytdlnis_background"
        private const val KEY_SHARED_HISTORY = "shared_links_history"
        private const val MAX_HISTORY_ITEMS = 30
    }
}
