package com.example.linkpad.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
        Index(value = ["isHidden"])
    ]
)
data class LinkNoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val url: String,
    val title: String,
    val note: String = "",
    val thumbnailUrl: String? = null,
    val localThumbnailPath: String? = null,
    val platform: String,
    val collectionId: Long? = null,
    val isPinned: Boolean = false,
    val isHidden: Boolean = false,
    val reminderAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt
)
