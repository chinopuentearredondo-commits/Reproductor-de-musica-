package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
    }

    val userPreferences: Flow<UserPreferences> = context.sonoraDataStore.data.map { prefs ->
        val sortOption = prefs[Keys.SORT_OPTION]?.let { name ->
            SortOption.entries.firstOrNull { it.name == name }
        } ?: SortOption.DATE_MODIFIED

        val thumbStyle = prefs[Keys.THUMBNAIL_STYLE]?.let { name ->
            ThumbnailStyle.entries.firstOrNull { it.name == name }
        } ?: ThumbnailStyle.PILL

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
}
