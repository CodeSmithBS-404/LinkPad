package com.example.linkpad.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

enum class EntryType(val storageKey: String, val label: String) {
    LINK("LINK", "Link"),
    NOTE("NOTE", "Note"),
    CHECKLIST("CHECKLIST", "Checklist"),
    FILE("FILE", "File");

    companion object {
        fun fromKey(key: String?): EntryType =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: LINK
    }
}

@Serializable
data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isChecked: Boolean = false
)

@Serializable
data class AttachmentMeta(
    val path: String,
    val displayName: String,
    val mimeType: String
)

object EntryJsonCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeChecklist(items: List<ChecklistItem>): String? {
        if (items.isEmpty()) return null
        return json.encodeToString(items)
    }

    fun decodeChecklist(raw: String?): List<ChecklistItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<ChecklistItem>>(raw)
        }.getOrDefault(emptyList())
    }

    fun encodeAttachments(items: List<AttachmentMeta>): String? {
        if (items.isEmpty()) return null
        return json.encodeToString(items)
    }

    fun decodeAttachments(raw: String?): List<AttachmentMeta> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<AttachmentMeta>>(raw)
        }.getOrDefault(emptyList())
    }
}

enum class SortMode(
    val storageKey: String,
    val label: String,
    val description: String
) {
    SMART_FRECENCY("SMART_FRECENCY", "Smart Frecency", "Balances frequency, recency & unread items"),
    NEWEST_FIRST("NEWEST_FIRST", "Newest First", "Most recently saved items at the top"),
    OLDEST_FIRST("OLDEST_FIRST", "Oldest First", "Earliest saved items at the top"),
    TITLE_NATURAL_ASC("TITLE_NATURAL_ASC", "Title A → Z (Natural)", "Note 2 before Note 10"),
    TITLE_NATURAL_DESC("TITLE_NATURAL_DESC", "Title Z → A (Natural)", "Reverse natural order"),
    RECENTLY_MODIFIED("RECENTLY_MODIFIED", "Recently Modified", "Latest edits at the top"),
    PLATFORM_GROUPED("PLATFORM_GROUPED", "Platform / Type Grouped", "Grouped, then A → Z naturally");

    companion object {
        fun fromKey(key: String?): SortMode =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: NEWEST_FIRST
    }
}

enum class FeedFilter(val label: String) {
    ALL("All"),
    LINKS("Links"),
    NOTES("Notes"),
    CHECKLISTS("Checklists"),
    FILES("Files"),
    INSTAGRAM("Instagram"),
    YOUTUBE("YouTube"),
    DISCORD("Discord"),
    TWITCH("Twitch"),
    X("X"),
    OTHER("Other");

    fun matches(entryTypeKey: String, platformKey: String): Boolean {
        val type = EntryType.fromKey(entryTypeKey)
        val platform = platformKey.uppercase()
        return when (this) {
            ALL -> true
            LINKS -> type == EntryType.LINK
            NOTES -> type == EntryType.NOTE
            CHECKLISTS -> type == EntryType.CHECKLIST
            FILES -> type == EntryType.FILE
            INSTAGRAM -> type == EntryType.LINK && platform == "INSTAGRAM"
            YOUTUBE -> type == EntryType.LINK && platform == "YOUTUBE"
            DISCORD -> type == EntryType.LINK && platform == "DISCORD"
            TWITCH -> type == EntryType.LINK && platform == "TWITCH"
            X -> type == EntryType.LINK && platform == "X"
            OTHER -> type == EntryType.LINK && platform !in setOf("INSTAGRAM", "YOUTUBE", "DISCORD", "TWITCH", "X")
        }
    }
}

val NOTE_COLOR_TAGS = listOf(
    "#6366F1", // Indigo
    "#10B981", // Emerald
    "#F59E0B", // Amber
    "#EC4899", // Pink
    "#06B6D4", // Cyan
    "#8B5CF6", // Violet
    "#F97316", // Orange
    "#64748B"  // Slate
)

object DraftNotePolicy {
    const val DRAFT_NOTE_ID = 0L

    fun shouldPersistDraft(
        title: String,
        note: String,
        checklistCount: Int = 0,
        attachmentCount: Int = 0
    ): Boolean {
        return title.isNotBlank() ||
            note.isNotBlank() ||
            checklistCount > 0 ||
            attachmentCount > 0
    }

    fun isOrphanBlankNote(
        entryType: String,
        title: String,
        note: String,
        checklistJson: String?,
        attachmentPathsJson: String?
    ): Boolean {
        return entryType == EntryType.NOTE.storageKey &&
            (title.trim().isEmpty() || title == "New Note") &&
            note.trim().isEmpty() &&
            checklistJson.isNullOrBlank() &&
            attachmentPathsJson.isNullOrBlank()
    }
}
