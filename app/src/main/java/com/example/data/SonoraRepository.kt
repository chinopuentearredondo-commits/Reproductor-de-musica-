package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.db.CustomFolderEntity
import com.example.data.db.DailyListeningEntity
import com.example.data.db.ImportedTrackEntity
import com.example.data.db.PlaylistEntity
import com.example.data.db.PlaylistTrackEntity
import com.example.data.db.SonoraDatabase
import com.example.data.db.TrackMetaEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class SonoraRepository(
    private val context: Context,
    private val database: SonoraDatabase,
    private val preferences: PreferencesRepository,
    private val scanner: AudioScanner,
    private val demoGenerator: DemoAudioGenerator,
) {
    private val _mediaStoreTracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _hasCompletedInitialLoad = MutableStateFlow(false)
    val hasCompletedInitialLoad: StateFlow<Boolean> = _hasCompletedInitialLoad.asStateFlow()

    private val _hasPermission = MutableStateFlow(scanner.hasAudioPermission())
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    val allRawTracks: Flow<List<AudioTrack>> = combine(
        _mediaStoreTracks,
        database.importedTrackDao().observeAll(),
        database.trackMetaDao().observeAll(),
    ) { msTracks, imported, metas ->
        val metaMap = metas.associateBy { it.trackId }
        val importedAsTracks = imported.map { it.toAudioTrack() }
        (msTracks + importedAsTracks)
            .distinctBy { it.id }
            .map { track ->
                val meta = metaMap[track.id]
                if (meta != null) {
                    track.copy(
                        rating = meta.rating,
                        lastPlayedMs = meta.lastPlayedMs,
                        playCount = meta.playCount,
                        totalListenedMs = meta.totalListenedMs,
                    )
                } else track
            }
    }

    val folders: Flow<List<AudioFolder>> = combine(
        allRawTracks,
        database.customFolderDao().observeFolders(),
        preferences.userPreferences,
    ) { tracks, safFolders, prefs ->
        val safSet = safFolders.map { it.treeUri }.toSet()
        val grouped = tracks.groupBy { it.folderPath }
        val builtFolders = grouped.map { (path, list) ->
            AudioFolder(
                path = path,
                name = list.firstOrNull()?.folderName ?: path.substringAfterLast('/'),
                trackCount = list.size,
                formats = list.map { it.format.uppercase() }.toSet(),
                isEnabled = path !in prefs.disabledFolders,
                isSafFolder = path in safSet,
            )
        }
        val emptySaf = safFolders
            .filter { it.treeUri !in grouped.keys }
            .map {
                AudioFolder(
                    path = it.treeUri,
                    name = it.displayName,
                    trackCount = 0,
                    formats = emptySet(),
                    isEnabled = it.treeUri !in prefs.disabledFolders,
                    isSafFolder = true,
                )
            }
        (builtFolders + emptySaf).sortedBy { it.name.lowercase() }
    }

    val filteredSortedTracks: Flow<List<AudioTrack>> = combine(
        allRawTracks,
        preferences.userPreferences,
    ) { tracks, prefs ->
        val filtered = tracks.filter { track ->
            val folderAllowed = track.folderPath !in prefs.disabledFolders
            val durationAllowed = !prefs.displayOptions.hideShortClips || track.durationMs >= 20_000L
            folderAllowed && durationAllowed
        }
        applySorting(filtered, prefs.displayOptions)
    }

    val playlists: Flow<List<PlaylistSummary>> = combine(
        database.playlistDao().observePlaylists(),
        database.playlistDao().observeAllPlaylistTracks(),
    ) { entities, crossRefs ->
        val byPlaylist = crossRefs.groupBy { it.playlistId }
        entities.map { entity ->
            val trackIds = byPlaylist[entity.id]?.sortedBy { it.orderIndex }?.map { it.trackId } ?: emptyList()
            PlaylistSummary(
                id = entity.id,
                name = entity.name,
                trackCount = trackIds.size,
                createdAtMs = entity.createdAtMs,
                trackIds = trackIds,
            )
        }
    }

    val listeningStats: Flow<ListeningStatsSummary> = database.listeningStatsDao().observeAllDays().combine(
        MutableStateFlow(0L), // Placeholder combined with live session in ViewModel
    ) { days, _ ->
        val dayMap = days.associate { it.dayKey to it.durationMs }
        val todayKey = formatDayKey(System.currentTimeMillis())
        val todayMs = dayMap[todayKey] ?: 0L
        val totalMs = days.sumOf { it.durationMs }

        val cal = Calendar.getInstance()
        val labelFmt = SimpleDateFormat("EEE", Locale.forLanguageTag("es"))
        val bars = (6 downTo 0).map { offset ->
            val dayCal = cal.clone() as Calendar
            dayCal.add(Calendar.DAY_OF_YEAR, -offset)
            val key = formatDayKey(dayCal.timeInMillis)
            val rawLabel = labelFmt.format(dayCal.time).replace(".", "").take(3)
            val label = rawLabel.replaceFirstChar { it.uppercase() }
            DailyListeningBar(
                dayKey = key,
                label = label,
                durationMs = dayMap[key] ?: 0L,
            )
        }
        val weekMs = bars.sumOf { it.durationMs }
        ListeningStatsSummary(
            todayMs = todayMs,
            weekMs = weekMs,
            totalMs = totalMs,
            sessionMs = 0L,
            dailyBars = bars,
        )
    }

    fun refreshPermissionState() {
        _hasPermission.value = scanner.hasAudioPermission()
    }

    fun markInitialLoadComplete() {
        _hasCompletedInitialLoad.value = true
    }

    suspend fun rescanAll(): Int {
        _isScanning.value = true
        return try {
            refreshPermissionState()
            val ms = scanner.scanMediaStore()
            _mediaStoreTracks.value = ms
            ms.size
        } finally {
            _isScanning.value = false
            _hasCompletedInitialLoad.value = true
        }
    }

    suspend fun addSafFolder(treeUri: Uri): Int {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val (name, imported) = scanner.scanSafTree(treeUri)
        database.customFolderDao().insertFolder(
            CustomFolderEntity(treeUri = treeUri.toString(), displayName = name),
        )
        if (imported.isNotEmpty()) {
            database.importedTrackDao().insertAll(imported)
        }
        return imported.size
    }

    suspend fun removeSafFolder(treeUri: String) {
        database.importedTrackDao().deleteByFolder(treeUri)
        database.customFolderDao().deleteFolder(treeUri)
    }

    suspend fun importAudioFiles(uris: List<Uri>): Int {
        val imported = mutableListOf<ImportedTrackEntity>()
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            scanner.importSingleAudioUri(uri)?.let { imported.add(it) }
        }
        if (imported.isNotEmpty()) {
            database.importedTrackDao().insertAll(imported)
        }
        return imported.size
    }

    suspend fun createLocalDemoTracks(): Int {
        val tracks = demoGenerator.generateLocalDemoTracks()
        database.importedTrackDao().insertAll(tracks)
        return tracks.size
    }

    suspend fun removeLocalDemoTracks() {
        database.importedTrackDao().deleteLocalDemos()
    }

    suspend fun setTrackRating(trackId: String, rating: Int) {
        val existing = database.trackMetaDao().getById(trackId)
        val clamped = rating.coerceIn(0, 5)
        database.trackMetaDao().upsert(
            (existing ?: TrackMetaEntity(trackId = trackId)).copy(rating = clamped),
        )
    }

    suspend fun recordTrackStarted(trackId: String, updateLastPlayed: Boolean) {
        val existing = database.trackMetaDao().getById(trackId) ?: TrackMetaEntity(trackId = trackId)
        database.trackMetaDao().upsert(
            existing.copy(
                lastPlayedMs = if (updateLastPlayed) System.currentTimeMillis() else existing.lastPlayedMs,
                playCount = existing.playCount + 1,
            ),
        )
    }

    suspend fun addListeningDuration(trackId: String, deltaMs: Long) {
        if (deltaMs <= 0L) return
        val existing = database.trackMetaDao().getById(trackId) ?: TrackMetaEntity(trackId = trackId)
        database.trackMetaDao().upsert(
            existing.copy(totalListenedMs = existing.totalListenedMs + deltaMs),
        )
        val todayKey = formatDayKey(System.currentTimeMillis())
        val day = database.listeningStatsDao().getDay(todayKey)
        database.listeningStatsDao().upsertDay(
            DailyListeningEntity(
                dayKey = todayKey,
                durationMs = (day?.durationMs ?: 0L) + deltaMs,
            ),
        )
    }

    suspend fun resetListeningStats() {
        database.listeningStatsDao().clearAll()
        database.trackMetaDao().resetAllStats()
    }

    suspend fun createPlaylist(name: String, initialTrackIds: List<String> = emptyList()): Long {
        val clean = name.trim().ifBlank { "Mi lista" }
        val id = database.playlistDao().insertPlaylist(PlaylistEntity(name = clean))
        if (initialTrackIds.isNotEmpty()) {
            val refs = initialTrackIds.mapIndexed { idx, tid ->
                PlaylistTrackEntity(playlistId = id, trackId = tid, orderIndex = idx)
            }
            database.playlistDao().insertPlaylistTracks(refs)
        }
        return id
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim().ifBlank { return }
        database.playlistDao().updatePlaylistName(playlistId, clean)
    }

    suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        val baseOffset = (System.currentTimeMillis() / 1000L).toInt().coerceAtLeast(1)
        val refs = trackIds.mapIndexed { idx, tid ->
            PlaylistTrackEntity(playlistId = playlistId, trackId = tid, orderIndex = baseOffset + idx)
        }
        database.playlistDao().insertPlaylistTracks(refs)
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        database.playlistDao().removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        database.playlistDao().clearPlaylistTracks(playlistId)
        database.playlistDao().deletePlaylist(playlistId)
    }

    companion object {
        fun formatDayKey(millis: Long): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
        }

        fun applySorting(tracks: List<AudioTrack>, options: ListDisplayOptions): List<AudioTrack> {
            val sorted = when (options.sortOption) {
                SortOption.TITLE -> tracks.sortedBy { it.title.lowercase() }
                SortOption.ALBUM -> tracks.sortedWith(compareBy({ it.album.lowercase() }, { it.title.lowercase() }))
                SortOption.YEAR -> tracks.sortedWith(compareBy({ it.year }, { it.title.lowercase() }))
                SortOption.YEAR_ALBUM -> tracks.sortedWith(compareBy({ it.year }, { it.album.lowercase() }, { it.title.lowercase() }))
                SortOption.DATE_ADDED -> tracks.sortedBy { it.dateAddedSec }
                SortOption.DATE_MODIFIED -> tracks.sortedBy { it.dateModifiedSec }
                SortOption.RATING -> tracks.sortedWith(compareBy({ it.rating }, { it.title.lowercase() }))
                SortOption.DURATION -> tracks.sortedBy { it.durationMs }
                SortOption.FORMAT -> tracks.sortedWith(compareBy({ it.format.lowercase() }, { it.title.lowercase() }))
                SortOption.PLAY_COUNT -> tracks.sortedWith(compareBy({ it.playCount }, { it.totalListenedMs }, { it.title.lowercase() }))
                SortOption.LAST_PLAYED -> tracks.sortedBy { it.lastPlayedMs }
            }
            return if (options.reverseOrder) sorted.reversed() else sorted
        }
    }
}

private fun ImportedTrackEntity.toAudioTrack(): AudioTrack = AudioTrack(
    id = id,
    contentUri = contentUri,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    format = format,
    mimeType = mimeType,
    folderPath = folderPath,
    folderName = folderName,
    albumArtUri = null,
    year = year,
    dateAddedSec = dateAddedSec,
    dateModifiedSec = dateModifiedSec,
    fileSizeBytes = fileSizeBytes,
    isLocalDemo = isLocalDemo,
)
