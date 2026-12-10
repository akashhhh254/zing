package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioQuality
import com.example.model.RepeatModeState
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zingDataStore by preferencesDataStore(name = "zing_preferences")

data class LocalUserPrefs(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val streamOnWifiOnly: Boolean = false,
    val downloadOnWifiOnly: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val completedOnboardingUids: Set<String> = emptySet()
)

class UserPreferencesDataStore(private val context: Context) {
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyQuality = stringPreferencesKey("audio_quality")
    private val keyStreamWifi = booleanPreferencesKey("stream_wifi_only")
    private val keyDownloadWifi = booleanPreferencesKey("download_wifi_only")
    private val keyGapless = booleanPreferencesKey("gapless_playback")
    private val keyShuffle = booleanPreferencesKey("shuffle_enabled")
    private val keyRepeatMode = stringPreferencesKey("repeat_mode")
    private val keyOnboardingUids = stringSetPreferencesKey("completed_onboarding_uids")

    val prefsFlow: Flow<LocalUserPrefs> = context.zingDataStore.data.map { prefs ->
        LocalUserPrefs(
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[keyTheme] } ?: ThemeMode.DARK,
            audioQuality = AudioQuality.entries.firstOrNull { it.name == prefs[keyQuality] } ?: AudioQuality.HIGH,
            streamOnWifiOnly = prefs[keyStreamWifi] ?: false,
            downloadOnWifiOnly = prefs[keyDownloadWifi] ?: true,
            gaplessPlayback = prefs[keyGapless] ?: true,
            shuffleEnabled = prefs[keyShuffle] ?: false,
            repeatMode = RepeatModeState.entries.firstOrNull { it.name == prefs[keyRepeatMode] } ?: RepeatModeState.OFF,
            completedOnboardingUids = prefs[keyOnboardingUids] ?: emptySet()
        )
    }

    fun observeOnboardingComplete(uid: String): Flow<Boolean> =
        prefsFlow.map { uid in it.completedOnboardingUids }

    suspend fun markOnboardingComplete(uid: String) {
        context.zingDataStore.edit { prefs ->
            val current = prefs[keyOnboardingUids] ?: emptySet()
            prefs[keyOnboardingUids] = current + uid
        }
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

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.zingDataStore.edit { it[keyGapless] = enabled }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.zingDataStore.edit { it[keyShuffle] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatModeState) {
        context.zingDataStore.edit { it[keyRepeatMode] = mode.name }
    }
}
