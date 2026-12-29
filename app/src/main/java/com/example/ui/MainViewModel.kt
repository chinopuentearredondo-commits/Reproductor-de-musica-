package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AnimatedThemeStyle
import com.example.data.AppThemeStyle
import com.example.data.AudioFolder
import com.example.data.AudioTrack
import com.example.data.BackgroundConfig
import com.example.data.BackgroundPreset
import com.example.data.EqualizerState
import com.example.data.FloatingBubbleConfig
import com.example.data.ImportedPlaylistData
import com.example.data.LibraryViewMode
import com.example.data.ListeningStatsSummary
import com.example.data.NavTab
import com.example.data.NowPlayingStyle
import com.example.data.PlaybackUiState
import com.example.data.PlaylistSummary
import com.example.data.PreferencesRepository
import com.example.data.RamCacheProfile
import com.example.data.RefreshRateMode
import com.example.data.ScreenEdgeShape
import com.example.data.SonoraRepository
import com.example.data.SortOption
import com.example.data.ThumbnailStyle
import com.example.data.UserPreferences
import com.example.playback.PlaybackController
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryHeaderState(
    val title: String = "Todas las canciones",
    val subtitle: String? = null,
    val viewMode: LibraryViewMode = LibraryViewMode.SONGS,
    val activeFilterFolderPath: String? = null,
    val activeFilterAlbum: String? = null,
    val activeFilterArtist: String? = null,
    val activeFilterFormat: String? = null,
    val activeFilterRatedOnly: Boolean = false,
    val activeFilterMostPlayedOnly: Boolean = false,
    val activePlaylistId: Long? = null,
)

data class DialogsState(
    val showContextMenu: Boolean = false,
    val showListOptionsSheet: Boolean = false,
    val showDisplaySettings: Boolean = false,
    val showFolderPicker: Boolean = false,
    val showSleepTimerSheet: Boolean = false,
    val showCreatePlaylistDialog: Boolean = false,
    val showRenamePlaylist: PlaylistSummary? = null,
    val showAddToPlaylistSheet: List<String>? = null,
    val showThemePickerSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showLyricsSheet: Boolean = false,
)

