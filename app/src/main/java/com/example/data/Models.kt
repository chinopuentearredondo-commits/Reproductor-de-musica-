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
    PLAY_COUNT(R.string.sort_play_count),
    LAST_PLAYED(R.string.sort_last_played, R.string.sort_last_played_sub),
}

enum class RepeatModeState {
    OFF, ALL, ONE
}

enum class NavTab {
    LIBRARY, EQUALIZER, SEARCH, QUEUE, SETTINGS
}

enum class LibraryViewMode {
    SONGS,
    CATEGORIES,
    FOLDERS,
    ALBUMS,
    ARTISTS,
    FORMATS,
    RATED,
    MOST_PLAYED,
}

enum class ThumbnailStyle {
    PILL,
    SQUARE,
    CIRCLE,
}

enum class TrackListLayoutMode(val displayName: String) {
    COMPACT("Lista compacta"),
    NORMAL("Lista normal"),
    GRID_3("Cuadrícula 3 columnas"),
    GRID_2("Cuadrícula grande");

    fun step(zoomIn: Boolean): TrackListLayoutMode {
        val list = entries
        val idx = list.indexOf(this)
        val next = if (zoomIn) (idx + 1).coerceAtMost(list.lastIndex) else (idx - 1).coerceAtLeast(0)
        return list[next]
    }
}

enum class AppThemeStyle(
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean = true,
) {
    EMERALD_FOREST("Bosque Esmeralda", "Verde oscuro & menta"),
    MIDNIGHT_INDIGO("Medianoche Índigo", "Azul profundo & violeta"),
    AMBER_VINYL("Ámbar Vinilo", "Obsidiana cálida & dorado"),
    CYBER_NEON("Neón Ciber", "Carbono & cian eléctrico"),
    CRIMSON_STUDIO("Carmesí Estudio", "Grafito & rojo coral"),
    OLED_MINIMAL("OLED Puro", "Negro absoluto & plata"),
    PAPER_MINT("Marfil Claro", "Estilo luminoso minimalista", isDark = false),
}

enum class BackgroundPreset(val displayName: String) {
    NONE("Degradado"),
    NEBULA("Nebulosa"),
    WAVES("Ondas"),
    VINYL("Estudio"),
    CUSTOM("Tu foto"),
}

data class BackgroundConfig(
    val preset: BackgroundPreset = BackgroundPreset.NONE,
    val customImagePath: String? = null,
    val dimOverlay: Float = 0.52f,
    val blurDp: Float = 0f,
)

enum class NowPlayingStyle(val displayName: String) {
    CLASSIC("Clásico"),
    COMPACT_WAVE("Onda"),
}

enum class AnimatedThemeStyle(
    val displayName: String,
    val subtitle: String,
) {
    NONE("Estático", "Sin animaciones reactivas (máximo ahorro)"),
    BASS_PULSE("Pulso Bajo", "Halos y ondas al golpe de bajos y silencios"),
    SONIC_AURORA("Aurora Sónica", "Luces fluidas que suben con el volumen"),
    NEON_SPECTRUM("Espectro Neón", "Barras en tiempo real según el ritmo"),
    RGB_FULL("RGB Gamer", "Animación RGB en todo el menú de reproducción"),
}

enum class RefreshRateMode(val displayName: String, val subtitle: String) {
    AUTO("Automático", "Usa la mejor tasa de tu pantalla (hasta 120 Hz)"),
    HZ_120("Máximo 120 Hz", "Prioriza la máxima fluidez en cada animación"),
    HZ_60("Equilibrado 60 Hz", "Ahorra batería y mantiene estabilidad a 60 Hz"),
}

enum class RamCacheProfile(
    val displayName: String,
    val subtitle: String,
    val memoryPercent: Double,
    val diskCacheMb: Long,
    val waveformEntries: Int,
) {
    LOW("Bajo (60 Hz)", "12% RAM · menor uso de memoria", 0.12, 48L, 48),
    BALANCED("Equilibrado", "24% RAM · recomendado para uso diario", 0.24, 96L, 96),
    HIGH("Alto (120 Hz)", "36% RAM · máxima fluidez en listas grandes", 0.36, 144L, 180),
}

enum class ScreenEdgeShape(
    val displayName: String,
    val subtitle: String,
    val cornerRadiusDp: Float,
) {
    AUTO("Automático", "Detecta el radio real de tu pantalla", 32f),
    ROUNDED_OLED("OLED redondeado", "Esquinas curvas amplias (40 dp)", 40f),
    STANDARD("Estándar", "Esquinas medias (22 dp)", 22f),
    FLAT("Bordes rectos", "Pantalla plana (4 dp)", 4f),
}

data class PerformanceConfig(
    val gameModeEnabled: Boolean = false,
    val performanceModeEnabled: Boolean = false,
    val autoOptimizeOnExit: Boolean = true,
    val refreshRateMode: RefreshRateMode = RefreshRateMode.AUTO,
    val ramCacheProfile: RamCacheProfile = RamCacheProfile.BALANCED,
    val listPreloadCount: Int = 10,
    val screenEdgeShape: ScreenEdgeShape = ScreenEdgeShape.AUTO,
)

