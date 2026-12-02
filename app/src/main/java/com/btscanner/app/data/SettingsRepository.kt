package com.btscanner.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Jetpack Preferences DataStore backed settings. */
class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.settingsDataStore

    private object Keys {
        val SUFFIX = stringPreferencesKey("suffix")
        val KEYSTROKE_DELAY = longPreferencesKey("keystroke_delay_ms")
        val COOLDOWN = longPreferencesKey("same_barcode_cooldown_ms")
        val ONE_D_ONLY = booleanPreferencesKey("one_d_only")
        val BEEP = booleanPreferencesKey("beep")
        val VIBRATION = booleanPreferencesKey("vibration")
        val SCAN_MODE = stringPreferencesKey("scan_mode")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val LAST_DEVICE = stringPreferencesKey("last_connected_device_address")
    }

    val settings: Flow<AppSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            val d = AppSettings()
            AppSettings(
                suffix = p[Keys.SUFFIX]?.let { runCatching { SuffixType.valueOf(it) }.getOrNull() } ?: d.suffix,
                keystrokeDelayMs = p[Keys.KEYSTROKE_DELAY] ?: d.keystrokeDelayMs,
                sameBarcodeCooldownMs = p[Keys.COOLDOWN] ?: d.sameBarcodeCooldownMs,
                oneDimensionalOnly = p[Keys.ONE_D_ONLY] ?: d.oneDimensionalOnly,
                beepEnabled = p[Keys.BEEP] ?: d.beepEnabled,
                vibrationEnabled = p[Keys.VIBRATION] ?: d.vibrationEnabled,
                scanMode = p[Keys.SCAN_MODE]?.let { runCatching { ScanMode.valueOf(it) }.getOrNull() } ?: d.scanMode,
                autoReconnect = p[Keys.AUTO_RECONNECT] ?: d.autoReconnect,
                lastConnectedDeviceAddress = p[Keys.LAST_DEVICE]
            )
        }

    suspend fun setSuffix(value: SuffixType) = dataStore.edit { it[Keys.SUFFIX] = value.name }
    suspend fun setKeystrokeDelayMs(value: Long) = dataStore.edit { it[Keys.KEYSTROKE_DELAY] = value.coerceIn(10L, 60L) }
    suspend fun setSameBarcodeCooldownMs(value: Long) = dataStore.edit { it[Keys.COOLDOWN] = value.coerceIn(500L, 3000L) }
    suspend fun setOneDimensionalOnly(value: Boolean) = dataStore.edit { it[Keys.ONE_D_ONLY] = value }
    suspend fun setBeepEnabled(value: Boolean) = dataStore.edit { it[Keys.BEEP] = value }
    suspend fun setVibrationEnabled(value: Boolean) = dataStore.edit { it[Keys.VIBRATION] = value }
    suspend fun setScanMode(value: ScanMode) = dataStore.edit { it[Keys.SCAN_MODE] = value.name }
    suspend fun setAutoReconnect(value: Boolean) = dataStore.edit { it[Keys.AUTO_RECONNECT] = value }
    suspend fun setLastConnectedDeviceAddress(address: String) = dataStore.edit { it[Keys.LAST_DEVICE] = address }
}
