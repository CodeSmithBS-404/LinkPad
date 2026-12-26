package com.example.linkpad.data

import com.example.linkpad.data.local.CollectionDao
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteDao
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.local.LocalThumbnailStore
import com.example.linkpad.data.local.VaultFileStore
import com.example.linkpad.data.metadata.LinkMetadata
import com.example.linkpad.data.metadata.MetadataFetcher
import com.example.linkpad.data.model.AttachmentMeta
import com.example.linkpad.data.model.ChecklistItem
import com.example.linkpad.data.model.EntryJsonCodec
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.worker.ReminderScheduler
import kotlinx.coroutines.flow.Flow

class LinkNoteRepository(
    private val dao: LinkNoteDao,
    private val collectionDao: CollectionDao,
    private val metadataFetcher: MetadataFetcher,
    private val thumbnailStore: LocalThumbnailStore,
    val fileStore: VaultFileStore,
    private val reminderScheduler: ReminderScheduler
) {

    fun observeVisibleNotes(): Flow<List<LinkNoteEntity>> = dao.observeVisible()

    fun observeHiddenNotes(): Flow<List<LinkNoteEntity>> = dao.observeHidden()

    fun observeTrashedNotes(): Flow<List<LinkNoteEntity>> = dao.observeTrashed()

    fun observeNoteById(id: Long): Flow<LinkNoteEntity?> = dao.observeById(id)

    fun observeCollections(): Flow<List<CollectionEntity>> = collectionDao.observeAll()

    suspend fun getNoteById(id: Long): LinkNoteEntity? = dao.getById(id)

    suspend fun fetchMetadata(url: String): LinkMetadata = metadataFetcher.fetch(url)

    suspend fun saveNote(
        url: String?,
        title: String,
        note: String,
        thumbnailUrl: String?,
        platform: String,
        entryType: EntryType = EntryType.LINK,
        collectionId: Long? = null,
        checklist: List<ChecklistItem> = emptyList(),
        colorTagHex: String? = null,
        attachments: List<AttachmentMeta> = emptyList(),
        isHidden: Boolean = false,
        createdAt: Long = System.currentTimeMillis()
    ): Long {
        val localPath = if (entryType == EntryType.LINK) {
            thumbnailStore.downloadAndSave(thumbnailUrl, isHidden)
        } else {
            null
        }
        val cleanTitle = title.trim().ifEmpty {
            url?.trim()?.takeIf { it.isNotEmpty() } ?: when (entryType) {
                EntryType.NOTE -> "Untitled Note"
                EntryType.CHECKLIST -> "Untitled Checklist"
                EntryType.FILE -> attachments.firstOrNull()?.displayName ?: "Saved File"
                EntryType.LINK -> "Saved Link"
            }
        }
        val entity = LinkNoteEntity(
            entryType = entryType.storageKey,
            url = url?.trim()?.takeIf { it.isNotEmpty() },
            title = cleanTitle,
            note = note.trim(),
            thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
            localThumbnailPath = localPath,
            platform = platform,
            collectionId = collectionId,
            checklistJson = EntryJsonCodec.encodeChecklist(checklist),
            colorTagHex = colorTagHex,
            attachmentPathsJson = EntryJsonCodec.encodeAttachments(attachments),
            isPinned = false,
            isHidden = isHidden,
            isTrashed = false,
            trashedAt = null,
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
        val cleanTitle = title.trim().ifEmpty { "Untitled" }
        dao.updateTitleAndNote(id, cleanTitle, note.trim())
    }

    suspend fun appendNoteText(id: Long, extraText: String): LinkNoteEntity? {
        val trimmed = extraText.trim()
        if (trimmed.isEmpty()) return dao.getById(id)
        val existing = dao.getById(id) ?: return null
        val updatedNote = if (existing.note.isBlank()) {
            trimmed
        } else {
            "${existing.note}\n$trimmed"
        }
        dao.updateNoteText(id, updatedNote)
        return existing.copy(note = updatedNote, updatedAt = System.currentTimeMillis())
    }

    suspend fun updateChecklist(id: Long, items: List<ChecklistItem>) {
        dao.updateChecklist(id, EntryJsonCodec.encodeChecklist(items))
    }

    suspend fun toggleChecklistItem(entity: LinkNoteEntity, itemId: String) {
        val items = EntryJsonCodec.decodeChecklist(entity.checklistJson)
        val updated = items.map { item ->
            if (item.id == itemId) item.copy(isChecked = !item.isChecked) else item
        }
        dao.updateChecklist(entity.id, EntryJsonCodec.encodeChecklist(updated))
    }

    suspend fun updateColorTag(id: Long, colorHex: String?) {
        dao.updateColorTag(id, colorHex)
    }

    suspend fun addAttachment(entity: LinkNoteEntity, meta: AttachmentMeta): List<AttachmentMeta> {
        val current = EntryJsonCodec.decodeAttachments(entity.attachmentPathsJson)
        val updated = current + meta
        dao.updateAttachments(entity.id, EntryJsonCodec.encodeAttachments(updated))
        return updated
    }

    suspend fun removeAttachment(entity: LinkNoteEntity, meta: AttachmentMeta): List<AttachmentMeta> {
        val current = EntryJsonCodec.decodeAttachments(entity.attachmentPathsJson)
        val updated = current.filterNot { it.path == meta.path }
        dao.updateAttachments(entity.id, EntryJsonCodec.encodeAttachments(updated))
        fileStore.deleteAttachments(listOf(meta))
        return updated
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
        val movedThumb = thumbnailStore.moveThumbnail(entity.localThumbnailPath, toHidden = hidden)
        val currentAttachments = EntryJsonCodec.decodeAttachments(entity.attachmentPathsJson)
        val movedAttachments = fileStore.moveAttachments(currentAttachments, toHidden = hidden)
        val movedAttachmentsJson = EntryJsonCodec.encodeAttachments(movedAttachments)

        dao.updateHiddenAndMedia(
            id = entity.id,
            isHidden = hidden,
            localThumbnailPath = movedThumb,
            attachmentPathsJson = movedAttachmentsJson
        )
        return entity.copy(
            isHidden = hidden,
            localThumbnailPath = movedThumb,
            attachmentPathsJson = movedAttachmentsJson,
            isPinned = if (hidden) false else entity.isPinned
        )
    }

    suspend fun setHiddenBatch(ids: List<Long>, hidden: Boolean): List<LinkNoteEntity> {
        val items = dao.getByIds(ids)
        return items.map { setHidden(it, hidden) }
    }

    suspend fun moveToTrash(entity: LinkNoteEntity) {
        reminderScheduler.cancel(entity.id)
        dao.updateTrashState(entity.id, isTrashed = true, trashedAt = System.currentTimeMillis())
    }

    suspend fun restoreFromTrash(entity: LinkNoteEntity) {
        dao.updateTrashState(entity.id, isTrashed = false, trashedAt = null)
    }

    suspend fun trashBatch(ids: List<Long>) {
        val now = System.currentTimeMillis()
        ids.forEach { id ->
            reminderScheduler.cancel(id)
            dao.updateTrashState(id, isTrashed = true, trashedAt = now)
        }
    }

    suspend fun deleteNoteForever(entity: LinkNoteEntity) {
        reminderScheduler.cancel(entity.id)
        dao.delete(entity)
        thumbnailStore.deleteThumbnail(entity.localThumbnailPath)
        fileStore.deleteAttachments(EntryJsonCodec.decodeAttachments(entity.attachmentPathsJson))
    }

    suspend fun deleteNotesForeverBatch(ids: List<Long>) {
        val items = dao.getByIds(ids)
        items.forEach {
            reminderScheduler.cancel(it.id)
            thumbnailStore.deleteThumbnail(it.localThumbnailPath)
            fileStore.deleteAttachments(EntryJsonCodec.decodeAttachments(it.attachmentPathsJson))
        }
        dao.deleteByIds(ids)
    }

    suspend fun retryMetadataFetch(
        entity: LinkNoteEntity,
        clearLowRes: Boolean = false
    ): LinkMetadata? {
        val targetUrl = entity.url ?: return null
        val existingIsLowRes = if (clearLowRes) {
            thumbnailStore.deleteIfLowRes(entity.localThumbnailPath)
        } else {
            thumbnailStore.isLowResThumbnail(entity.localThumbnailPath)
        }

        val metadata = metadataFetcher.fetch(targetUrl)
        val updatedTitle = if (metadata.fetchedSuccessfully) metadata.title else entity.title
        val candidateRemoteThumb = metadata.thumbnailUrl
            ?: if (clearLowRes && existingIsLowRes) null else entity.thumbnailUrl
        val downloadedPath = if (!candidateRemoteThumb.isNullOrBlank()) {
            val newPath = thumbnailStore.downloadAndSave(candidateRemoteThumb, entity.isHidden)
            if (newPath != null && newPath != entity.localThumbnailPath) {
                thumbnailStore.deleteThumbnail(entity.localThumbnailPath)
            }
            when {
                newPath != null -> newPath
                clearLowRes && existingIsLowRes -> null
                existingIsLowRes -> null
                else -> entity.localThumbnailPath
            }
        } else if (clearLowRes && existingIsLowRes) {
            null
        } else {
            if (existingIsLowRes) null else entity.localThumbnailPath
        }

        val finalRemoteThumb = if (downloadedPath == null && clearLowRes) null else candidateRemoteThumb

        dao.updateMetadata(
            id = entity.id,
            title = updatedTitle,
            thumbnailUrl = finalRemoteThumb,
            localThumbnailPath = downloadedPath,
            platform = metadata.platform.storageKey
        )
        return metadata
    }

    /**
     * Enriches a newly saved link in the background without blocking ShareReceiverActivity.finish().
     */
    suspend fun enrichSavedLinkInBackground(
        id: Long,
        url: String,
        isHidden: Boolean,
        preserveUserTitle: Boolean
    ): LinkNoteEntity? {
        val existing = dao.getById(id) ?: return null
        val metadata = metadataFetcher.fetch(url)
        val updatedTitle = if (preserveUserTitle || !metadata.fetchedSuccessfully) existing.title else metadata.title
        val updatedRemoteThumb = metadata.thumbnailUrl ?: existing.thumbnailUrl
        val downloadedPath = if (!updatedRemoteThumb.isNullOrBlank()) {
            thumbnailStore.downloadAndSave(updatedRemoteThumb, isHidden) ?: existing.localThumbnailPath
        } else {
            existing.localThumbnailPath
        }
        dao.updateMetadata(
            id = id,
            title = updatedTitle,
            thumbnailUrl = updatedRemoteThumb,
            localThumbnailPath = downloadedPath,
            platform = metadata.platform.storageKey
        )
        return dao.getById(id)
    }

    suspend fun refreshAllHdThumbnails(onProgress: (done: Int, total: Int) -> Unit): Int {
        val allLinks = dao.getAllSnapshot().filter { !it.url.isNullOrBlank() && it.entryType == EntryType.LINK.storageKey }
        if (allLinks.isEmpty()) {
            onProgress(0, 0)
            return 0
        }
        var updatedCount = 0
        allLinks.forEachIndexed { index, entity ->
            val result = runCatching { retryMetadataFetch(entity, clearLowRes = true) }.getOrNull()
            if (result != null && result.thumbnailUrl != null) updatedCount++
            onProgress(index + 1, allLinks.size)
        }
        return updatedCount
    }
}