enum class BubbleRingColor(val hex: String, val label: String) {
    MINT("#6FE3A8", "Menta"),
    INDIGO("#7786E0", "Índigo"),
    CYAN("#5CE1E6", "Cian"),
    AMBER("#F6C25B", "Ámbar"),
    CORAL("#F27D72", "Coral"),
    WHITE("#F1F5F2", "Blanco"),
    NONE("#00000000", "Ninguno"),
}

data class FloatingBubbleConfig(
    val sizeDp: Int = 62,
    val opacity: Float = 0.95f,
    val spinSpeed: Float = 1.0f,
    val locked: Boolean = false,
    val snapToEdge: Boolean = false,
    val showProgressRing: Boolean = true,
    val borderWidthDp: Float = 2.5f,
    val vinylHole: Boolean = false,
    val ringColor: BubbleRingColor = BubbleRingColor.MINT,
    val usePipFallback: Boolean = false,
    val rhythmEnabled: Boolean = true,
    val bassSensitivity: Float = 1.45f,
    val glowEnabled: Boolean = true,
    val glowIntensity: Float = 1.0f,
)

enum class ReverbPreset(
    val displayName: String,
    val roomSize: Float,
    val damping: Float,
    val defaultMix: Int,
) {
    OFF("Desactivado", roomSize = 0f, damping = 0.5f, defaultMix = 0),
    ROOM("Habitación", roomSize = 0.34f, damping = 0.65f, defaultMix = 22),
    HALL("Sala", roomSize = 0.62f, damping = 0.45f, defaultMix = 36),
    STUDIO("Estudio", roomSize = 0.48f, damping = 0.56f, defaultMix = 28),
    CATHEDRAL("Catedral", roomSize = 0.88f, damping = 0.28f, defaultMix = 50),
}

data class CustomEqPreset(
    val name: String,
    val bandsMb: List<Int>,
    val preampDb: Float = 0f,
    val bassBoost: Int = 0,
    val trebleBoost: Int = 0,
    val toneEnabled: Boolean = false,
)

data class EqualizerConfig(
    val enabled: Boolean = false,
    val bandsMb: List<Int> = List(10) { 0 },
    val presetIndex: Int = 0,
    val bassBoost: Int = 0,
    val trebleBoost: Int = 0,
    val toneEnabled: Boolean = false,
    val limiterEnabled: Boolean = true,
    val preampDb: Float = 0f,
    val virtualizer: Int = 0,
    val reverbEnabled: Boolean = false,
    val reverbPreset: ReverbPreset = ReverbPreset.OFF,
    val reverbMix: Int = 0,
    val balance: Float = 0f,
    val monoEnabled: Boolean = false,
)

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
    val listLayoutMode: TrackListLayoutMode = TrackListLayoutMode.NORMAL,
)

data class UserPreferences(
    val displayOptions: ListDisplayOptions = ListDisplayOptions(),
    val disabledFolders: Set<String> = emptySet(),
    val enabledFoldersOnly: Set<String> = emptySet(),
    val autoFloatingBubbleOnExit: Boolean = true,
    val sleepFadeOut: Boolean = true,
    val bubbleConfig: FloatingBubbleConfig = FloatingBubbleConfig(),
    val appThemeStyle: AppThemeStyle = AppThemeStyle.EMERALD_FOREST,
    val animatedThemeStyle: AnimatedThemeStyle = AnimatedThemeStyle.BASS_PULSE,
    val backgroundConfig: BackgroundConfig = BackgroundConfig(),
    val nowPlayingStyle: NowPlayingStyle = NowPlayingStyle.COMPACT_WAVE,
    val performanceConfig: PerformanceConfig = PerformanceConfig(),
    val eqConfig: EqualizerConfig = EqualizerConfig(),
    val customEqPresets: List<CustomEqPreset> = emptyList(),
)

data class PersistedPlaybackSession(
    val trackId: String,
    val queueIds: List<String>,
    val positionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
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
    val isAvailable: Boolean = true,
    val isEnabled: Boolean = false,
    val bands: List<EqualizerBandUi> = emptyList(),
    val presetNames: List<String> = emptyList(),
    val customPresets: List<CustomEqPreset> = emptyList(),
    val currentPresetIndex: Int = 0,
    val bassBoost: Int = 0,
    val trebleBoost: Int = 0,
    val toneEnabled: Boolean = false,
    val limiterEnabled: Boolean = true,
    val preampDb: Float = 0f,
    val virtualizer: Int = 0,
    val reverbEnabled: Boolean = false,
    val reverbPreset: ReverbPreset = ReverbPreset.OFF,
    val reverbMix: Int = 0,
    val balance: Float = 0f,
    val monoEnabled: Boolean = false,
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
