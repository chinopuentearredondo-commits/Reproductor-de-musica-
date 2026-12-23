package com.example.connections

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.data.AudioTrack
import java.text.Normalizer
import java.util.Locale

sealed class ExternalLaunchResult {
    data object Launched : ExternalLaunchResult()
    data class Failed(val message: String) : ExternalLaunchResult()
}

object YtdlnisConnector {

    const val PKG_YTDLNIS = "com.deniscerri.ytdl"
    const val PKG_SPOTIFY = "com.spotify.music"
    const val PKG_YOUTUBE = "com.google.android.youtube"
    const val PKG_YOUTUBE_MUSIC = "com.google.android.apps.youtube.music"
    const val YTDLNIS_GITHUB_URL = "https://github.com/deniscerri/ytdlnis"

    private val URL_REGEX = Regex("""https?://[^\s<>"{}|\\^`\[\]]+""", RegexOption.IGNORE_CASE)
    private val NON_ALNUM_REGEX = Regex("""[^a-z0-9\s]+""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isYtdlnisInstalled(context: Context): Boolean = isPackageInstalled(context, PKG_YTDLNIS)

    fun extractFirstHttpUrl(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val match = URL_REGEX.find(rawText.trim())?.value ?: return null
        val cleaned = match.trimEnd('.', ',', ';', ')', ']', '>', '!', '?')
        return cleaned.takeIf { isValidWebUrl(it) }
    }

    fun isValidWebUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val parsed = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase(Locale.ROOT)
        val host = parsed.host
        return (scheme == "http" || scheme == "https") && !host.isNullOrBlank()
    }

    fun extractShareTitle(rawText: String?, extractedUrl: String): String? {
        if (rawText.isNullOrBlank()) return null
        val stripped = rawText
            .replace(extractedUrl, "")
            .trim()
            .trim('-', '–', '—', ':', '|', '"', '\'')
        return stripped.takeIf { it.length >= 2 }?.take(120)
    }

    fun detectProvider(url: String): ConnectionProvider {
        val host = runCatching { Uri.parse(url).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        return when {
            host == "open.spotify.com" ||
                host == "spotify.link" ||
                host.endsWith(".spotify.com") -> ConnectionProvider.SPOTIFY

            host == "youtu.be" ||
                host == "youtube.com" ||
                host.endsWith(".youtube.com") -> ConnectionProvider.YOUTUBE

            else -> ConnectionProvider.OTHER
        }
    }

    fun sendToYtdlnis(
        context: Context,
        url: String,
        mediaType: YtdlnisMediaType,
        background: Boolean,
    ): ExternalLaunchResult {
        if (!isValidWebUrl(url)) {
            return ExternalLaunchResult.Failed("El enlace no es válido (debe empezar con https://).")
        }
        if (!isYtdlnisInstalled(context)) {
            return ExternalLaunchResult.Failed("YTDLnis no está instalado en este dispositivo.")
        }
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage(PKG_YTDLNIS)
                putExtra(Intent.EXTRA_TEXT, url.trim())
                putExtra("TYPE", mediaType.intentValue)
                putExtra("BACKGROUND", background)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ExternalLaunchResult.Launched
        } catch (_: ActivityNotFoundException) {
            ExternalLaunchResult.Failed("No se pudo abrir YTDLnis en este dispositivo.")
        } catch (_: Exception) {
            ExternalLaunchResult.Failed("Error al enviar el enlace a YTDLnis.")
        }
    }

    fun openExternalUrl(
        context: Context,
        url: String,
        provider: ConnectionProvider? = null,
    ): ExternalLaunchResult {
        if (!isValidWebUrl(url)) {
            return ExternalLaunchResult.Failed("El enlace no es válido.")
        }
        val uri = Uri.parse(url.trim())
        val preferredPackages = when (provider ?: detectProvider(url)) {
            ConnectionProvider.SPOTIFY -> listOf(PKG_SPOTIFY)
            ConnectionProvider.YOUTUBE -> {
                if (uri.host?.contains("music.youtube.com", ignoreCase = true) == true) {
                    listOf(PKG_YOUTUBE_MUSIC, PKG_YOUTUBE)
                } else {
                    listOf(PKG_YOUTUBE, PKG_YOUTUBE_MUSIC)
                }
            }
            ConnectionProvider.OTHER -> emptyList()
        }

        for (pkg in preferredPackages) {
            if (isPackageInstalled(context, pkg)) {
                val appIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val launched = runCatching { context.startActivity(appIntent) }.isSuccess
                if (launched) return ExternalLaunchResult.Launched
            }
        }

        return try {
            val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
            ExternalLaunchResult.Launched
        } catch (_: Exception) {
            ExternalLaunchResult.Failed("No hay ninguna aplicación disponible para abrir este enlace.")
        }
    }

    fun openYtdlnisGitHub(context: Context): ExternalLaunchResult {
        return openExternalUrl(context, YTDLNIS_GITHUB_URL, ConnectionProvider.OTHER)
    }

    fun findBestLocalMatch(
        title: String?,
        artistOrChannel: String? = null,
        localTracks: List<AudioTrack>,
    ): AudioTrack? {
        if (title.isNullOrBlank() || localTracks.isEmpty()) return null
        val normTitle = normalize(title)
        if (normTitle.length < 3) return null
        val normArtist = normalize(artistOrChannel.orEmpty())

        var bestTrack: AudioTrack? = null
        var bestScore = 0

        for (track in localTracks) {
            val trackTitle = normalize(track.title)
            if (trackTitle.isEmpty()) continue
            var score = 0
            when {
                trackTitle == normTitle -> score += 100
                trackTitle.contains(normTitle) || normTitle.contains(trackTitle) -> score += 65
                else -> {
                    val queryWords = normTitle.split(' ').filter { it.length >= 3 }.toSet()
                    val trackWords = trackTitle.split(' ').filter { it.length >= 3 }.toSet()
                    if (queryWords.isNotEmpty() && trackWords.isNotEmpty()) {
                        val common = queryWords.intersect(trackWords).size
                        val ratio = common.toFloat() / queryWords.size.toFloat()
                        if (ratio >= 0.6f && common >= 2) {
                            score += (ratio * 55).toInt()
                        }
                    }
                }
            }
            if (score > 0 && normArtist.length >= 3) {
                val trackArtist = normalize(track.artist)
                if (trackArtist.contains(normArtist) || normArtist.contains(trackArtist)) {
                    score += 25
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestTrack = track
            }
        }
        return if (bestScore >= 60) bestTrack else null
    }

    private fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)
        return decomposed
            .replace(NON_ALNUM_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }
}
