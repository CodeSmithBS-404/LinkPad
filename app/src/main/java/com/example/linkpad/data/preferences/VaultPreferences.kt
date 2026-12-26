package com.example.linkpad.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.linkpad.data.model.SortMode
import com.example.linkpad.data.security.PinHasher
import com.example.linkpad.data.security.VaultCryptoManager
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

enum class VaultAutoLockTimeout(val storageKey: String, val label: String, val delayMs: Long) {
    IMMEDIATE("IMMEDIATE", "Immediately", 0L),
    ONE_MIN("ONE_MIN", "After 1 min", 60_000L),
    FIVE_MIN("FIVE_MIN", "After 5 min", 5 * 60_000L);

    companion object {
        fun fromKey(key: String?): VaultAutoLockTimeout =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: IMMEDIATE
    }
}

enum class GeminiModelOption(val modelId: String, val label: String) {
    FLASH_LITE("gemini-3.5-flash-lite", "Flash Lite (Fast)"),
    HELIUM("gemini-helium", "Helium (Deep Notes)");

    companion object {
        fun fromId(id: String?): GeminiModelOption =
            entries.firstOrNull { it.modelId.equals(id, ignoreCase = true) } ?: FLASH_LITE
    }
}

@Immutable
data class AppSettings(
    val hasPinConfigured: Boolean = false,
    val stealthModeEnabled: Boolean = false,
    val dynamicColorEnabled: Boolean = true,
    val isGridMode: Boolean = false,
    val sortMode: SortMode = SortMode.NEWEST_FIRST,
    val groupIntoSections: Boolean = true,
    val hideContentOnLockscreen: Boolean = false,
    val quickCaptureNotificationEnabled: Boolean = false,
    val soundPreset: SaveSoundPreset = SaveSoundPreset.SOFT_POP,
    val autoCheckUpdatesEnabled: Boolean = true,
    val lastNotifiedUpdateTag: String = "",
    val lastUpdateCheckAt: Long = 0L,
    val failedPinAttempts: Int = 0,
    val pinLockoutUntilMs: Long = 0L,
    val vaultAutoLockTimeout: VaultAutoLockTimeout = VaultAutoLockTimeout.IMMEDIATE,
    val hasGeminiApiKey: Boolean = false,
    val geminiModel: GeminiModelOption = GeminiModelOption.FLASH_LITE
)

class VaultPreferences(private val context: Context) {

    val settingsFlow: Flow<AppSettings> = context.linkPadDataStore.data.map { prefs ->
        AppSettings(
            hasPinConfigured = !prefs[KEY_PIN_HASH].isNullOrBlank() && !prefs[KEY_PIN_SALT].isNullOrBlank(),
            stealthModeEnabled = prefs[KEY_STEALTH_MODE] ?: false,
            dynamicColorEnabled = prefs[KEY_DYNAMIC_COLOR] ?: true,
            isGridMode = prefs[KEY_GRID_MODE] ?: false,
            sortMode = SortMode.fromKey(prefs[KEY_SORT_MODE]),
            groupIntoSections = prefs[KEY_GROUP_INTO_SECTIONS] ?: true,
            hideContentOnLockscreen = prefs[KEY_HIDE_LOCKSCREEN] ?: false,
            quickCaptureNotificationEnabled = prefs[KEY_QUICK_CAPTURE_BAR] ?: false,
            soundPreset = SaveSoundPreset.fromKey(prefs[KEY_SAVE_SOUND_PRESET]),
            autoCheckUpdatesEnabled = prefs[KEY_AUTO_CHECK_UPDATES] ?: true,
            lastNotifiedUpdateTag = prefs[KEY_LAST_NOTIFIED_UPDATE_TAG] ?: "",
            lastUpdateCheckAt = prefs[KEY_LAST_UPDATE_CHECK_AT] ?: 0L,
            failedPinAttempts = prefs[KEY_FAILED_PIN_ATTEMPTS] ?: 0,
            pinLockoutUntilMs = prefs[KEY_PIN_LOCKOUT_UNTIL_MS] ?: 0L,
            vaultAutoLockTimeout = VaultAutoLockTimeout.fromKey(prefs[KEY_VAULT_AUTO_LOCK]),
            hasGeminiApiKey = !prefs[KEY_GEMINI_API_KEY_ENC].isNullOrBlank(),
            geminiModel = GeminiModelOption.fromId(prefs[KEY_GEMINI_MODEL])
        )
    }

    suspend fun currentSettings(): AppSettings = settingsFlow.first()

