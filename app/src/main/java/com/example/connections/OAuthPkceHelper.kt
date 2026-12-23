package com.example.connections

import android.net.Uri
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom

sealed class OAuthCallbackResult {
    data class Success(
        val provider: ConnectionProvider,
        val code: String,
        val state: String,
    ) : OAuthCallbackResult()

    data class Failure(
        val provider: ConnectionProvider?,
        val message: String,
    ) : OAuthCallbackResult()
}

object OAuthPkceHelper {

    const val REDIRECT_SCHEME = "music3000"
    const val REDIRECT_HOST = "oauth"
    const val SPOTIFY_REDIRECT_URI = "music3000://oauth/spotify"
    const val YOUTUBE_REDIRECT_URI = "music3000://oauth/youtube"

    private const val SPOTIFY_AUTH_ENDPOINT = "https://accounts.spotify.com/authorize"
    private const val YOUTUBE_AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"

    private const val SPOTIFY_SCOPES = "playlist-read-private playlist-read-collaborative user-read-private"
    private const val YOUTUBE_SCOPES = "https://www.googleapis.com/auth/youtube.readonly"

    private val secureRandom = SecureRandom()

    fun redirectUriFor(provider: ConnectionProvider): String {
        return when (provider) {
            ConnectionProvider.SPOTIFY -> SPOTIFY_REDIRECT_URI
            ConnectionProvider.YOUTUBE -> YOUTUBE_REDIRECT_URI
            ConnectionProvider.OTHER -> SPOTIFY_REDIRECT_URI
        }
    }

    fun generateCodeVerifier(): String {
        val bytes = ByteArray(48)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    fun generateState(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    fun computeCodeChallengeS256(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(StandardCharsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    fun buildAuthorizationUri(
        provider: ConnectionProvider,
        clientId: String,
        state: String,
        codeChallenge: String,
    ): Uri {
        return when (provider) {
            ConnectionProvider.SPOTIFY -> Uri.parse(SPOTIFY_AUTH_ENDPOINT).buildUpon()
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("client_id", clientId.trim())
                .appendQueryParameter("redirect_uri", SPOTIFY_REDIRECT_URI)
                .appendQueryParameter("scope", SPOTIFY_SCOPES)
                .appendQueryParameter("code_challenge_method", "S256")
                .appendQueryParameter("code_challenge", codeChallenge)
                .appendQueryParameter("state", state)
                .build()

            ConnectionProvider.YOUTUBE -> Uri.parse(YOUTUBE_AUTH_ENDPOINT).buildUpon()
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("client_id", clientId.trim())
                .appendQueryParameter("redirect_uri", YOUTUBE_REDIRECT_URI)
                .appendQueryParameter("scope", YOUTUBE_SCOPES)
                .appendQueryParameter("code_challenge_method", "S256")
                .appendQueryParameter("code_challenge", codeChallenge)
                .appendQueryParameter("state", state)
                .appendQueryParameter("access_type", "offline")
                .appendQueryParameter("prompt", "consent")
                .build()

            ConnectionProvider.OTHER -> throw IllegalArgumentException("Proveedor OAuth no compatible")
        }
    }

    fun isOAuthCallbackUri(uri: Uri?): Boolean {
        if (uri == null) return false
        return uri.scheme.equals(REDIRECT_SCHEME, ignoreCase = true) &&
            uri.host.equals(REDIRECT_HOST, ignoreCase = true)
    }

    fun parseCallbackUri(uri: Uri): OAuthCallbackResult {
        val provider = when (uri.path?.trim('/')?.lowercase()) {
            "spotify" -> ConnectionProvider.SPOTIFY
            "youtube" -> ConnectionProvider.YOUTUBE
            else -> null
        }
        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            val detail = uri.getQueryParameter("error_description").orEmpty().ifBlank { error }
            return OAuthCallbackResult.Failure(
                provider = provider,
                message = "Autorización cancelada o rechazada: $detail",
            )
        }
        if (provider == null) {
            return OAuthCallbackResult.Failure(
                provider = null,
                message = "Enlace de retorno OAuth no reconocido.",
            )
        }
        val code = uri.getQueryParameter("code")
        val state = uri.getQueryParameter("state")
        if (code.isNullOrBlank() || state.isNullOrBlank()) {
            return OAuthCallbackResult.Failure(
                provider = provider,
                message = "La respuesta OAuth no incluyó código o verificación de seguridad.",
            )
        }
        return OAuthCallbackResult.Success(
            provider = provider,
            code = code,
            state = state,
        )
    }
}
