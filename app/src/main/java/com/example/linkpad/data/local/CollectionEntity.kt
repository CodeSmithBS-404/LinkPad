package com.example.linkpad.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val colorHex: String,
    val iconName: String
) {
    companion object {
        val DEFAULT_COLLECTIONS = listOf(
            CollectionEntity(name = "Watch Later", colorHex = "#EF4444", iconName = "play"),
            CollectionEntity(name = "Inspiration", colorHex = "#A855F7", iconName = "sparkle"),
            CollectionEntity(name = "Coding", colorHex = "#3B82F6", iconName = "code"),
            CollectionEntity(name = "Reads", colorHex = "#10B981", iconName = "book")
        )
    }
}
