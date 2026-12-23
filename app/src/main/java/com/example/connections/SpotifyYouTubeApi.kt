package com.example.connections

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

sealed class ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>()
    data class Err(val message: String, val isAuthError: Boolean = false) : ApiResult<Nothing>()
}

object SpotifyYouTubeApi {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    private const val SPOTIFY_TOKEN_URL = "https://accounts.spotify.com/api/token"
    private const val SPOTIFY_API_BASE = "https://api.spotify.com/v1"

    private const val GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token"
    private const val YOUTUBE_API_BASE = "https://www.googleapis.com/youtube/v3"

    suspend fun exchangeCodeForTokens(
        provider: ConnectionProvider,
        clientId: String,
        code: String,
        codeVerifier: String,
    ): ApiResult<OAuthTokens> = withContext(Dispatchers.IO) {
        val endpoint = when (provider) {
            ConnectionProvider.SPOTIFY -> SPOTIFY_TOKEN_URL
            ConnectionProvider.YOUTUBE -> GOOGLE_TOKEN_URL
            ConnectionProvider.OTHER -> return@withContext ApiResult.Err("Proveedor no compatible.")
        }
        val params = mapOf(
            "grant_type" to "authorization_code",
            "client_id" to clientId.trim(),
            "code" to code,
            "redirect_uri" to OAuthPkceHelper.redirectUriFor(provider),
            "code_verifier" to codeVerifier,
        )
        requestToken(endpoint, params, existingRefreshToken = null)
    }

    suspend fun refreshTokens(
        provider: ConnectionProvider,
        clientId: String,
        refreshToken: String,
    ): ApiResult<OAuthTokens> = withContext(Dispatchers.IO) {
        val endpoint = when (provider) {
            ConnectionProvider.SPOTIFY -> SPOTIFY_TOKEN_URL
            ConnectionProvider.YOUTUBE -> GOOGLE_TOKEN_URL
            ConnectionProvider.OTHER -> return@withContext ApiResult.Err("Proveedor no compatible.")
        }
        val params = mapOf(
            "grant_type" to "refresh_token",
            "client_id" to clientId.trim(),
            "refresh_token" to refreshToken,
        )
        requestToken(endpoint, params, existingRefreshToken = refreshToken)
    }

    suspend fun fetchSpotifyProfileName(accessToken: String): String? = withContext(Dispatchers.IO) {
        when (val res = httpGetJson("$SPOTIFY_API_BASE/me", accessToken)) {
            is ApiResult.Ok -> res.value.optString("display_name")
                .ifBlank { res.value.optString("id") }
                .ifBlank { null }
            is ApiResult.Err -> null
        }
    }

    suspend fun fetchSpotifyPlaylists(accessToken: String): ApiResult<List<ExternalPlaylist>> =
        withContext(Dispatchers.IO) {
            when (val res = httpGetJson("$SPOTIFY_API_BASE/me/playlists?limit=50", accessToken)) {
                is ApiResult.Err -> res
                is ApiResult.Ok -> {
                    val items = res.value.optJSONArray("items")
                    val playlists = buildList {
                        if (items != null) {
                            for (i in 0 until items.length()) {
                                val obj = items.optJSONObject(i) ?: continue
                                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                                val name = obj.optString("name").ifBlank { "Lista sin nombre" }
                                val count = obj.optJSONObject("tracks")?.optInt("total")
                                    ?: obj.optJSONObject("items")?.optInt("total")
                                    ?: 0
                                val image = obj.optJSONArray("images")
                                    ?.optJSONObject(0)
                                    ?.optString("url")
                                    ?.takeIf { it.isNotBlank() }
                                val url = obj.optJSONObject("external_urls")
                                    ?.optString("spotify")
                                    ?.takeIf { it.isNotBlank() }
                                    ?: "https://open.spotify.com/playlist/$id"
                                add(
                                    ExternalPlaylist(
                                        id = id,
                                        provider = ConnectionProvider.SPOTIFY,
                                        title = name,
                                        itemCount = count,
                                        imageUrl = image,
                                        externalUrl = url,
                                    ),
                                )
                            }
                        }
                    }
                    ApiResult.Ok(playlists)
                }
            }
        }

