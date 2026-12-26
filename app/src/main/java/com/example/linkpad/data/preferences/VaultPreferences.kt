package com.example.linkpad.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.linkpad.data.model.SortMode
import com.example.linkpad.data.security.PinHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.linkPadDataStore: DataStore<Preferences> by preferencesDataStore(name = "linkpad_settings")

enum class SaveSoundPreset(val storageKey: String, val label: String) {
    SOFT_POP("SOFT_POP", "Soft Pop"),
    CRYSTAL_CHIME("CRYSTAL_CHIME", "Crystal Chime"),
    SUBTLE_CLICK("SUBTLE_CLICK", "Subtle Click"),
    OFF("OFF", "Muted");

    companion object {
        fun fromKey(key: String?): SaveSoundPreset =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: SOFT_POP
    }
}

data class AppSettings(
    val hasPinConfigured: Boolean = false,
    val stealthModeEnabled: Boolean = false,
    val dynamicColorEnabled: Boolean = true,
    val isGridMode: Boolean = false,
    val sortMode: SortMode = SortMode.NEWEST_FIRST,
    val hideContentOnLockscreen: Boolean = false,
    val quickCaptureNotificationEnabled: Boolean = false,
    val soundPreset: SaveSoundPreset = SaveSoundPreset.SOFT_POP,
    val autoCheckUpdatesEnabled: Boolean = true,
    val lastNotifiedUpdateTag: String = "",
    val lastUpdateCheckAt: Long = 0L
)

class VaultPreferences(private val context: Context) {

    val settingsFlow: Flow<AppSettings> = context.linkPadDataStore.data.map { prefs ->
        AppSettings(
            hasPinConfigured = !prefs[KEY_PIN_HASH].isNullOrBlank() && !prefs[KEY_PIN_SALT].isNullOrBlank(),
            stealthModeEnabled = prefs[KEY_STEALTH_MODE] ?: false,
            dynamicColorEnabled = prefs[KEY_DYNAMIC_COLOR] ?: true,
            isGridMode = prefs[KEY_GRID_MODE] ?: false,
            sortMode = SortMode.fromKey(prefs[KEY_SORT_MODE]),
            hideContentOnLockscreen = prefs[KEY_HIDE_LOCKSCREEN] ?: false,
            quickCaptureNotificationEnabled = prefs[KEY_QUICK_CAPTURE_BAR] ?: false,
            soundPreset = SaveSoundPreset.fromKey(prefs[KEY_SAVE_SOUND_PRESET]),
            autoCheckUpdatesEnabled = prefs[KEY_AUTO_CHECK_UPDATES] ?: true,
            lastNotifiedUpdateTag = prefs[KEY_LAST_NOTIFIED_UPDATE_TAG] ?: "",
            lastUpdateCheckAt = prefs[KEY_LAST_UPDATE_CHECK_AT] ?: 0L
        )
    }

    suspend fun currentSettings(): AppSettings = settingsFlow.first()

    suspend fun savePin(pin: String) {
        require(PinHasher.isValidPinFormat(pin)) { "PIN must be 4 digits" }
        val salt = PinHasher.generateSaltHex()
        val hash = PinHasher.hashPin(pin, salt)
        context.linkPadDataStore.edit { prefs ->
            prefs[KEY_PIN_SALT] = salt
            prefs[KEY_PIN_HASH] = hash
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = context.linkPadDataStore.data.first()
        val salt = prefs[KEY_PIN_SALT] ?: return false
        val hash = prefs[KEY_PIN_HASH] ?: return false
        return PinHasher.verifyPin(pin, salt, hash)
    }

    suspend fun clearPin() {
        context.linkPadDataStore.edit { prefs ->
            prefs.remove(KEY_PIN_SALT)
            prefs.remove(KEY_PIN_HASH)
        }
    }

    suspend fun setStealthMode(enabled: Boolean) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_STEALTH_MODE] = enabled }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setGridMode(enabled: Boolean) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_GRID_MODE] = enabled }
    }

    suspend fun setSortMode(mode: SortMode) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_SORT_MODE] = mode.storageKey }
    }

    suspend fun setHideContentOnLockscreen(enabled: Boolean) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_HIDE_LOCKSCREEN] = enabled }
    }

    suspend fun setQuickCaptureNotification(enabled: Boolean) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_QUICK_CAPTURE_BAR] = enabled }
    }

    suspend fun setSaveSoundPreset(preset: SaveSoundPreset) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_SAVE_SOUND_PRESET] = preset.storageKey }
    }

    suspend fun setAutoCheckUpdatesEnabled(enabled: Boolean) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setLastNotifiedUpdateTag(tag: String) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_LAST_NOTIFIED_UPDATE_TAG] = tag }
    }

    suspend fun setLastUpdateCheckAt(timestampMillis: Long) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_LAST_UPDATE_CHECK_AT] = timestampMillis }
    }

    companion object {
        private val KEY_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        private val KEY_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        private val KEY_STEALTH_MODE = booleanPreferencesKey("stealth_mode_enabled")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        private val KEY_GRID_MODE = booleanPreferencesKey("grid_mode_enabled")
        private val KEY_SORT_MODE = stringPreferencesKey("sort_mode")
        private val KEY_HIDE_LOCKSCREEN = booleanPreferencesKey("hide_content_on_lockscreen")
        private val KEY_QUICK_CAPTURE_BAR = booleanPreferencesKey("quick_capture_notification")
        private val KEY_SAVE_SOUND_PRESET = stringPreferencesKey("save_sound_preset")
        private val KEY_AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates_enabled")
        private val KEY_LAST_NOTIFIED_UPDATE_TAG = stringPreferencesKey("last_notified_update_tag")
        private val KEY_LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
    }
}
