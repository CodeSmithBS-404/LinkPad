package com.example.linkpad.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LinkNoteDao {

    @Query("SELECT * FROM link_notes ORDER BY isPinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<LinkNoteEntity>>

    @Query("SELECT * FROM link_notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LinkNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LinkNoteEntity): Long

    @Update
    suspend fun update(entity: LinkNoteEntity)

    @Delete
    suspend fun delete(entity: LinkNoteEntity)

    @Query("UPDATE link_notes SET isPinned = :isPinned WHERE id = :id")
    suspend fun updatePinned(id: Long, isPinned: Boolean)

    @Query("UPDATE link_notes SET title = :title, note = :note WHERE id = :id")
    suspend fun updateTitleAndNote(id: Long, title: String, note: String)

    @Query("UPDATE link_notes SET title = :title, thumbnailUrl = :thumbnailUrl, platform = :platform WHERE id = :id")
    suspend fun updateMetadata(id: Long, title: String, thumbnailUrl: String?, platform: String)
}