    suspend fun saveGeminiApiKey(rawKey: String) {
        val clean = rawKey.trim()
        context.linkPadDataStore.edit { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(KEY_GEMINI_API_KEY_ENC)
            } else {
                prefs[KEY_GEMINI_API_KEY_ENC] = VaultCryptoManager.encrypt(clean)
            }
        }
    }

    suspend fun getDecryptedGeminiApiKey(): String? {
        val enc = context.linkPadDataStore.data.first()[KEY_GEMINI_API_KEY_ENC] ?: return null
        return VaultCryptoManager.decrypt(enc).takeIf { it.isNotBlank() }
    }

    suspend fun setGeminiModel(model: GeminiModelOption) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_GEMINI_MODEL] = model.modelId }
    }

    suspend fun savePin(pin: String) {
        require(PinHasher.isValidPinFormat(pin)) { "PIN must be 4 digits" }
        val salt = PinHasher.generateSaltHex()
        val hash = PinHasher.hashPin(pin, salt)
        context.linkPadDataStore.edit { prefs ->
            prefs[KEY_PIN_SALT] = salt
            prefs[KEY_PIN_HASH] = hash
            prefs[KEY_FAILED_PIN_ATTEMPTS] = 0
            prefs[KEY_PIN_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = context.linkPadDataStore.data.first()
        val lockoutUntil = prefs[KEY_PIN_LOCKOUT_UNTIL_MS] ?: 0L
        if (PinHasher.computeLockoutRemainingMs(lockoutUntil) > 0L) {
            return false
        }
        val salt = prefs[KEY_PIN_SALT] ?: return false
        val hash = prefs[KEY_PIN_HASH] ?: return false
        val valid = PinHasher.verifyPin(pin, salt, hash)
        if (valid) {
            val upgradedHash = if (PinHasher.isLegacyHash(hash)) PinHasher.hashPin(pin, salt) else null
            context.linkPadDataStore.edit { editable ->
                editable[KEY_FAILED_PIN_ATTEMPTS] = 0
                editable[KEY_PIN_LOCKOUT_UNTIL_MS] = 0L
                if (upgradedHash != null) {
                    editable[KEY_PIN_HASH] = upgradedHash
                }
            }
        } else {
            val attempts = (prefs[KEY_FAILED_PIN_ATTEMPTS] ?: 0) + 1
            context.linkPadDataStore.edit { editable ->
                editable[KEY_FAILED_PIN_ATTEMPTS] = attempts
                if (attempts >= PinHasher.MAX_FAILED_ATTEMPTS) {
                    editable[KEY_PIN_LOCKOUT_UNTIL_MS] = System.currentTimeMillis() + PinHasher.LOCKOUT_DURATION_MS
                    editable[KEY_FAILED_PIN_ATTEMPTS] = 0
                }
            }
        }
        return valid
    }

    suspend fun resetPinLockout() {
        context.linkPadDataStore.edit { prefs ->
            prefs[KEY_FAILED_PIN_ATTEMPTS] = 0
            prefs[KEY_PIN_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun clearPin() {
        context.linkPadDataStore.edit { prefs ->
            prefs.remove(KEY_PIN_SALT)
            prefs.remove(KEY_PIN_HASH)
            prefs.remove(KEY_FAILED_PIN_ATTEMPTS)
            prefs.remove(KEY_PIN_LOCKOUT_UNTIL_MS)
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

    suspend fun setGroupIntoSections(enabled: Boolean) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_GROUP_INTO_SECTIONS] = enabled }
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

    suspend fun setVaultAutoLockTimeout(timeout: VaultAutoLockTimeout) {
        context.linkPadDataStore.edit { prefs -> prefs[KEY_VAULT_AUTO_LOCK] = timeout.storageKey }
    }

    companion object {
        private val KEY_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        private val KEY_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        private val KEY_STEALTH_MODE = booleanPreferencesKey("stealth_mode_enabled")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        private val KEY_GRID_MODE = booleanPreferencesKey("grid_mode_enabled")
        private val KEY_SORT_MODE = stringPreferencesKey("sort_mode")
        private val KEY_GROUP_INTO_SECTIONS = booleanPreferencesKey("group_into_sections")
        private val KEY_HIDE_LOCKSCREEN = booleanPreferencesKey("hide_content_on_lockscreen")
        private val KEY_QUICK_CAPTURE_BAR = booleanPreferencesKey("quick_capture_notification")
        private val KEY_SAVE_SOUND_PRESET = stringPreferencesKey("save_sound_preset")
        private val KEY_AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates_enabled")
        private val KEY_LAST_NOTIFIED_UPDATE_TAG = stringPreferencesKey("last_notified_update_tag")
        private val KEY_LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        private val KEY_FAILED_PIN_ATTEMPTS = intPreferencesKey("failed_pin_attempts")
        private val KEY_PIN_LOCKOUT_UNTIL_MS = longPreferencesKey("pin_lockout_until_ms")
        private val KEY_VAULT_AUTO_LOCK = stringPreferencesKey("vault_auto_lock_timeout")
        private val KEY_GEMINI_API_KEY_ENC = stringPreferencesKey("gemini_api_key_enc")
        private val KEY_GEMINI_MODEL = stringPreferencesKey("gemini_model_id")
    }
}
