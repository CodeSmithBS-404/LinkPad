package com.example.linkpad.data

import com.example.linkpad.data.local.CollectionDao
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteDao
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.local.LocalThumbnailStore
import com.example.linkpad.data.metadata.LinkMetadata
import com.example.linkpad.data.metadata.MetadataFetcher
import com.example.linkpad.worker.ReminderScheduler
import kotlinx.coroutines.flow.Flow

class LinkNoteRepository(
    private val dao: LinkNoteDao,
    private val collectionDao: CollectionDao,
    private val metadataFetcher: MetadataFetcher,
    private val thumbnailStore: LocalThumbnailStore,
    private val reminderScheduler: ReminderScheduler
) {

    fun observeVisibleNotes(): Flow<List<LinkNoteEntity>> = dao.observeVisible()

    fun observeHiddenNotes(): Flow<List<LinkNoteEntity>> = dao.observeHidden()

    fun observeNoteById(id: Long): Flow<LinkNoteEntity?> = dao.observeById(id)

    fun observeCollections(): Flow<List<CollectionEntity>> = collectionDao.observeAll()

    suspend fun getNoteById(id: Long): LinkNoteEntity? = dao.getById(id)

    suspend fun fetchMetadata(url: String): LinkMetadata = metadataFetcher.fetch(url)

    suspend fun saveNote(
        url: String,
        title: String,
        note: String,
        thumbnailUrl: String?,
        platform: String,
        collectionId: Long? = null,
        isHidden: Boolean = false,
        createdAt: Long = System.currentTimeMillis()
    ): Long {
        val localPath = thumbnailStore.downloadAndSave(thumbnailUrl, isHidden)
        val cleanTitle = title.trim().ifEmpty { url }
        val entity = LinkNoteEntity(
            url = url.trim(),
            title = cleanTitle,
            note = note.trim(),
            thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
            localThumbnailPath = localPath,
            platform = platform,
            collectionId = collectionId,
            isPinned = false,
            isHidden = isHidden,
            reminderAt = null,
            createdAt = createdAt,
            updatedAt = createdAt
        )
        return dao.insert(entity)
    }

    suspend fun restoreNote(entity: LinkNoteEntity) {
        dao.insert(entity)
    }

    suspend fun togglePin(entity: LinkNoteEntity) {
        dao.updatePinned(entity.id, !entity.isPinned)
    }

    suspend fun updateTitleAndNote(id: Long, title: String, note: String) {
        val cleanTitle = title.trim().ifEmpty { "Saved Link" }
        dao.updateTitleAndNote(id, cleanTitle, note.trim())
    }

    suspend fun updateCollection(id: Long, collectionId: Long?) {
        dao.updateCollection(id, collectionId)
    }

    suspend fun setReminder(id: Long, reminderAt: Long?) {
        dao.updateReminder(id, reminderAt)
        if (reminderAt != null && reminderAt > System.currentTimeMillis()) {
            reminderScheduler.schedule(id, reminderAt)
        } else {
            reminderScheduler.cancel(id)
        }
    }

    suspend fun setHidden(entity: LinkNoteEntity, hidden: Boolean): LinkNoteEntity {
        val movedPath = thumbnailStore.moveThumbnail(entity.localThumbnailPath, toHidden = hidden)
        dao.updateHiddenAndThumbnail(entity.id, hidden, movedPath)
        return entity.copy(
            isHidden = hidden,
            localThumbnailPath = movedPath,
            isPinned = if (hidden) false else entity.isPinned
        )
    }

    suspend fun setHiddenBatch(ids: List<Long>, hidden: Boolean): List<LinkNoteEntity> {
        val items = dao.getByIds(ids)
        val updated = mutableListOf<LinkNoteEntity>()
        for (entity in items) {
            updated.add(setHidden(entity, hidden))
        }
        return updated
    }

    suspend fun deleteNote(entity: LinkNoteEntity, deleteFile: Boolean = true) {
        reminderScheduler.cancel(entity.id)
        dao.delete(entity)
        if (deleteFile) {
            thumbnailStore.deleteThumbnail(entity.localThumbnailPath)
        }
    }

    suspend fun deleteNotesBatch(ids: List<Long>) {
        val items = dao.getByIds(ids)
        items.forEach {
            reminderScheduler.cancel(it.id)
            thumbnailStore.deleteThumbnail(it.localThumbnailPath)
        }
        dao.deleteByIds(ids)
    }

    suspend fun retryMetadataFetch(entity: LinkNoteEntity): LinkMetadata {
        val metadata = metadataFetcher.fetch(entity.url)
        val updatedTitle = if (metadata.fetchedSuccessfully) metadata.title else entity.title
        val updatedRemoteThumb = metadata.thumbnailUrl ?: entity.thumbnailUrl
        val downloadedPath = if (!updatedRemoteThumb.isNullOrBlank()) {
            val newPath = thumbnailStore.downloadAndSave(updatedRemoteThumb, entity.isHidden)
            if (newPath != null && newPath != entity.localThumbnailPath) {
                thumbnailStore.deleteThumbnail(entity.localThumbnailPath)
            }
            newPath ?: entity.localThumbnailPath
        } else {
            entity.localThumbnailPath
        }

        dao.updateMetadata(
            id = entity.id,
            title = updatedTitle,
            thumbnailUrl = updatedRemoteThumb,
            localThumbnailPath = downloadedPath,
            platform = metadata.platform.storageKey
        )
        return metadata
    }
}