    suspend fun fetchSpotifyPlaylistItems(
        accessToken: String,
        playlistId: String,
    ): ApiResult<List<ExternalMediaItem>> = withContext(Dispatchers.IO) {
        val encodedId = URLEncoder.encode(playlistId, "UTF-8")
        // Try standard /tracks endpoint first; if unavailable, fall back to /items
        val primary = httpGetJson(
            "$SPOTIFY_API_BASE/playlists/$encodedId/tracks?limit=50",
            accessToken,
        )
        val res = if (primary is ApiResult.Err && !primary.isAuthError) {
            httpGetJson("$SPOTIFY_API_BASE/playlists/$encodedId/items?limit=50", accessToken)
        } else {
            primary
        }
        when (res) {
            is ApiResult.Err -> res
            is ApiResult.Ok -> {
                val arr = res.value.optJSONArray("items")
                val tracks = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val entry = arr.optJSONObject(i) ?: continue
                            val trackObj = entry.optJSONObject("track")
                                ?: entry.optJSONObject("item")
                                ?: continue
                            val id = trackObj.optString("id").ifBlank { "sp_$i" }
                            val title = trackObj.optString("name").ifBlank { continue }
                            val artistsArr = trackObj.optJSONArray("artists")
                            val artist = buildString {
                                if (artistsArr != null) {
                                    for (j in 0 until artistsArr.length()) {
                                        val aName = artistsArr.optJSONObject(j)?.optString("name").orEmpty()
                                        if (aName.isNotBlank()) {
                                            if (isNotEmpty()) append(", ")
                                            append(aName)
                                        }
                                    }
                                }
                            }.ifBlank { "Spotify" }
                            val duration = trackObj.optLong("duration_ms", 0L)
                            val image = trackObj.optJSONObject("album")
                                ?.optJSONArray("images")
                                ?.optJSONObject(0)
                                ?.optString("url")
                                ?.takeIf { it.isNotBlank() }
                            val url = trackObj.optJSONObject("external_urls")
                                ?.optString("spotify")
                                ?.takeIf { it.isNotBlank() }
                                ?: "https://open.spotify.com/track/$id"
                            add(
                                ExternalMediaItem(
                                    id = id,
                                    provider = ConnectionProvider.SPOTIFY,
                                    title = title,
                                    artistOrChannel = artist,
                                    durationMs = duration,
                                    imageUrl = image,
                                    externalUrl = url,
                                ),
                            )
                        }
                    }
                }
                ApiResult.Ok(tracks)
            }
        }
    }

    suspend fun fetchYouTubePlaylists(accessToken: String): ApiResult<List<ExternalPlaylist>> =
        withContext(Dispatchers.IO) {
            val url = "$YOUTUBE_API_BASE/playlists?part=snippet,contentDetails&mine=true&maxResults=50"
            when (val res = httpGetJson(url, accessToken)) {
                is ApiResult.Err -> res
                is ApiResult.Ok -> {
                    val items = res.value.optJSONArray("items")
                    val playlists = buildList {
                        if (items != null) {
                            for (i in 0 until items.length()) {
                                val obj = items.optJSONObject(i) ?: continue
                                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                                val snippet = obj.optJSONObject("snippet")
                                val title = snippet?.optString("title").orEmpty().ifBlank { "Lista sin título" }
                                val count = obj.optJSONObject("contentDetails")?.optInt("itemCount") ?: 0
                                val thumbs = snippet?.optJSONObject("thumbnails")
                                val image = thumbs?.optJSONObject("medium")?.optString("url")
                                    ?: thumbs?.optJSONObject("default")?.optString("url")
                                add(
                                    ExternalPlaylist(
                                        id = id,
                                        provider = ConnectionProvider.YOUTUBE,
                                        title = title,
                                        itemCount = count,
                                        imageUrl = image?.takeIf { it.isNotBlank() },
                                        externalUrl = "https://www.youtube.com/playlist?list=$id",
                                    ),
                                )
                            }
                        }
                    }
                    ApiResult.Ok(playlists)
                }
            }
        }

    suspend fun fetchYouTubePlaylistItems(
        accessToken: String,
        playlistId: String,
    ): ApiResult<List<ExternalMediaItem>> = withContext(Dispatchers.IO) {
        val encodedId = URLEncoder.encode(playlistId, "UTF-8")
        val url = "$YOUTUBE_API_BASE/playlistItems?part=snippet,contentDetails&playlistId=$encodedId&maxResults=50"
        when (val res = httpGetJson(url, accessToken)) {
            is ApiResult.Err -> res
            is ApiResult.Ok -> {
                val items = res.value.optJSONArray("items")
                val videos = buildList {
                    if (items != null) {
                        for (i in 0 until items.length()) {
                            val obj = items.optJSONObject(i) ?: continue
                            val snippet = obj.optJSONObject("snippet") ?: continue
                            val videoId = obj.optJSONObject("contentDetails")?.optString("videoId")
                                ?.takeIf { it.isNotBlank() }
                                ?: snippet.optJSONObject("resourceId")?.optString("videoId")
                                    ?.takeIf { it.isNotBlank() }
                                ?: continue
                            val title = snippet.optString("title").ifBlank { "Video" }
                            if (title.equals("Private video", ignoreCase = true) ||
                                title.equals("Deleted video", ignoreCase = true)
                            ) {
                                continue
                            }
                            val channel = snippet.optString("videoOwnerChannelTitle")
                                .ifBlank { snippet.optString("channelTitle") }
                                .ifBlank { "YouTube" }
                            val thumbs = snippet.optJSONObject("thumbnails")
                            val image = thumbs?.optJSONObject("medium")?.optString("url")
                                ?: thumbs?.optJSONObject("default")?.optString("url")
                            add(
                                ExternalMediaItem(
                                    id = videoId,
                                    provider = ConnectionProvider.YOUTUBE,
                                    title = title,
                                    artistOrChannel = channel,
                                    imageUrl = image?.takeIf { it.isNotBlank() },
                                    externalUrl = "https://www.youtube.com/watch?v=$videoId",
                                ),
                            )
                        }
                    }
                }
                ApiResult.Ok(videos)
            }
        }
    }

    private fun requestToken(
        endpoint: String,
        params: Map<String, String>,
        existingRefreshToken: String?,
    ): ApiResult<OAuthTokens> {
        var conn: HttpURLConnection? = null
        return try {
            val body = params.entries.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                setRequestProperty("Accept", "application/json")
            }
            OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(body)
                writer.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it, StandardCharsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
            if (code in 200..299) {
                val json = JSONObject(text)
                val accessToken = json.optString("access_token")
                if (accessToken.isBlank()) {
                    return ApiResult.Err("El servidor no devolvió un token válido.", isAuthError = true)
                }
                val refreshToken = json.optString("refresh_token").ifBlank { existingRefreshToken }
                val expiresInSec = json.optLong("expires_in", 3600L)
                val expiresAt = System.currentTimeMillis() + (expiresInSec * 1000L)
                ApiResult.Ok(
                    OAuthTokens(
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        expiresAtMs = expiresAt,
                    ),
                )
            } else {
                ApiResult.Err(parseErrorMessage(text, code), isAuthError = code == 400 || code == 401)
            }
        } catch (_: Exception) {
            ApiResult.Err("Error de red al autenticar. Verifica tu conexión a internet.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun httpGetJson(urlString: String, accessToken: String): ApiResult<JSONObject> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it, StandardCharsets.UTF_8)).use { r -> r.readText() } }.orEmpty()
            if (code in 200..299) {
                ApiResult.Ok(JSONObject(text))
            } else {
                ApiResult.Err(parseErrorMessage(text, code), isAuthError = code == 401)
            }
        } catch (_: Exception) {
            ApiResult.Err("No se pudo conectar con el servicio. Revisa tu conexión a internet.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseErrorMessage(raw: String, statusCode: Int): String {
        val parsed = runCatching { JSONObject(raw) }.getOrNull()
        val msg = parsed?.optString("error_description")?.takeIf { it.isNotBlank() }
            ?: parsed?.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
            ?: parsed?.optString("error")?.takeIf { it.isNotBlank() && !it.startsWith("{") }
        return when {
            !msg.isNullOrBlank() -> msg
            statusCode == 401 -> "Tu sesión expiró. Vuelve a conectar la cuenta."
            statusCode == 403 -> "Acceso denegado. Revisa los permisos de tu Client ID."
            statusCode == 429 -> "Demasiadas solicitudes. Espera un momento y reintenta."
            else -> "Error del servicio (código $statusCode)."
        }
    }
}
