package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.ThemeMode
import com.example.data.model.ViewLayoutMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gallery_settings",
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LANGUAGE = stringPreferencesKey("language")
        val DEFAULT_LAYOUT = stringPreferencesKey("default_layout")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val STRIP_EXIF_ON_SHARE = booleanPreferencesKey("strip_exif_on_share")
        val HIDDEN_BUCKETS = stringSetPreferencesKey("hidden_all_photos_buckets")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            language = prefs[Keys.LANGUAGE]?.let {
                runCatching { AppLanguage.valueOf(it) }.getOrNull()
            } ?: AppLanguage.ES,
            defaultLayout = prefs[Keys.DEFAULT_LAYOUT]?.let {
                runCatching { ViewLayoutMode.valueOf(it) }.getOrNull()
            } ?: ViewLayoutMode.GRID,
            githubRepo = prefs[Keys.GITHUB_REPO].orEmpty(),
            stripExifOnShare = prefs[Keys.STRIP_EXIF_ON_SHARE] ?: false,
            hiddenAllPhotosBuckets = prefs[Keys.HIDDEN_BUCKETS] ?: emptySet(),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setDefaultLayout(layout: ViewLayoutMode) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_LAYOUT] = layout.name }
    }

    suspend fun setGithubRepo(repo: String) {
        context.settingsDataStore.edit { it[Keys.GITHUB_REPO] = repo.trim() }
    }

    suspend fun setStripExifOnShare(strip: Boolean) {
        context.settingsDataStore.edit { it[Keys.STRIP_EXIF_ON_SHARE] = strip }
    }

    suspend fun setHiddenBuckets(buckets: Set<String>) {
        context.settingsDataStore.edit { it[Keys.HIDDEN_BUCKETS] = buckets }
    }
}
