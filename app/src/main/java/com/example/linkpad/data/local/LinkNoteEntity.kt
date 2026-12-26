package com.example.linkpad.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "link_notes")
data class LinkNoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val url: String,
    val title: String,
    val note: String = "",
    val thumbnailUrl: String? = null,
    val platform: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false
)
