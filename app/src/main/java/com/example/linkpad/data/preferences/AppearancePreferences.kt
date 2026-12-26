package com.example.linkpad.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(name = "linkpad_appearance")

enum class ThemeMode(val storageKey: String, val label: String) {
    SYSTEM("SYSTEM", "System"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark"),
    AMOLED("AMOLED", "AMOLED");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: DARK
    }
}

enum class AccentPalette(
    val storageKey: String,
    val label: String,
    val darkPrimary: Color,
    val lightPrimary: Color,
    val darkContainer: Color,
    val lightContainer: Color
) {
    DYNAMIC("DYNAMIC", "Dynamic", Color(0xFF60A5FA), Color(0xFF2563EB), Color(0xFF1A2A4A), Color(0xFFDBEAFE)),
    INDIGO("INDIGO", "Indigo", Color(0xFF818CF8), Color(0xFF4F46E5), Color(0xFF1E224A), Color(0xFFE0E7FF)),
    EMERALD("EMERALD", "Emerald", Color(0xFF34D399), Color(0xFF059669), Color(0xFF0C2E24), Color(0xFFD1FAE5)),
    ROSE("ROSE", "Rose", Color(0xFFFB7185), Color(0xFFE11D48), Color(0xFF381620), Color(0xFFFFE4E6)),
    AMBER("AMBER", "Amber", Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFF36260B), Color(0xFFFEF3C7)),
    CYAN("CYAN", "Cyan", Color(0xFF22D3EE), Color(0xFF0891B2), Color(0xFF0D2D36), Color(0xFFCFFAFE)),
    VIOLET("VIOLET", "Violet", Color(0xFFA78BFA), Color(0xFF7C3AED), Color(0xFF241B42), Color(0xFFEDE9FE));

    companion object {
        fun fromKey(key: String?): AccentPalette =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: INDIGO
    }
}

enum class CardStyle(val storageKey: String, val label: String) {
    GLASS("GLASS", "Glass"),
    ELEVATED("ELEVATED", "Elevated"),
    FLAT("FLAT", "Flat"),
    COMPACT("COMPACT", "Compact");

    companion object {
        fun fromKey(key: String?): CardStyle =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: GLASS
    }
}

enum class ThumbnailStyle(val storageKey: String, val label: String, val aspectRatio: Float?) {
    WIDE_16_9("WIDE_16_9", "16:9", 16f / 9f),
    BALANCED_4_3("BALANCED_4_3", "4:3", 4f / 3f),
    SQUARE_1_1("SQUARE_1_1", "1:1", 1f),
    TEXT_ONLY("TEXT_ONLY", "Text Only", null);

    companion object {
        fun fromKey(key: String?): ThumbnailStyle =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: WIDE_16_9
    }
}

enum class CornerRoundness(val storageKey: String, val label: String, val radius: Dp) {
    SHARP("SHARP", "Sharp", 8.dp),
    MEDIUM("MEDIUM", "Medium", 16.dp),
    ROUNDED("ROUNDED", "Rounded", 24.dp);

    companion object {
        fun fromKey(key: String?): CornerRoundness =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: MEDIUM
    }
}

enum class TextSizeScale(val storageKey: String, val label: String, val multiplier: Float) {
    COMPACT("COMPACT", "Compact", 0.90f),
    DEFAULT("DEFAULT", "Default", 1.0f),
    COMFORTABLE("COMFORTABLE", "Comfort", 1.12f);

    companion object {
        fun fromKey(key: String?): TextSizeScale =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: DEFAULT
    }
}

enum class GridDensity(val storageKey: String, val label: String, val columns: Int) {
    TWO_COLUMNS("TWO_COLUMNS", "2 Col", 2),
    THREE_COLUMNS("THREE_COLUMNS", "3 Col", 3);

    companion object {
        fun fromKey(key: String?): GridDensity =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: TWO_COLUMNS
    }
}

enum class WorkspaceMode(val storageKey: String, val label: String, val description: String) {
    UNIFIED("UNIFIED", "Unified", "Links & notes together in one sorted feed"),
    NOTES_BELOW_LINKS("NOTES_BELOW_LINKS", "Notes Below", "Saved Links on top, Notes & Checklists below"),
    SIDE_BY_SIDE("SIDE_BY_SIDE", "Side-by-Side", "Split 2-column view: Links | Notes"),
    DUAL_TABS("DUAL_TABS", "Dual Tabs", "Swipeable Links | Notes tabs");

    companion object {
        fun fromKey(key: String?): WorkspaceMode =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: UNIFIED
    }
}

