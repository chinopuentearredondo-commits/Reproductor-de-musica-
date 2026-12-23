package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import kotlin.math.abs

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

data class TrackLyrics(
    val trackId: String,
    val title: String,
    val artist: String,
    val syncedLines: List<LyricLine>,
    val plainText: String,
    val sourceLabel: String = "LRCLIB",
) {
    val isSynced: Boolean get() = syncedLines.isNotEmpty()
    val hasContent: Boolean get() = syncedLines.isNotEmpty() || plainText.isNotBlank()
}

data class LyricsSearchCandidate(
    val id: Long,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSec: Int,
    val syncedLyrics: String?,
    val plainLyrics: String?,
) {
    val isSynced: Boolean get() = !syncedLyrics.isNullOrBlank()
}

/**
 * Fetches, searches, parses, and caches real-time synced (.lrc) and plain song lyrics
 * via the open, keyless LRCLIB API (https://lrclib.net/api). Includes local disk caching
 * and local .lrc file import support so lyrics work smoothly offline once saved.
 */
object LyricsRepository {
    private const val CACHE_DIR = "lyrics"
    private const val API_BASE = "https://lrclib.net/api"
    private const val USER_AGENT = "Music3000/1.0 (Android Music Player)"
    private const val TIMEOUT_MS = 8_000

