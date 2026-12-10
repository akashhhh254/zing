package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioQuality
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zingDataStore by preferencesDataStore(name = "zing_preferences")

data class LocalUserPrefs(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val streamOnWifiOnly: Boolean = false,
    val downloadOnWifiOnly: Boolean = true
)

class UserPreferencesDataStore(private val context: Context) {
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyQuality = stringPreferencesKey("audio_quality")
    private val keyStreamWifi = booleanPreferencesKey("stream_wifi_only")
    private val keyDownloadWifi = booleanPreferencesKey("download_wifi_only")

    val prefsFlow: Flow<LocalUserPrefs> = context.zingDataStore.data.map { prefs ->
        LocalUserPrefs(
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[keyTheme] } ?: ThemeMode.DARK,
            audioQuality = AudioQuality.entries.firstOrNull { it.name == prefs[keyQuality] } ?: AudioQuality.HIGH,
            streamOnWifiOnly = prefs[keyStreamWifi] ?: false,
            downloadOnWifiOnly = prefs[keyDownloadWifi] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.zingDataStore.edit { it[keyTheme] = mode.name }
    }

    suspend fun setAudioQuality(quality: AudioQuality) {
        context.zingDataStore.edit { it[keyQuality] = quality.name }
    }

    suspend fun setStreamOnWifiOnly(enabled: Boolean) {
        context.zingDataStore.edit { it[keyStreamWifi] = enabled }
    }

    suspend fun setDownloadOnWifiOnly(enabled: Boolean) {
        context.zingDataStore.edit { it[keyDownloadWifi] = enabled }
    }
}