@Immutable
data class AppearanceConfig(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.INDIGO,
    val cardStyle: CardStyle = CardStyle.GLASS,
    val thumbnailStyle: ThumbnailStyle = ThumbnailStyle.WIDE_16_9,
    val cornerRoundness: CornerRoundness = CornerRoundness.MEDIUM,
    val textSizeScale: TextSizeScale = TextSizeScale.DEFAULT,
    val gridDensity: GridDensity = GridDensity.TWO_COLUMNS,
    val workspaceMode: WorkspaceMode = WorkspaceMode.UNIFIED
)

class AppearancePreferences(private val context: Context) {

    val configFlow: Flow<AppearanceConfig> = context.appearanceDataStore.data.map { prefs ->
        val layoutVersion = prefs[KEY_LAYOUT_SCHEMA_VERSION] ?: 1
        val storedMode = WorkspaceMode.fromKey(prefs[KEY_WORKSPACE_MODE])
        // One-time v2 layout migration: move existing installs out of cramped SIDE_BY_SIDE default
        val resolvedMode = if (layoutVersion < CURRENT_LAYOUT_SCHEMA_VERSION && storedMode == WorkspaceMode.SIDE_BY_SIDE) {
            WorkspaceMode.UNIFIED
        } else {
            storedMode
        }
        AppearanceConfig(
            themeMode = ThemeMode.fromKey(prefs[KEY_THEME_MODE]),
            accentPalette = AccentPalette.fromKey(prefs[KEY_ACCENT_PALETTE]),
            cardStyle = CardStyle.fromKey(prefs[KEY_CARD_STYLE]),
            thumbnailStyle = ThumbnailStyle.fromKey(prefs[KEY_THUMBNAIL_STYLE]),
            cornerRoundness = CornerRoundness.fromKey(prefs[KEY_CORNER_ROUNDNESS]),
            textSizeScale = TextSizeScale.fromKey(prefs[KEY_TEXT_SIZE_SCALE]),
            gridDensity = GridDensity.fromKey(prefs[KEY_GRID_DENSITY]),
            workspaceMode = resolvedMode
        )
    }

    suspend fun runLayoutSchemaMigrationIfNeeded() {
        context.appearanceDataStore.edit { prefs ->
            val currentVersion = prefs[KEY_LAYOUT_SCHEMA_VERSION] ?: 1
            if (currentVersion < CURRENT_LAYOUT_SCHEMA_VERSION) {
                if (prefs[KEY_WORKSPACE_MODE] == WorkspaceMode.SIDE_BY_SIDE.storageKey) {
                    prefs[KEY_WORKSPACE_MODE] = WorkspaceMode.UNIFIED.storageKey
                }
                prefs[KEY_LAYOUT_SCHEMA_VERSION] = CURRENT_LAYOUT_SCHEMA_VERSION
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appearanceDataStore.edit { it[KEY_THEME_MODE] = mode.storageKey }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.appearanceDataStore.edit { it[KEY_ACCENT_PALETTE] = palette.storageKey }
    }

    suspend fun setCardStyle(style: CardStyle) {
        context.appearanceDataStore.edit { it[KEY_CARD_STYLE] = style.storageKey }
    }

    suspend fun setThumbnailStyle(style: ThumbnailStyle) {
        context.appearanceDataStore.edit { it[KEY_THUMBNAIL_STYLE] = style.storageKey }
    }

    suspend fun setCornerRoundness(roundness: CornerRoundness) {
        context.appearanceDataStore.edit { it[KEY_CORNER_ROUNDNESS] = roundness.storageKey }
    }

    suspend fun setTextSizeScale(scale: TextSizeScale) {
        context.appearanceDataStore.edit { it[KEY_TEXT_SIZE_SCALE] = scale.storageKey }
    }

    suspend fun setGridDensity(density: GridDensity) {
        context.appearanceDataStore.edit { it[KEY_GRID_DENSITY] = density.storageKey }
    }

    suspend fun setWorkspaceMode(mode: WorkspaceMode) {
        context.appearanceDataStore.edit {
            it[KEY_WORKSPACE_MODE] = mode.storageKey
            it[KEY_LAYOUT_SCHEMA_VERSION] = CURRENT_LAYOUT_SCHEMA_VERSION
        }
    }

    companion object {
        const val CURRENT_LAYOUT_SCHEMA_VERSION = 2
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        private val KEY_CARD_STYLE = stringPreferencesKey("card_style")
        private val KEY_THUMBNAIL_STYLE = stringPreferencesKey("thumbnail_style")
        private val KEY_CORNER_ROUNDNESS = stringPreferencesKey("corner_roundness")
        private val KEY_TEXT_SIZE_SCALE = stringPreferencesKey("text_size_scale")
        private val KEY_GRID_DENSITY = stringPreferencesKey("grid_density")
        private val KEY_WORKSPACE_MODE = stringPreferencesKey("workspace_mode")
        private val KEY_LAYOUT_SCHEMA_VERSION = intPreferencesKey("layout_schema_version")
    }
}