class MainViewModel(
    private val repository: SonoraRepository,
    private val preferences: PreferencesRepository,
    val playbackController: PlaybackController,
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(NavTab.LIBRARY)
    val selectedTab: StateFlow<NavTab> = _selectedTab.asStateFlow()

    private val _libraryHeader = MutableStateFlow(LibraryHeaderState())
    val libraryHeader: StateFlow<LibraryHeaderState> = _libraryHeader.asStateFlow()

    private val _dialogs = MutableStateFlow(DialogsState())
    val dialogs: StateFlow<DialogsState> = _dialogs.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFormatFilter = MutableStateFlow<String?>(null)
    val searchFormatFilter: StateFlow<String?> = _searchFormatFilter.asStateFlow()

    private val _isSelectionMode = MutableStateFlow(false)
    val isSelectionMode: StateFlow<Boolean> = _isSelectionMode.asStateFlow()

    private val _selectedTrackIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedTrackIds: StateFlow<Set<String>> = _selectedTrackIds.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val isScanning: StateFlow<Boolean> = repository.isScanning
    val hasCompletedInitialLoad: StateFlow<Boolean> = repository.hasCompletedInitialLoad
    val hasPermission: StateFlow<Boolean> = repository.hasPermission

    val userPreferences: StateFlow<UserPreferences> = preferences.userPreferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences(),
    )

    val allRawTracks: StateFlow<List<AudioTrack>> = repository.allRawTracks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val baseLibraryTracks: StateFlow<List<AudioTrack>> = repository.filteredSortedTracks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val folders: StateFlow<List<AudioFolder>> = repository.folders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val playlists: StateFlow<List<PlaylistSummary>> = repository.playlists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val mostPlayedTracks: StateFlow<List<AudioTrack>> = allRawTracks
        .combine(_libraryHeader) { tracks, _ ->
            tracks
                .filter { it.playCount > 0 || it.totalListenedMs > 0L }
                .sortedWith(
                    compareByDescending<AudioTrack> { it.playCount }
                        .thenByDescending { it.totalListenedMs }
                        .thenBy { it.title.lowercase() },
                )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    val visibleLibraryTracks: StateFlow<List<AudioTrack>> = combine(
        baseLibraryTracks,
        allRawTracks,
        _libraryHeader,
        playlists,
    ) { tracks, rawTracks, header, allPlaylists ->
        when {
            header.activeFilterFolderPath != null -> tracks.filter { it.folderPath == header.activeFilterFolderPath }
            header.activeFilterAlbum != null -> tracks.filter { it.album == header.activeFilterAlbum }
            header.activeFilterArtist != null -> tracks.filter { it.artist == header.activeFilterArtist }
            header.activeFilterFormat != null -> tracks.filter { it.format.equals(header.activeFilterFormat, ignoreCase = true) }
            header.activeFilterRatedOnly -> rawTracks.filter { it.rating > 0 }.sortedByDescending { it.rating }
            header.activeFilterMostPlayedOnly -> rawTracks
                .filter { it.playCount > 0 || it.totalListenedMs > 0L }
                .sortedWith(
                    compareByDescending<AudioTrack> { it.playCount }
                        .thenByDescending { it.totalListenedMs }
                        .thenBy { it.title.lowercase() },
                )
            header.activePlaylistId != null -> {
                val pl = allPlaylists.firstOrNull { it.id == header.activePlaylistId }
                val byId = rawTracks.associateBy { it.id }
                pl?.trackIds?.mapNotNull { byId[it] } ?: emptyList()
            }
            else -> tracks
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val searchResults: StateFlow<List<AudioTrack>> = combine(
        baseLibraryTracks,
        _searchQuery,
        _searchFormatFilter,
    ) { tracks, query, fmt ->
        val q = query.trim().lowercase()
        tracks.filter { track ->
            val fmtMatch = fmt == null || track.format.equals(fmt, ignoreCase = true)
            val textMatch = q.isEmpty() ||
                track.title.lowercase().contains(q) ||
                track.artist.lowercase().contains(q) ||
                track.album.lowercase().contains(q) ||
                track.folderName.lowercase().contains(q) ||
                track.format.lowercase().contains(q)
            fmtMatch && textMatch
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val listeningStats: StateFlow<ListeningStatsSummary> = combine(
        repository.listeningStats,
        playbackController.sessionListenedMs,
    ) { summary, sessionMs ->
        summary.copy(sessionMs = sessionMs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ListeningStatsSummary(),
    )

    val playbackState: StateFlow<PlaybackUiState> = playbackController.playbackState
    val playbackPositionMs: StateFlow<Long> = playbackController.playbackPositionMs
    val equalizerState: StateFlow<EqualizerState> = playbackController.equalizerState

    init {
        viewModelScope.launch {
            repository.refreshPermissionState()
            if (repository.hasPermission.value) {
                repository.rescanAll()
            } else {
                repository.markInitialLoadComplete()
            }
        }
        viewModelScope.launch {
            allRawTracks.collect { updated ->
                playbackController.refreshTrackMetadata(updated)
            }
        }
    }

    fun selectTab(tab: NavTab) {
        _selectedTab.value = tab
    }

    fun onPermissionResult(granted: Boolean) {
        repository.refreshPermissionState()
        if (granted) {
            rescanLibrary()
        } else {
            _messages.tryEmit("Puedes agregar carpetas manualmente o crear pistas de prueba")
        }
    }

    fun rescanLibrary() {
        viewModelScope.launch {
            _messages.tryEmit("Escaneando carpetas de audio…")
            val count = repository.rescanAll()
            val total = allRawTracks.value.size
            _messages.tryEmit("Biblioteca actualizada ($total canciones, $count del sistema)")
        }
    }

    fun addSafFolder(uri: Uri) {
        viewModelScope.launch {
            val added = repository.addSafFolder(uri)
            if (added > 0) {
                _messages.tryEmit("Carpeta agregada con $added canciones")
            } else {
                _messages.tryEmit("Carpeta agregada (no se encontraron archivos de audio)")
            }
        }
    }

    fun removeSafFolder(uri: String) {
        viewModelScope.launch {
            repository.removeSafFolder(uri)
            _messages.tryEmit("Carpeta eliminada de la lista")
        }
    }

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = repository.importAudioFiles(uris)
            _messages.tryEmit("Se importaron $added archivos de audio")
        }
    }

    fun createDemoTracks() {
        viewModelScope.launch {
            val count = repository.createLocalDemoTracks()
            _messages.tryEmit("Se generaron $count pistas locales de prueba")
        }
    }

    fun removeDemoTracks() {
        viewModelScope.launch {
            repository.removeLocalDemoTracks()
            _messages.tryEmit("Pistas de prueba eliminadas")
        }
    }

    fun toggleFolderEnabled(folderPath: String, enabled: Boolean) {
        viewModelScope.launch {
            preferences.toggleFolderEnabled(folderPath, enabled)
        }
    }

    fun setSortOption(option: SortOption) {
        viewModelScope.launch { preferences.setSortOption(option) }
    }

    fun setReverseOrder(reverse: Boolean) {
        viewModelScope.launch { preferences.setReverseOrder(reverse) }
    }

    fun setShowFormatBadge(show: Boolean) {
        viewModelScope.launch { preferences.setShowFormatBadge(show) }
    }

    fun setThumbnailStyle(style: ThumbnailStyle) {
        viewModelScope.launch { preferences.setThumbnailStyle(style) }
    }

    fun setListLayoutMode(mode: com.example.data.TrackListLayoutMode) {
        viewModelScope.launch { preferences.setListLayoutMode(mode) }
    }

    fun setHideShortClips(hide: Boolean) {
        viewModelScope.launch { preferences.setHideShortClips(hide) }
    }

    fun setAutoFloatingBubble(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoFloatingBubble(enabled) }
    }

    fun updateBubbleConfig(transform: (FloatingBubbleConfig) -> FloatingBubbleConfig) {
        viewModelScope.launch {
            val next = transform(userPreferences.value.bubbleConfig)
            preferences.saveBubbleConfig(next)
        }
    }

    fun resetBubbleConfig() {
        viewModelScope.launch {
            preferences.saveBubbleConfig(FloatingBubbleConfig())
        }
    }

    fun setAppThemeStyle(style: AppThemeStyle) {
        viewModelScope.launch {
            preferences.setAppThemeStyle(style)
            _messages.tryEmit("Estilo: ${style.displayName}")
        }
    }

    fun setAnimatedThemeStyle(style: AnimatedThemeStyle) {
        viewModelScope.launch {
            preferences.setAnimatedThemeStyle(style)
            _messages.tryEmit("Tema animado: ${style.displayName}")
        }
    }

    fun selectBackgroundPreset(preset: BackgroundPreset) {
        viewModelScope.launch {
            val current = userPreferences.value.backgroundConfig
            preferences.saveBackgroundConfig(current.copy(preset = preset))
        }
    }

    fun updateBackgroundConfig(transform: (BackgroundConfig) -> BackgroundConfig) {
        viewModelScope.launch {
            val next = transform(userPreferences.value.backgroundConfig)
            preferences.saveBackgroundConfig(next)
        }
    }

    fun setCustomBackgroundImage(path: String) {
        viewModelScope.launch {
            val current = userPreferences.value.backgroundConfig
            preferences.saveBackgroundConfig(
                current.copy(
                    preset = BackgroundPreset.CUSTOM,
                    customImagePath = path,
                ),
            )
            _messages.tryEmit("Fondo personalizado aplicado")
        }
    }

    fun resetBackgroundConfig() {
        viewModelScope.launch {
            preferences.saveBackgroundConfig(BackgroundConfig())
            _messages.tryEmit("Fondo restablecido")
        }
    }

    fun setNowPlayingStyle(style: NowPlayingStyle) {
        viewModelScope.launch {
            preferences.setNowPlayingStyle(style)
        }
    }

    fun toggleNowPlayingStyle() {
        val current = userPreferences.value.nowPlayingStyle
        val next = if (current == NowPlayingStyle.CLASSIC) NowPlayingStyle.COMPACT_WAVE else NowPlayingStyle.CLASSIC
        setNowPlayingStyle(next)
    }

    fun setGameModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val next = userPreferences.value.performanceConfig.copy(gameModeEnabled = enabled)
            preferences.savePerformanceConfig(next)
            _messages.tryEmit(
                if (enabled) "Modo Juego activado: bajo consumo de CPU y RAM"
                else "Modo Juego desactivado",
            )
        }
    }

    fun setPerformanceModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val next = userPreferences.value.performanceConfig.copy(performanceModeEnabled = enabled)
            preferences.savePerformanceConfig(next)
            _messages.tryEmit(
                if (enabled) "Modo rendimiento activado: sin fondo animado, desenfoque ni sombras"
                else "Modo rendimiento desactivado",
            )
        }
    }

    fun setAutoOptimizeOnExit(enabled: Boolean) {
        viewModelScope.launch {
            val next = userPreferences.value.performanceConfig.copy(autoOptimizeOnExit = enabled)
            preferences.savePerformanceConfig(next)
        }
    }

    fun setRefreshRateMode(mode: RefreshRateMode) {
        viewModelScope.launch {
            val next = userPreferences.value.performanceConfig.copy(refreshRateMode = mode)
            preferences.savePerformanceConfig(next)
            _messages.tryEmit("Refresco: ${mode.displayName}")
        }
    }

    fun setRamCacheProfile(profile: RamCacheProfile) {
        viewModelScope.launch {
            val next = userPreferences.value.performanceConfig.copy(ramCacheProfile = profile)
            preferences.savePerformanceConfig(next)
            _messages.tryEmit("Memoria caché: ${profile.displayName}")
        }
    }

    fun setListPreloadCount(count: Int) {
        val clamped = count.coerceIn(0, 30)
        viewModelScope.launch {
            val next = userPreferences.value.performanceConfig.copy(listPreloadCount = clamped)
            preferences.savePerformanceConfig(next)
        }
    }

    fun setScreenEdgeShape(shape: ScreenEdgeShape) {
        viewModelScope.launch {
            val next = userPreferences.value.performanceConfig.copy(screenEdgeShape = shape)
            preferences.savePerformanceConfig(next)
            _messages.tryEmit("Bordes RGB: ${shape.displayName}")
        }
    }

    fun showMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    fun navigateLibraryCategories() {
        clearSelection()
        _libraryHeader.value = LibraryHeaderState(
            title = "Biblioteca",
            viewMode = LibraryViewMode.CATEGORIES,
        )
    }

    fun openLibraryMode(mode: LibraryViewMode, title: String) {
        clearSelection()
        _libraryHeader.value = LibraryHeaderState(
            title = title,
            viewMode = mode,
        )
    }

    fun openAllSongs() {
        clearSelection()
        _libraryHeader.value = LibraryHeaderState(
            title = "Todas las canciones",
            viewMode = LibraryViewMode.SONGS,
        )
    }

    fun openFolderFilter(folder: AudioFolder) {
        clearSelection()
        _libraryHeader.value = LibraryHeaderState(
            title = folder.name,
            subtitle = folder.path,
            viewMode = LibraryViewMode.SONGS,
            activeFilterFolderPath = folder.path,
        )
    }

    fun openAlbumFilter(album: String) {
        clearSelection()
        _libraryHeader.value = LibraryHeaderState(
            title = album,
            viewMode = LibraryViewMode.SONGS,
            activeFilterAlbum = album,
        )
    }

    fun openArtistFilter(artist: String) {
        clearSelection()
        _libraryHeader.value = LibraryHeaderState(
            title = artist,
            viewMode = LibraryViewMode.SONGS,
            activeFilterArtist = artist,
        )
    }

    fun openFormatFilter(format: String) {
        clearSelection()
        _libraryHeader.value = LibraryHeaderState(
            title = "Formato ${format.uppercase()}",
            viewMode = LibraryViewMode.SONGS,
            activeFilterFormat = format,
        )
    }

    fun openRatedSongs() {
        clearSelection()
        _libraryHeader.value = LibraryHeaderState(
            title = "Mejor puntuadas",
            viewMode = LibraryViewMode.SONGS,
            activeFilterRatedOnly = true,
        )
    }

    fun openMostPlayedSongs() {
        clearSelection()
        _selectedTab.value = NavTab.LIBRARY
        _libraryHeader.value = LibraryHeaderState(
            title = "Más escuchadas",
            subtitle = "Ranking por reproducciones y tiempo",
            viewMode = LibraryViewMode.SONGS,
            activeFilterMostPlayedOnly = true,
        )
    }

    fun openPlaylist(playlist: PlaylistSummary) {
        clearSelection()
        _selectedTab.value = NavTab.LIBRARY
        _libraryHeader.value = LibraryHeaderState(
            title = playlist.name,
            subtitle = "${playlist.trackCount} canciones",
            viewMode = LibraryViewMode.SONGS,
            activePlaylistId = playlist.id,
        )
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSearchFormatFilter(format: String?) {
        _searchFormatFilter.value = if (_searchFormatFilter.value == format) null else format
    }

    fun playTrackFromList(tracks: List<AudioTrack>, track: AudioTrack) {
        val index = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.playQueue(tracks, index, shuffle = false)
    }

    fun playShuffled(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        playbackController.playQueue(tracks, 0, shuffle = true)
    }

    fun setTrackRating(trackId: String, rating: Int) {
        viewModelScope.launch {
            repository.setTrackRating(trackId, rating)
        }
    }

    fun resetListeningStats() {
        viewModelScope.launch {
            repository.resetListeningStats()
            playbackController.resetSessionCounter()
            _messages.tryEmit("Contador de tiempo reiniciado")
        }
    }

    fun toggleSelectionMode(active: Boolean) {
        _isSelectionMode.value = active
        if (!active) _selectedTrackIds.value = emptySet()
    }

    fun toggleTrackSelected(trackId: String) {
        _selectedTrackIds.update { set ->
            if (trackId in set) set - trackId else set + trackId
        }
    }

    fun selectAllVisible() {
        _selectedTrackIds.value = visibleLibraryTracks.value.map { it.id }.toSet()
    }

    fun clearSelection() {
        _isSelectionMode.value = false
        _selectedTrackIds.value = emptySet()
    }

    fun enqueueSelectedTracks() {
        val selected = _selectedTrackIds.value
        val tracks = visibleLibraryTracks.value.filter { it.id in selected }
        if (tracks.isNotEmpty()) {
            playbackController.addTracksToQueue(tracks)
            _messages.tryEmit("${tracks.size} canciones añadidas a la cola")
        }
        clearSelection()
    }

    fun createPlaylist(name: String, trackIds: List<String> = emptyList()) {
        val clean = name.trim().ifBlank { "Mi lista" }
        viewModelScope.launch {
            repository.createPlaylist(clean, trackIds)
            _messages.tryEmit("Lista \"$clean\" creada")
            updateDialogs { it.copy(showCreatePlaylistDialog = false) }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim().ifBlank { return }
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, clean)
            if (_libraryHeader.value.activePlaylistId == playlistId) {
                _libraryHeader.update { it.copy(title = clean) }
            }
            _messages.tryEmit("Lista renombrada a \"$clean\"")
            updateDialogs { it.copy(showRenamePlaylist = null) }
        }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        viewModelScope.launch {
            repository.addTracksToPlaylist(playlistId, trackIds)
            _messages.tryEmit("Canciones añadidas a la lista")
            updateDialogs { it.copy(showAddToPlaylistSheet = null) }
            clearSelection()
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, trackId)
            _messages.tryEmit("Canción quitada de la lista")
        }
    }

    fun importPlaylists(imported: List<ImportedPlaylistData>) {
        if (imported.isEmpty()) {
            _messages.tryEmit("No se encontraron listas válidas en el archivo")
            return
        }
        viewModelScope.launch {
            var totalMatched = 0
            imported.forEach { pl ->
                repository.createPlaylist(pl.name, pl.matchedTrackIds)
                totalMatched += pl.matchedTrackIds.size
            }
            _messages.tryEmit(
                "Se importaron ${imported.size} lista(s) ($totalMatched canciones encontradas)",
            )
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            if (_libraryHeader.value.activePlaylistId == playlistId) {
                openAllSongs()
            }
            _messages.tryEmit("Lista eliminada")
        }
    }

    fun updateDialogs(transform: (DialogsState) -> DialogsState) {
        _dialogs.update(transform)
    }

    fun handleBackPressed(): Boolean {
        val d = _dialogs.value
        if (d.showContextMenu || d.showListOptionsSheet || d.showDisplaySettings ||
            d.showFolderPicker || d.showSleepTimerSheet || d.showCreatePlaylistDialog ||
            d.showRenamePlaylist != null || d.showAddToPlaylistSheet != null ||
            d.showThemePickerSheet || d.showSettingsSheet || d.showLyricsSheet
        ) {
            _dialogs.value = DialogsState()
            return true
        }
        if (playbackState.value.isInAppBubbleVisible) {
            playbackController.setInAppBubbleVisible(false)
            return true
        }
        if (playbackState.value.isNowPlayingOpen) {
            playbackController.setNowPlayingOpen(false)
            return true
        }
        if (_isSelectionMode.value) {
            clearSelection()
            return true
        }
        val header = _libraryHeader.value
        if (_selectedTab.value == NavTab.LIBRARY) {
            if (header.activeFilterFolderPath != null || header.activeFilterAlbum != null ||
                header.activeFilterArtist != null || header.activeFilterFormat != null ||
                header.activeFilterRatedOnly || header.activeFilterMostPlayedOnly ||
                header.activePlaylistId != null || header.viewMode != LibraryViewMode.SONGS
            ) {
                if (header.viewMode == LibraryViewMode.CATEGORIES) {
                    openAllSongs()
                } else {
                    navigateLibraryCategories()
                }
                return true
            }
        } else {
            _selectedTab.value = NavTab.LIBRARY
            return true
        }
        return false
    }

    class Factory(
        private val repository: SonoraRepository,
        private val preferences: PreferencesRepository,
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, preferences, playbackController) as T
        }
    }
}
