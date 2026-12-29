package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.sonoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonora_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val REVERSE_ORDER = booleanPreferencesKey("reverse_order")
        val SHOW_FORMAT_BADGE = booleanPreferencesKey("show_format_badge")
        val THUMBNAIL_STYLE = stringPreferencesKey("thumbnail_style")
        val LIST_LAYOUT_MODE = stringPreferencesKey("list_layout_mode")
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
        val BUBBLE_RHYTHM_ENABLED = booleanPreferencesKey("bubble_rhythm_enabled")
        val BUBBLE_BASS_SENSITIVITY = floatPreferencesKey("bubble_bass_sensitivity")
        val BUBBLE_GLOW_ENABLED = booleanPreferencesKey("bubble_glow_enabled")
        val BUBBLE_GLOW_INTENSITY = floatPreferencesKey("bubble_glow_intensity")

        // Theme style
        val APP_THEME_STYLE = stringPreferencesKey("app_theme_style")
        val ANIMATED_THEME_STYLE = stringPreferencesKey("animated_theme_style")

        // Background customization keys
        val BG_PRESET = stringPreferencesKey("bg_preset")
        val BG_CUSTOM_PATH = stringPreferencesKey("bg_custom_path")
        val BG_DIM_OVERLAY = floatPreferencesKey("bg_dim_overlay")
        val BG_BLUR_DP = floatPreferencesKey("bg_blur_dp")
        val NOW_PLAYING_STYLE = stringPreferencesKey("now_playing_style")

        // Performance / Game Mode / Display keys
        val GAME_MODE_ENABLED = booleanPreferencesKey("game_mode_enabled")
        val PERFORMANCE_MODE_ENABLED = booleanPreferencesKey("performance_mode_enabled")
        val AUTO_OPTIMIZE_ON_EXIT = booleanPreferencesKey("auto_optimize_on_exit")
        val REFRESH_RATE_MODE = stringPreferencesKey("refresh_rate_mode")
        val RAM_CACHE_PROFILE = stringPreferencesKey("ram_cache_profile")
        val LIST_PRELOAD_COUNT = intPreferencesKey("list_preload_count")
        val SCREEN_EDGE_SHAPE = stringPreferencesKey("screen_edge_shape")

        // Real-time 10-band DSP Equalizer keys
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_BANDS_MB = stringPreferencesKey("eq_bands_mb")
        val EQ_PRESET_INDEX = intPreferencesKey("eq_preset_index")
        val EQ_BASS_BOOST = intPreferencesKey("eq_bass_boost")
        val EQ_TREBLE_BOOST = intPreferencesKey("eq_treble_boost")
        val EQ_TONE_ENABLED = booleanPreferencesKey("eq_tone_enabled")
        val EQ_LIMITER_ENABLED = booleanPreferencesKey("eq_limiter_enabled")
        val EQ_PREAMP_DB = floatPreferencesKey("eq_preamp_db")
        val EQ_VIRTUALIZER = intPreferencesKey("eq_virtualizer")
        val EQ_REVERB_ENABLED = booleanPreferencesKey("eq_reverb_enabled")
        val EQ_REVERB_PRESET = stringPreferencesKey("eq_reverb_preset")
        val EQ_REVERB_MIX = intPreferencesKey("eq_reverb_mix")
        val EQ_BALANCE = floatPreferencesKey("eq_balance")
        val EQ_MONO_ENABLED = booleanPreferencesKey("eq_mono_enabled")
        val EQ_CUSTOM_PRESETS = stringPreferencesKey("eq_custom_presets")

        // Durable last playback session keys (restores track, queue & exact position after idle/kill)
        val LAST_TRACK_ID = stringPreferencesKey("last_playback_track_id")
        val LAST_QUEUE_IDS_JSON = stringPreferencesKey("last_playback_queue_ids_json")
        val LAST_POSITION_MS = longPreferencesKey("last_playback_position_ms")
        val LAST_SHUFFLE = booleanPreferencesKey("last_playback_shuffle")
        val LAST_REPEAT_MODE = stringPreferencesKey("last_playback_repeat_mode")
    }

    val userPreferences: Flow<UserPreferences> = context.sonoraDataStore.data.map { prefs ->
        val sortOption = prefs[Keys.SORT_OPTION]?.let { name ->
            SortOption.entries.firstOrNull { it.name == name }
        } ?: SortOption.DATE_MODIFIED

        val thumbStyle = prefs[Keys.THUMBNAIL_STYLE]?.let { name ->
            ThumbnailStyle.entries.firstOrNull { it.name == name }
        } ?: ThumbnailStyle.PILL

        val listLayoutMode = prefs[Keys.LIST_LAYOUT_MODE]?.let { name ->
            TrackListLayoutMode.entries.firstOrNull { it.name == name }
        } ?: TrackListLayoutMode.NORMAL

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

        val rawBands = prefs[Keys.EQ_BANDS_MB]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?: emptyList()
        val bandsMb = when (rawBands.size) {
            10 -> rawBands.map { it.coerceIn(-1500, 1500) }
            5 -> migrate5To10Bands(rawBands)
            else -> List(10) { 0 }
        }

        val reverbPreset = prefs[Keys.EQ_REVERB_PRESET]?.let { name ->
            ReverbPreset.entries.firstOrNull { it.name == name }
        } ?: ReverbPreset.OFF

        val customPresets = parseCustomEqPresets(prefs[Keys.EQ_CUSTOM_PRESETS])

        UserPreferences(
            displayOptions = ListDisplayOptions(
                sortOption = sortOption,
                reverseOrder = prefs[Keys.REVERSE_ORDER] ?: true,
                showFormatBadge = prefs[Keys.SHOW_FORMAT_BADGE] ?: true,
                thumbnailStyle = thumbStyle,
                hideShortClips = prefs[Keys.HIDE_SHORT_CLIPS] ?: false,
                listLayoutMode = listLayoutMode,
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
                rhythmEnabled = prefs[Keys.BUBBLE_RHYTHM_ENABLED] ?: true,
                bassSensitivity = (prefs[Keys.BUBBLE_BASS_SENSITIVITY] ?: 1.45f).coerceIn(0.5f, 2.5f),
                glowEnabled = prefs[Keys.BUBBLE_GLOW_ENABLED] ?: true,
                glowIntensity = (prefs[Keys.BUBBLE_GLOW_INTENSITY] ?: 1.0f).coerceIn(0.2f, 2.0f),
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
                performanceModeEnabled = prefs[Keys.PERFORMANCE_MODE_ENABLED] ?: false,
                autoOptimizeOnExit = prefs[Keys.AUTO_OPTIMIZE_ON_EXIT] ?: true,
                refreshRateMode = prefs[Keys.REFRESH_RATE_MODE]?.let { name ->
                    RefreshRateMode.entries.firstOrNull { it.name == name }
                } ?: RefreshRateMode.AUTO,
                ramCacheProfile = prefs[Keys.RAM_CACHE_PROFILE]?.let { name ->
                    RamCacheProfile.entries.firstOrNull { it.name == name }
                } ?: RamCacheProfile.BALANCED,
                listPreloadCount = (prefs[Keys.LIST_PRELOAD_COUNT] ?: 10).coerceIn(0, 30),
                screenEdgeShape = prefs[Keys.SCREEN_EDGE_SHAPE]?.let { name ->
                    ScreenEdgeShape.entries.firstOrNull { it.name == name }
                } ?: ScreenEdgeShape.AUTO,
            ),
            eqConfig = EqualizerConfig(
                enabled = prefs[Keys.EQ_ENABLED] ?: false,
                bandsMb = bandsMb,
                presetIndex = prefs[Keys.EQ_PRESET_INDEX] ?: 0,
                bassBoost = (prefs[Keys.EQ_BASS_BOOST] ?: 0).coerceIn(0, 100),
                trebleBoost = (prefs[Keys.EQ_TREBLE_BOOST] ?: 0).coerceIn(0, 100),
                toneEnabled = prefs[Keys.EQ_TONE_ENABLED] ?: false,
                limiterEnabled = prefs[Keys.EQ_LIMITER_ENABLED] ?: true,
                preampDb = (prefs[Keys.EQ_PREAMP_DB] ?: 0f).coerceIn(-12f, 12f),
                virtualizer = (prefs[Keys.EQ_VIRTUALIZER] ?: 0).coerceIn(0, 100),
                reverbEnabled = prefs[Keys.EQ_REVERB_ENABLED] ?: false,
                reverbPreset = reverbPreset,
                reverbMix = (prefs[Keys.EQ_REVERB_MIX] ?: 0).coerceIn(0, 100),
                balance = (prefs[Keys.EQ_BALANCE] ?: 0f).coerceIn(-1f, 1f),
                monoEnabled = prefs[Keys.EQ_MONO_ENABLED] ?: false,
            ),
            customEqPresets = customPresets,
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

    suspend fun setListLayoutMode(mode: TrackListLayoutMode) {
        context.sonoraDataStore.edit { it[Keys.LIST_LAYOUT_MODE] = mode.name }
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
            prefs[Keys.BUBBLE_RHYTHM_ENABLED] = config.rhythmEnabled
            prefs[Keys.BUBBLE_BASS_SENSITIVITY] = config.bassSensitivity.coerceIn(0.5f, 2.5f)
            prefs[Keys.BUBBLE_GLOW_ENABLED] = config.glowEnabled
            prefs[Keys.BUBBLE_GLOW_INTENSITY] = config.glowIntensity.coerceIn(0.2f, 2.0f)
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
            prefs[Keys.PERFORMANCE_MODE_ENABLED] = config.performanceModeEnabled
            prefs[Keys.AUTO_OPTIMIZE_ON_EXIT] = config.autoOptimizeOnExit
            prefs[Keys.REFRESH_RATE_MODE] = config.refreshRateMode.name
            prefs[Keys.RAM_CACHE_PROFILE] = config.ramCacheProfile.name
            prefs[Keys.LIST_PRELOAD_COUNT] = config.listPreloadCount.coerceIn(0, 30)
            prefs[Keys.SCREEN_EDGE_SHAPE] = config.screenEdgeShape.name
        }
    }

    suspend fun saveEqConfig(config: EqualizerConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = config.enabled
            prefs[Keys.EQ_BANDS_MB] = config.bandsMb.joinToString(",")
            prefs[Keys.EQ_PRESET_INDEX] = config.presetIndex
            prefs[Keys.EQ_BASS_BOOST] = config.bassBoost.coerceIn(0, 100)
            prefs[Keys.EQ_TREBLE_BOOST] = config.trebleBoost.coerceIn(0, 100)
            prefs[Keys.EQ_TONE_ENABLED] = config.toneEnabled
            prefs[Keys.EQ_LIMITER_ENABLED] = config.limiterEnabled
            prefs[Keys.EQ_PREAMP_DB] = config.preampDb.coerceIn(-12f, 6f)
            prefs[Keys.EQ_VIRTUALIZER] = config.virtualizer.coerceIn(0, 100)
            prefs[Keys.EQ_REVERB_ENABLED] = config.reverbEnabled
            prefs[Keys.EQ_REVERB_PRESET] = config.reverbPreset.name
            prefs[Keys.EQ_REVERB_MIX] = config.reverbMix.coerceIn(0, 100)
            prefs[Keys.EQ_BALANCE] = config.balance.coerceIn(-1f, 1f)
            prefs[Keys.EQ_MONO_ENABLED] = config.monoEnabled
        }
    }

    suspend fun saveCustomEqPresets(presets: List<CustomEqPreset>) {
        val encoded = serializeCustomEqPresets(presets)
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.EQ_CUSTOM_PRESETS] = encoded
        }
    }

    suspend fun loadLastPlaybackSession(): PersistedPlaybackSession? {
        val prefs = context.sonoraDataStore.data.first()
        val trackId = prefs[Keys.LAST_TRACK_ID]?.takeIf { it.isNotBlank() } ?: return null
        val queueIds = runCatching {
            val raw = prefs[Keys.LAST_QUEUE_IDS_JSON]
            if (raw.isNullOrBlank()) {
                listOf(trackId)
            } else {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i)
                        if (id.isNotBlank()) add(id)
                    }
                }.ifEmpty { listOf(trackId) }
            }
        }.getOrDefault(listOf(trackId))

        val repeatMode = prefs[Keys.LAST_REPEAT_MODE]?.let { name ->
            RepeatModeState.entries.firstOrNull { it.name == name }
        } ?: RepeatModeState.OFF

        return PersistedPlaybackSession(
            trackId = trackId,
            queueIds = queueIds,
            positionMs = (prefs[Keys.LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L),
            shuffleEnabled = prefs[Keys.LAST_SHUFFLE] ?: false,
            repeatMode = repeatMode,
        )
    }

    suspend fun saveLastPlaybackSession(session: PersistedPlaybackSession) {
        val arr = JSONArray()
        session.queueIds.forEach { arr.put(it) }
        val encodedQueue = arr.toString()
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.LAST_TRACK_ID] = session.trackId
            prefs[Keys.LAST_QUEUE_IDS_JSON] = encodedQueue
            prefs[Keys.LAST_POSITION_MS] = session.positionMs.coerceAtLeast(0L)
            prefs[Keys.LAST_SHUFFLE] = session.shuffleEnabled
            prefs[Keys.LAST_REPEAT_MODE] = session.repeatMode.name
        }
    }

    suspend fun clearLastPlaybackSession() {
        context.sonoraDataStore.edit { prefs ->
            prefs.remove(Keys.LAST_TRACK_ID)
            prefs.remove(Keys.LAST_QUEUE_IDS_JSON)
            prefs.remove(Keys.LAST_POSITION_MS)
            prefs.remove(Keys.LAST_SHUFFLE)
            prefs.remove(Keys.LAST_REPEAT_MODE)
        }
    }

    private fun migrate5To10Bands(old5: List<Int>): List<Int> {
        val b0 = old5[0]; val b1 = old5[1]; val b2 = old5[2]; val b3 = old5[3]; val b4 = old5[4]
        return listOf(
            b0,
            b0,
            (b0 + b1) / 2,
            b1,
            (b1 + b2) / 2,
            b2,
            (b2 + b3) / 2,
            b3,
            (b3 + b4) / 2,
            b4,
        ).map { it.coerceIn(-1500, 1500) }
    }

    private fun parseCustomEqPresets(raw: String?): List<CustomEqPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isEmpty()) continue
                    val bArr = obj.optJSONArray("bands") ?: continue
                    val bands = buildList {
                        for (j in 0 until bArr.length()) {
                            add(bArr.optInt(j, 0).coerceIn(-1500, 1500))
                        }
                    }.let { if (it.size == 10) it else List(10) { 0 } }
                    add(
                        CustomEqPreset(
                            name = name,
                            bandsMb = bands,
                            preampDb = obj.optDouble("preamp", 0.0).toFloat().coerceIn(-12f, 6f),
                            bassBoost = obj.optInt("bass", 0).coerceIn(0, 100),
                            trebleBoost = obj.optInt("treble", 0).coerceIn(0, 100),
                            toneEnabled = obj.optBoolean("tone", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeCustomEqPresets(presets: List<CustomEqPreset>): String {
        val arr = JSONArray()
        presets.forEach { p ->
            val obj = JSONObject()
            obj.put("name", p.name)
            val bArr = JSONArray()
            p.bandsMb.take(10).forEach { bArr.put(it) }
            while (bArr.length() < 10) bArr.put(0)
            obj.put("bands", bArr)
            obj.put("preamp", p.preampDb.toDouble())
            obj.put("bass", p.bassBoost)
            obj.put("treble", p.trebleBoost)
            obj.put("tone", p.toneEnabled)
            arr.put(obj)
        }
        return arr.toString()
    }
}
