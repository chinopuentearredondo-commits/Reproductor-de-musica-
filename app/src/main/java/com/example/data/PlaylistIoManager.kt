package com.example.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

data class ImportedPlaylistData(
    val name: String,
    val matchedTrackIds: List<String>,
    val totalEntries: Int,
)

/**
 * Exports and imports custom playlists in both Music 3000 JSON (.json)
 * and universal M3U8 (.m3u8) formats via Android Storage Access Framework.
 */
object PlaylistIoManager {

    fun buildPlaylistJson(playlist: PlaylistSummary, allTracks: List<AudioTrack>): String {
        val byId = allTracks.associateBy { it.id }
        val resolved = playlist.trackIds.mapNotNull { byId[it] }
        val root = JSONObject().apply {
            put("app", "Music 3000")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("name", playlist.name)
            put(
                "tracks",
                JSONArray().apply {
                    resolved.forEach { t ->
                        put(
                            JSONObject().apply {
                                put("id", t.id)
                                put("title", t.title)
                                put("artist", t.artist)
                                put("album", t.album)
                                put("durationMs", t.durationMs)
                                put("format", t.format)
                                put("contentUri", t.contentUri)
                            },
                        )
                    }
                },
            )
        }
        return root.toString(2)
    }

    fun buildAllPlaylistsJson(playlists: List<PlaylistSummary>, allTracks: List<AudioTrack>): String {
        val byId = allTracks.associateBy { it.id }
        val root = JSONObject().apply {
            put("app", "Music 3000")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put(
                "playlists",
                JSONArray().apply {
                    playlists.forEach { pl ->
                        put(
                            JSONObject().apply {
                                put("name", pl.name)
                                put(
                                    "tracks",
                                    JSONArray().apply {
                                        pl.trackIds.mapNotNull { byId[it] }.forEach { t ->
                                            put(
                                                JSONObject().apply {
                                                    put("id", t.id)
                                                    put("title", t.title)
                                                    put("artist", t.artist)
                                                    put("album", t.album)
                                                    put("durationMs", t.durationMs)
                                                    put("format", t.format)
                                                    put("contentUri", t.contentUri)
                                                },
                                            )
                                        }
                                    },
                                )
                            },
                        )
                    }
                },
            )
        }
        return root.toString(2)
    }

    fun buildPlaylistM3u(playlist: PlaylistSummary, allTracks: List<AudioTrack>): String {
        val byId = allTracks.associateBy { it.id }
        val resolved = playlist.trackIds.mapNotNull { byId[it] }
        return buildString {
            appendLine("#EXTM3U")
            appendLine("#PLAYLIST:${playlist.name}")
            resolved.forEach { t ->
                val sec = (t.durationMs / 1000L).coerceAtLeast(0L)
                appendLine("#EXTINF:$sec,${t.artist} - ${t.title}")
                appendLine(t.contentUri)
            }
        }
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun readAndParsePlaylists(
        context: Context,
        uri: Uri,
        fallbackName: String,
        allTracks: List<AudioTrack>,
    ): List<ImportedPlaylistData> {
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }
        }.getOrNull() ?: return emptyList()

        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        return if (trimmed.startsWith("{")) {
            parseJsonPlaylists(trimmed, fallbackName, allTracks)
        } else {
            listOf(parseM3uPlaylist(trimmed, fallbackName, allTracks))
        }
    }

    private fun parseJsonPlaylists(
        json: String,
        fallbackName: String,
        allTracks: List<AudioTrack>,
    ): List<ImportedPlaylistData> {
        val results = mutableListOf<ImportedPlaylistData>()
        runCatching {
            val root = JSONObject(json)
            if (root.has("playlists")) {
                val arr = root.getJSONArray("playlists")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("name").ifBlank { "$fallbackName ${i + 1}" }
                    val tracksArr = obj.optJSONArray("tracks") ?: JSONArray()
                    results.add(matchJsonTracks(name, tracksArr, allTracks))
                }
            } else {
                val name = root.optString("name").ifBlank { fallbackName }
                val tracksArr = root.optJSONArray("tracks") ?: JSONArray()
                results.add(matchJsonTracks(name, tracksArr, allTracks))
            }
        }
        return results
    }

    private fun matchJsonTracks(
        name: String,
        tracksArr: JSONArray,
        allTracks: List<AudioTrack>,
    ): ImportedPlaylistData {
        val byId = allTracks.associateBy { it.id }
        val byUri = allTracks.associateBy { it.contentUri }
        val byTitleArtist = allTracks.associateBy {
            "${normalize(it.title)}|${normalize(it.artist)}"
        }
        val byTitle = allTracks.associateBy { normalize(it.title) }

        val matched = LinkedHashSet<String>()
        for (i in 0 until tracksArr.length()) {
            val obj = tracksArr.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val uri = obj.optString("contentUri")
            val title = obj.optString("title")
            val artist = obj.optString("artist")

            val found = byId[id]
                ?: byUri[uri]
                ?: byTitleArtist["${normalize(title)}|${normalize(artist)}"]
                ?: if (title.isNotBlank()) byTitle[normalize(title)] else null

            if (found != null) matched.add(found.id)
        }
        return ImportedPlaylistData(
            name = name,
            matchedTrackIds = matched.toList(),
            totalEntries = tracksArr.length(),
        )
    }

    private fun parseM3uPlaylist(
        text: String,
        fallbackName: String,
        allTracks: List<AudioTrack>,
    ): ImportedPlaylistData {
        val byUri = allTracks.associateBy { it.contentUri }
        val byTitleArtist = allTracks.associateBy {
            "${normalize(it.title)}|${normalize(it.artist)}"
        }
        val byTitle = allTracks.associateBy { normalize(it.title) }

        var playlistName = fallbackName
        var lastExtInfoTitle: String? = null
        var lastExtInfoArtist: String? = null
        var totalEntries = 0
        val matched = LinkedHashSet<String>()

        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            when {
                line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    val candidate = line.substringAfter(":").trim()
                    if (candidate.isNotBlank()) playlistName = candidate
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val info = line.substringAfter(",", "").trim()
                    if (info.contains(" - ")) {
                        lastExtInfoArtist = info.substringBefore(" - ").trim()
                        lastExtInfoTitle = info.substringAfter(" - ").trim()
                    } else if (info.isNotBlank()) {
                        lastExtInfoTitle = info
                        lastExtInfoArtist = null
                    }
                }
                !line.startsWith("#") -> {
                    totalEntries++
                    val fileBaseName = line.substringAfterLast('/').substringAfterLast('\\')
                        .substringBeforeLast('.')
                    val found = byUri[line]
                        ?: if (lastExtInfoTitle != null && lastExtInfoArtist != null) {
                            byTitleArtist["${normalize(lastExtInfoTitle!!)}|${normalize(lastExtInfoArtist!!)}"]
                        } else null
                        ?: lastExtInfoTitle?.let { byTitle[normalize(it)] }
                        ?: byTitle[normalize(fileBaseName)]
                    if (found != null) matched.add(found.id)
                    lastExtInfoTitle = null
                    lastExtInfoArtist = null
                }
            }
        }

        return ImportedPlaylistData(
            name = playlistName,
            matchedTrackIds = matched.toList(),
            totalEntries = totalEntries,
        )
    }

    private fun normalize(text: String): String {
        return text.trim().lowercase().replace(Regex("\\s+"), " ")
    }

    fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_\\- ]"), "_")
            .trim()
            .ifBlank { "lista_music3000" }
            .take(40)
    }
}
