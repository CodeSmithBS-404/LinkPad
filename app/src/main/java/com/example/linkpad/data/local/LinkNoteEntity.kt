package com.example.linkpad.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.linkpad.data.model.EntryType

@Entity(
    tableName = "link_notes",
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["collectionId"]),
        Index(value = ["isHidden"]),
        Index(value = ["isTrashed"]),
        Index(value = ["entryType"])
    ]
)
data class LinkNoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val entryType: String = EntryType.LINK.storageKey,
    val url: String? = null,
    val title: String,
    val note: String = "",
    val thumbnailUrl: String? = null,
    val localThumbnailPath: String? = null,
    val platform: String = "WEB",
    val collectionId: Long? = null,
    val checklistJson: String? = null,
    val colorTagHex: String? = null,
    val attachmentPathsJson: String? = null,
    val isPinned: Boolean = false,
    val isHidden: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val reminderAt: Long? = null,
    val openCount: Int = 0,
    val lastOpenedAt: Long? = null,
    val aiNotes: String? = null,
    val aiSourceMode: String? = null,
    val aiUpdatedAt: Long? = null,
    val hasAiContext: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt
)
