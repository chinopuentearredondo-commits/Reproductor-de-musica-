package com.example.data

import androidx.annotation.StringRes
import com.example.R

enum class SortOption(@StringRes val labelRes: Int, @StringRes val subtitleRes: Int? = null) {
    TITLE(R.string.sort_title),
    ALBUM(R.string.sort_album),
    YEAR(R.string.sort_year),
    YEAR_ALBUM(R.string.sort_year_album),
    DATE_ADDED(R.string.sort_date_added),
    DATE_MODIFIED(R.string.sort_date_modified, R.string.sort_date_modified_sub),
    RATING(R.string.sort_rating),
    DURATION(R.string.sort_duration),
    FORMAT(R.string.sort_format),
    LAST_PLAYED(R.string.sort_last_played, R.string.sort_last_played_sub),
}

enum class RepeatModeState {
    OFF, ALL, ONE
}

enum class NavTab {
    LIBRARY, CONTROL, SEARCH, QUEUE
}

enum class LibraryViewMode {
    SONGS,
    CATEGORIES,
    FOLDERS,
    ALBUMS,
    ARTISTS,
    FORMATS,
    RATED,
}

enum class ThumbnailStyle {
    PILL,
    SQUARE,
    CIRCLE,
}

data class AudioTrack(
    val id: String,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val format: String,
    val mimeType: String,
    val folderPath: String,
    val folderName: String,
    val albumArtUri: String? = null,
    val year: Int = 0,
    val dateAddedSec: Long = 0L,
    val dateModifiedSec: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val rating: Int = 0,
    val lastPlayedMs: Long = 0L,
    val playCount: Int = 0,
    val totalListenedMs: Long = 0L,
    val isLocalDemo: Boolean = false,
)

data class AudioFolder(
    val path: String,
    val name: String,
    val trackCount: Int,
    val formats: Set<String>,
    val isEnabled: Boolean,
    val isSafFolder: Boolean = false,
)

data class ListDisplayOptions(
    val sortOption: SortOption = SortOption.DATE_MODIFIED,
    val reverseOrder: Boolean = true,
    val showFormatBadge: Boolean = true,
    val thumbnailStyle: ThumbnailStyle = ThumbnailStyle.PILL,
    val hideShortClips: Boolean = false,
)

data class UserPreferences(
    val displayOptions: ListDisplayOptions = ListDisplayOptions(),
    val disabledFolders: Set<String> = emptySet(),
    val enabledFoldersOnly: Set<String> = emptySet(),
    val autoFloatingBubbleOnExit: Boolean = true,
    val sleepFadeOut: Boolean = true,
)

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val totalMs: Long = 0L,
    val stopAtEndOfTrack: Boolean = false,
    val fadeOutEnabled: Boolean = true,
)

data class ListeningStatsSummary(
    val todayMs: Long = 0L,
    val weekMs: Long = 0L,
    val totalMs: Long = 0L,
    val sessionMs: Long = 0L,
    val dailyBars: List<DailyListeningBar> = emptyList(),
)

data class DailyListeningBar(
    val dayKey: String,
    val label: String,
    val durationMs: Long,
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val createdAtMs: Long,
    val trackIds: List<String> = emptyList(),
)

data class EqualizerBandUi(
    val index: Short,
    val centerFreqHz: Int,
    val levelMb: Short,
    val minMb: Short,
    val maxMb: Short,
)

data class EqualizerState(
    val isAvailable: Boolean = false,
    val isEnabled: Boolean = false,
    val bands: List<EqualizerBandUi> = emptyList(),
    val presetNames: List<String> = emptyList(),
    val currentPresetIndex: Int = -1,
)

data class PlaybackUiState(
    val currentTrack: AudioTrack? = null,
    val queue: List<AudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val isInAppBubbleVisible: Boolean = false,
    val isNowPlayingOpen: Boolean = false,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val audioSessionId: Int = 0,
)
