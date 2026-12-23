package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sonoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonora_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val REVERSE_ORDER = booleanPreferencesKey("reverse_order")
        val SHOW_FORMAT_BADGE = booleanPreferencesKey("show_format_badge")
        val THUMBNAIL_STYLE = stringPreferencesKey("thumbnail_style")
        val HIDE_SHORT_CLIPS = booleanPreferencesKey("hide_short_clips")
        val DISABLED_FOLDERS = stringSetPreferencesKey("disabled_folders")
        val AUTO_FLOATING_BUBBLE = booleanPreferencesKey("auto_floating_bubble")
        val SLEEP_FADE_OUT = booleanPreferencesKey("sleep_fade_out")

        // Circular Floating Bubble customization keys
        val BUBBLE_SIZE_DP = intPreferencesKey("bubble_size_dp")
        val BUBBLE_OPACITY = floatPreferencesKey("bubble_opacity")
        val BUBBLE_SPIN_SPEED = floatPreferencesKey("bubble_spin_speed")
        val BUBBLE_LOCKED = booleanPreferencesKey("bubble_locked")
        val BUBBLE_SNAP_EDGE = booleanPreferencesKey("bubble_snap_edge")
        val BUBBLE_SHOW_PROGRESS = booleanPreferencesKey("bubble_show_progress")
        val BUBBLE_BORDER_WIDTH = floatPreferencesKey("bubble_border_width")
        val BUBBLE_VINYL_HOLE = booleanPreferencesKey("bubble_vinyl_hole")
        val BUBBLE_RING_COLOR = stringPreferencesKey("bubble_ring_color")
        val BUBBLE_USE_PIP_FALLBACK = booleanPreferencesKey("bubble_use_pip_fallback")

        // Theme style
        val APP_THEME_STYLE = stringPreferencesKey("app_theme_style")
        val ANIMATED_THEME_STYLE = stringPreferencesKey("animated_theme_style")

        // Background customization keys
        val BG_PRESET = stringPreferencesKey("bg_preset")
        val BG_CUSTOM_PATH = stringPreferencesKey("bg_custom_path")
        val BG_DIM_OVERLAY = floatPreferencesKey("bg_dim_overlay")
        val BG_BLUR_DP = floatPreferencesKey("bg_blur_dp")
        val NOW_PLAYING_STYLE = stringPreferencesKey("now_playing_style")

        // Performance / Game Mode keys
        val GAME_MODE_ENABLED = booleanPreferencesKey("game_mode_enabled")
        val AUTO_OPTIMIZE_ON_EXIT = booleanPreferencesKey("auto_optimize_on_exit")

        // Real-time DSP Equalizer keys
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_BANDS_MB = stringPreferencesKey("eq_bands_mb")
        val EQ_PRESET_INDEX = intPreferencesKey("eq_preset_index")
        val EQ_BASS_BOOST = intPreferencesKey("eq_bass_boost")
        val EQ_PREAMP_DB = floatPreferencesKey("eq_preamp_db")
        val EQ_VIRTUALIZER = intPreferencesKey("eq_virtualizer")
    }

    val userPreferences: Flow<UserPreferences> = context.sonoraDataStore.data.map { prefs ->
        val sortOption = prefs[Keys.SORT_OPTION]?.let { name ->
            SortOption.entries.firstOrNull { it.name == name }
        } ?: SortOption.DATE_MODIFIED

        val thumbStyle = prefs[Keys.THUMBNAIL_STYLE]?.let { name ->
            ThumbnailStyle.entries.firstOrNull { it.name == name }
        } ?: ThumbnailStyle.PILL

        val ringColor = prefs[Keys.BUBBLE_RING_COLOR]?.let { name ->
            BubbleRingColor.entries.firstOrNull { it.name == name }
        } ?: BubbleRingColor.MINT

        val themeStyle = prefs[Keys.APP_THEME_STYLE]?.let { name ->
            AppThemeStyle.entries.firstOrNull { it.name == name }
        } ?: AppThemeStyle.EMERALD_FOREST

        val animatedTheme = prefs[Keys.ANIMATED_THEME_STYLE]?.let { name ->
            AnimatedThemeStyle.entries.firstOrNull { it.name == name }
        } ?: AnimatedThemeStyle.BASS_PULSE

        val bgPreset = prefs[Keys.BG_PRESET]?.let { name ->
            BackgroundPreset.entries.firstOrNull { it.name == name }
        } ?: BackgroundPreset.NONE

        val npStyle = prefs[Keys.NOW_PLAYING_STYLE]?.let { name ->
            NowPlayingStyle.entries.firstOrNull { it.name == name }
        } ?: NowPlayingStyle.COMPACT_WAVE

        val bandsMb = prefs[Keys.EQ_BANDS_MB]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.size == 5 }
            ?: listOf(0, 0, 0, 0, 0)

        UserPreferences(
            displayOptions = ListDisplayOptions(
                sortOption = sortOption,
                reverseOrder = prefs[Keys.REVERSE_ORDER] ?: true,
                showFormatBadge = prefs[Keys.SHOW_FORMAT_BADGE] ?: true,
                thumbnailStyle = thumbStyle,
                hideShortClips = prefs[Keys.HIDE_SHORT_CLIPS] ?: false,
            ),
            disabledFolders = prefs[Keys.DISABLED_FOLDERS] ?: emptySet(),
            autoFloatingBubbleOnExit = prefs[Keys.AUTO_FLOATING_BUBBLE] ?: true,
            sleepFadeOut = prefs[Keys.SLEEP_FADE_OUT] ?: true,
            bubbleConfig = FloatingBubbleConfig(
                sizeDp = (prefs[Keys.BUBBLE_SIZE_DP] ?: 62).coerceIn(46, 96),
                opacity = (prefs[Keys.BUBBLE_OPACITY] ?: 0.95f).coerceIn(0.2f, 1.0f),
                spinSpeed = (prefs[Keys.BUBBLE_SPIN_SPEED] ?: 1.0f).coerceIn(0f, 3.0f),
                locked = prefs[Keys.BUBBLE_LOCKED] ?: false,
                snapToEdge = prefs[Keys.BUBBLE_SNAP_EDGE] ?: false,
                showProgressRing = prefs[Keys.BUBBLE_SHOW_PROGRESS] ?: true,
                borderWidthDp = (prefs[Keys.BUBBLE_BORDER_WIDTH] ?: 2.5f).coerceIn(0f, 5f),
                vinylHole = prefs[Keys.BUBBLE_VINYL_HOLE] ?: false,
                ringColor = ringColor,
                usePipFallback = prefs[Keys.BUBBLE_USE_PIP_FALLBACK] ?: false,
            ),
            appThemeStyle = themeStyle,
            animatedThemeStyle = animatedTheme,
            backgroundConfig = BackgroundConfig(
                preset = bgPreset,
                customImagePath = prefs[Keys.BG_CUSTOM_PATH],
                dimOverlay = (prefs[Keys.BG_DIM_OVERLAY] ?: 0.52f).coerceIn(0.08f, 0.92f),
                blurDp = (prefs[Keys.BG_BLUR_DP] ?: 0f).coerceIn(0f, 24f),
            ),
            nowPlayingStyle = npStyle,
            performanceConfig = PerformanceConfig(
                gameModeEnabled = prefs[Keys.GAME_MODE_ENABLED] ?: false,
                autoOptimizeOnExit = prefs[Keys.AUTO_OPTIMIZE_ON_EXIT] ?: true,
            ),
            eqConfig = EqualizerConfig(
                enabled = prefs[Keys.EQ_ENABLED] ?: false,
                bandsMb = bandsMb,
                presetIndex = prefs[Keys.EQ_PRESET_INDEX] ?: 0,
                bassBoost = (prefs[Keys.EQ_BASS_BOOST] ?: 0).coerceIn(0, 100),
                preampDb = (prefs[Keys.EQ_PREAMP_DB] ?: 0f).coerceIn(-6f, 6f),
                virtualizer = (prefs[Keys.EQ_VIRTUALIZER] ?: 0).coerceIn(0, 100),
            ),
        )
    }

    suspend fun setSortOption(option: SortOption) {
        context.sonoraDataStore.edit { it[Keys.SORT_OPTION] = option.name }
    }

    suspend fun setReverseOrder(reverse: Boolean) {
        context.sonoraDataStore.edit { it[Keys.REVERSE_ORDER] = reverse }
    }

    suspend fun setShowFormatBadge(show: Boolean) {
        context.sonoraDataStore.edit { it[Keys.SHOW_FORMAT_BADGE] = show }
    }

    suspend fun setThumbnailStyle(style: ThumbnailStyle) {
        context.sonoraDataStore.edit { it[Keys.THUMBNAIL_STYLE] = style.name }
    }

    suspend fun setHideShortClips(hide: Boolean) {
        context.sonoraDataStore.edit { it[Keys.HIDE_SHORT_CLIPS] = hide }
    }

    suspend fun toggleFolderEnabled(folderPath: String, enabled: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            val current = (prefs[Keys.DISABLED_FOLDERS] ?: emptySet()).toMutableSet()
            if (enabled) current.remove(folderPath) else current.add(folderPath)
            prefs[Keys.DISABLED_FOLDERS] = current
        }
    }

    suspend fun setDisabledFolders(disabled: Set<String>) {
        context.sonoraDataStore.edit { it[Keys.DISABLED_FOLDERS] = disabled }
    }

    suspend fun setAutoFloatingBubble(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.AUTO_FLOATING_BUBBLE] = enabled }
    }

    suspend fun setSleepFadeOut(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.SLEEP_FADE_OUT] = enabled }
    }

    suspend fun saveBubbleConfig(config: FloatingBubbleConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.BUBBLE_SIZE_DP] = config.sizeDp.coerceIn(46, 96)
            prefs[Keys.BUBBLE_OPACITY] = config.opacity.coerceIn(0.2f, 1.0f)
            prefs[Keys.BUBBLE_SPIN_SPEED] = config.spinSpeed.coerceIn(0f, 3.0f)
            prefs[Keys.BUBBLE_LOCKED] = config.locked
            prefs[Keys.BUBBLE_SNAP_EDGE] = config.snapToEdge
            prefs[Keys.BUBBLE_SHOW_PROGRESS] = config.showProgressRing
            prefs[Keys.BUBBLE_BORDER_WIDTH] = config.borderWidthDp.coerceIn(0f, 5f)
            prefs[Keys.BUBBLE_VINYL_HOLE] = config.vinylHole
            prefs[Keys.BUBBLE_RING_COLOR] = config.ringColor.name
            prefs[Keys.BUBBLE_USE_PIP_FALLBACK] = config.usePipFallback
        }
    }

    suspend fun setAppThemeStyle(style: AppThemeStyle) {
        context.sonoraDataStore.edit { it[Keys.APP_THEME_STYLE] = style.name }
    }

    suspend fun setAnimatedThemeStyle(style: AnimatedThemeStyle) {
        context.sonoraDataStore.edit { it[Keys.ANIMATED_THEME_STYLE] = style.name }
    }

    suspend fun saveBackgroundConfig(config: BackgroundConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.BG_PRESET] = config.preset.name
            val path = config.customImagePath
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.BG_CUSTOM_PATH)
            } else {
                prefs[Keys.BG_CUSTOM_PATH] = path
            }
            prefs[Keys.BG_DIM_OVERLAY] = config.dimOverlay.coerceIn(0.08f, 0.92f)
            prefs[Keys.BG_BLUR_DP] = config.blurDp.coerceIn(0f, 24f)
        }
    }

    suspend fun setNowPlayingStyle(style: NowPlayingStyle) {
        context.sonoraDataStore.edit { it[Keys.NOW_PLAYING_STYLE] = style.name }
    }

    suspend fun savePerformanceConfig(config: PerformanceConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.GAME_MODE_ENABLED] = config.gameModeEnabled
            prefs[Keys.AUTO_OPTIMIZE_ON_EXIT] = config.autoOptimizeOnExit
        }
    }

    suspend fun saveEqConfig(config: EqualizerConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = config.enabled
            prefs[Keys.EQ_BANDS_MB] = config.bandsMb.joinToString(",")
            prefs[Keys.EQ_PRESET_INDEX] = config.presetIndex
            prefs[Keys.EQ_BASS_BOOST] = config.bassBoost.coerceIn(0, 100)
            prefs[Keys.EQ_PREAMP_DB] = config.preampDb.coerceIn(-6f, 6f)
            prefs[Keys.EQ_VIRTUALIZER] = config.virtualizer.coerceIn(0, 100)
        }
    }
}
