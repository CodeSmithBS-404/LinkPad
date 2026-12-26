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

    @Query("SELECT * FROM link_notes WHERE isHidden = 0 AND isTrashed = 0 ORDER BY isPinned DESC, createdAt DESC")
    fun observeVisible(): Flow<List<LinkNoteEntity>>

    @Query("SELECT * FROM link_notes WHERE isHidden = 1 AND isTrashed = 0 ORDER BY isPinned DESC, createdAt DESC")
    fun observeHidden(): Flow<List<LinkNoteEntity>>

    @Query("SELECT * FROM link_notes WHERE isTrashed = 1 ORDER BY trashedAt DESC, updatedAt DESC")
    fun observeTrashed(): Flow<List<LinkNoteEntity>>

    @Query("SELECT * FROM link_notes WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<LinkNoteEntity?>

    @Query("SELECT * FROM link_notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LinkNoteEntity?

    @Query("SELECT * FROM link_notes WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<LinkNoteEntity>

    @Query("SELECT * FROM link_notes WHERE isHidden = 0 AND isTrashed = 0 ORDER BY createdAt DESC")
    suspend fun getAllVisibleSnapshot(): List<LinkNoteEntity>

    @Query("SELECT * FROM link_notes WHERE isTrashed = 0 ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<LinkNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LinkNoteEntity): Long

    @Update
    suspend fun update(entity: LinkNoteEntity)

    @Delete
    suspend fun delete(entity: LinkNoteEntity)

    @Query("DELETE FROM link_notes WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE link_notes SET isPinned = :isPinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updatePinned(id: Long, isPinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE link_notes SET title = :title, note = :note, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateTitleAndNote(
        id: Long,
        title: String,
        note: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE link_notes SET note = :note, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateNoteText(
        id: Long,
        note: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE link_notes SET checklistJson = :checklistJson, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateChecklist(
        id: Long,
        checklistJson: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE link_notes SET colorTagHex = :colorTagHex, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateColorTag(
        id: Long,
        colorTagHex: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE link_notes SET attachmentPathsJson = :attachmentPathsJson, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateAttachments(
        id: Long,
        attachmentPathsJson: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE link_notes SET collectionId = :collectionId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateCollection(
        id: Long,
        collectionId: Long?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE link_notes SET reminderAt = :reminderAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateReminder(
        id: Long,
        reminderAt: Long?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE link_notes SET isTrashed = :isTrashed, trashedAt = :trashedAt, " +
            "isPinned = CASE WHEN :isTrashed = 1 THEN 0 ELSE isPinned END, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateTrashState(
        id: Long,
        isTrashed: Boolean,
        trashedAt: Long?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE link_notes SET isHidden = :isHidden, localThumbnailPath = :localThumbnailPath, " +
            "attachmentPathsJson = :attachmentPathsJson, " +
            "isPinned = CASE WHEN :isHidden = 1 THEN 0 ELSE isPinned END, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateHiddenAndMedia(
        id: Long,
        isHidden: Boolean,
        localThumbnailPath: String?,
        attachmentPathsJson: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE link_notes SET title = :title, thumbnailUrl = :thumbnailUrl, " +
            "localThumbnailPath = :localThumbnailPath, platform = :platform, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateMetadata(
        id: Long,
        title: String,
        thumbnailUrl: String?,
        localThumbnailPath: String?,
        platform: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE link_notes SET openCount = openCount + 1, lastOpenedAt = :openedAt WHERE id = :id")
    suspend fun recordOpened(
        id: Long,
        openedAt: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE link_notes SET aiNotes = :aiNotes, aiSourceMode = :aiSourceMode, " +
            "hasAiContext = :hasAiContext, aiUpdatedAt = :aiUpdatedAt, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateAiNotes(
        id: Long,
        aiNotes: String?,
        aiSourceMode: String?,
        hasAiContext: Boolean,
        aiUpdatedAt: Long?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        DELETE FROM link_notes
        WHERE entryType = 'NOTE'
          AND (TRIM(title) = '' OR title = 'New Note')
          AND TRIM(note) = ''
          AND (checklistJson IS NULL OR TRIM(checklistJson) = '')
          AND (attachmentPathsJson IS NULL OR TRIM(attachmentPathsJson) = '')
        """
    )
    suspend fun deleteOrphanBlankNotes(): Int
}
