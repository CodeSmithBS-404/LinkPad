package com.example.linkpad.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.linkpad.data.security.PinHasher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.linkPadDataStore: DataStore<Preferences> by preferencesDataStore(name = "linkpad_settings")

data class AppSettings(
    val hasPinConfigured: Boolean = false,
    val stealthModeEnabled: Boolean = false,
    val dynamicColorEnabled: Boolean = true,
    val isGridMode: Boolean = false
)

class VaultPreferences(private val context: Context) {

    val settingsFlow: Flow<AppSettings> = context.linkPadDataStore.data.map { prefs ->
        AppSettings(
            hasPinConfigured = !prefs[KEY_PIN_HASH].isNullOrBlank() && !prefs[KEY_PIN_SALT].isNullOrBlank(),
            stealthModeEnabled = prefs[KEY_STEALTH_MODE] ?: false,
            dynamicColorEnabled = prefs[KEY_DYNAMIC_COLOR] ?: true,
            isGridMode = prefs[KEY_GRID_MODE] ?: false
        )
    }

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
        context.linkPadDataStore.edit { prefs ->
            prefs[KEY_STEALTH_MODE] = enabled
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.linkPadDataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setGridMode(enabled: Boolean) {
        context.linkPadDataStore.edit { prefs ->
            prefs[KEY_GRID_MODE] = enabled
        }
    }

    companion object {
        private val KEY_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        private val KEY_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        private val KEY_STEALTH_MODE = booleanPreferencesKey("stealth_mode_enabled")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        private val KEY_GRID_MODE = booleanPreferencesKey("grid_mode_enabled")
    }
}