    private val lrcLineRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?](.*)""")

    fun loadCachedLyrics(context: Context, trackId: String): TrackLyrics? {
        return runCatching {
            val file = cacheFileFor(context, trackId)
            if (!file.exists() || file.length() == 0L) return null
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val syncedArr = obj.optJSONArray("synced") ?: JSONArray()
            val lines = buildList(syncedArr.length()) {
                for (i in 0 until syncedArr.length()) {
                    val item = syncedArr.optJSONObject(i) ?: continue
                    add(LyricLine(timeMs = item.optLong("t", 0L), text = item.optString("s", "")))
                }
            }
            TrackLyrics(
                trackId = trackId,
                title = obj.optString("title", ""),
                artist = obj.optString("artist", ""),
                syncedLines = lines,
                plainText = obj.optString("plain", ""),
                sourceLabel = obj.optString("source", "Caché"),
            ).takeIf { it.hasContent }
        }.getOrNull()
    }

    fun saveCachedLyrics(context: Context, lyrics: TrackLyrics) {
        runCatching {
            val file = cacheFileFor(context, lyrics.trackId)
            file.parentFile?.mkdirs()
            val syncedArr = JSONArray()
            for (line in lyrics.syncedLines) {
                syncedArr.put(JSONObject().apply {
                    put("t", line.timeMs)
                    put("s", line.text)
                })
            }
            val obj = JSONObject().apply {
                put("title", lyrics.title)
                put("artist", lyrics.artist)
                put("plain", lyrics.plainText)
                put("source", lyrics.sourceLabel)
                put("synced", syncedArr)
            }
            file.writeText(obj.toString(), Charsets.UTF_8)
        }
    }

    fun clearCachedLyrics(context: Context, trackId: String) {
        runCatching { cacheFileFor(context, trackId).delete() }
    }

    /**
     * Parses standard LRC format lines including multiple timestamps per line.
     */
    fun parseLrc(rawLrc: String): List<LyricLine> {
        val result = ArrayList<LyricLine>()
        val timeTagRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
        for (rawLine in rawLrc.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val matches = timeTagRegex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val lastEnd = matches.last().range.last + 1
            val lyricText = if (lastEnd <= line.length) line.substring(lastEnd).trim() else ""
            if (lyricText.isEmpty() && !lrcLineRegex.matches(line)) continue
            for (m in matches) {
                val mins = m.groupValues[1].toLongOrNull() ?: continue
                val secs = m.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = m.groupValues[3]
                val ms = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val timeMs = mins * 60_000L + secs * 1_000L + ms
                result.add(LyricLine(timeMs = timeMs, text = lyricText.ifEmpty { "♪" }))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    /**
     * Cleans noisy filenames/titles like "(Slowed + Reverb) | TikTok Edit" to improve search hits.
     */
    fun cleanTrackQuery(rawTitle: String, rawArtist: String): Pair<String, String> {
        var title = rawTitle
            .substringBefore("|")
            .replace(Regex("""\s*[\(\[][^)\]]*(official|video|audio|lyrics|letra|slowed|reverb|tiktok|remix|hq|hd|sub\s*espa[ñn]ol|edit)[^)\]]*[\)\]]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (title.isBlank()) title = rawTitle.trim()

        var artist = rawArtist
            .replace(Regex("""\b(unknown|desconocido|audio|music|various artists|va)\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (artist.length < 2) artist = ""
        return title to artist
    }

    suspend fun autoFetchForTrack(
        context: Context,
        track: AudioTrack,
    ): TrackLyrics? = withContext(Dispatchers.IO) {
        loadCachedLyrics(context, track.id)?.let { return@withContext it }

        val (cleanTitle, cleanArtist) = cleanTrackQuery(track.title, track.artist)
        val durationSec = (track.durationMs / 1000L).toInt()

        // 1. Try exact match endpoint when artist is known
        if (cleanArtist.isNotBlank() && cleanTitle.isNotBlank()) {
            val exact = runCatching {
                val url = "$API_BASE/get?track_name=${enc(cleanTitle)}&artist_name=${enc(cleanArtist)}" +
                    if (durationSec > 5) "&duration=$durationSec" else ""
                val body = httpGet(url) ?: return@runCatching null
                parseCandidateObject(JSONObject(body))
            }.getOrNull()
            if (exact != null && (exact.isSynced || !exact.plainLyrics.isNullOrBlank())) {
                val lyrics = candidateToTrackLyrics(track, exact)
                saveCachedLyrics(context, lyrics)
                return@withContext lyrics
            }
        }

        // 2. Fall back to search endpoint and pick best synced/duration match
        val query = listOf(cleanTitle, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")
        if (query.isBlank()) return@withContext null
        val candidates = searchLyrics(query)
        val best = candidates.sortedWith(
            compareByDescending<LyricsSearchCandidate> { it.isSynced }
                .thenBy { if (durationSec > 5 && it.durationSec > 0) abs(it.durationSec - durationSec) else 999 },
        ).firstOrNull() ?: return@withContext null

        val lyrics = candidateToTrackLyrics(track, best)
        if (lyrics.hasContent) {
            saveCachedLyrics(context, lyrics)
            lyrics
        } else null
    }

    suspend fun searchLyrics(query: String): List<LyricsSearchCandidate> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        runCatching {
            val body = httpGet("$API_BASE/search?q=${enc(clean)}") ?: return@runCatching emptyList()
            val arr = JSONArray(body)
            buildList(arr.length().coerceAtMost(25)) {
                for (i in 0 until arr.length().coerceAtMost(25)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val candidate = parseCandidateObject(obj)
                    if (candidate.isSynced || !candidate.plainLyrics.isNullOrBlank()) {
                        add(candidate)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun candidateToTrackLyrics(track: AudioTrack, candidate: LyricsSearchCandidate): TrackLyrics {
        val synced = candidate.syncedLyrics?.let { parseLrc(it) } ?: emptyList()
        return TrackLyrics(
            trackId = track.id,
            title = candidate.trackName.ifBlank { track.title },
            artist = candidate.artistName.ifBlank { track.artist },
            syncedLines = synced,
            plainText = candidate.plainLyrics.orEmpty().trim(),
            sourceLabel = if (synced.isNotEmpty()) "LRCLIB • Sincronizada" else "LRCLIB",
        )
    }

    suspend fun importLocalLrc(
        context: Context,
        uri: Uri,
        track: AudioTrack,
    ): TrackLyrics? = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?.takeIf { it.isNotBlank() } ?: return@runCatching null
            val parsed = parseLrc(raw)
            val lyrics = TrackLyrics(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                syncedLines = parsed,
                plainText = if (parsed.isEmpty()) raw.trim() else "",
                sourceLabel = if (parsed.isNotEmpty()) "Archivo .lrc" else "Archivo de texto",
            )
            saveCachedLyrics(context, lyrics)
            lyrics
        }.getOrNull()
    }

    private fun parseCandidateObject(obj: JSONObject): LyricsSearchCandidate {
        return LyricsSearchCandidate(
            id = obj.optLong("id", 0L),
            trackName = obj.optString("trackName", obj.optString("name", "")),
            artistName = obj.optString("artistName", ""),
            albumName = obj.optString("albumName", ""),
            durationSec = obj.optDouble("duration", 0.0).toInt(),
            syncedLyrics = obj.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" },
            plainLyrics = obj.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" },
        )
    }

    private fun httpGet(urlString: String): String? {
        if (!urlString.startsWith("https://")) return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else null
        } finally {
            conn?.disconnect()
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun cacheFileFor(context: Context, trackId: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(trackId.toByteArray())
        val key = buildString(20) {
            for (i in 0 until 10) {
                append((digest[i].toInt() and 0xFF).toString(16).padStart(2, '0'))
            }
        }
        return File(File(context.cacheDir, CACHE_DIR), "$key.json")
    }
}
