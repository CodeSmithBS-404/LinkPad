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
import com.example.linkpad.data.security.VaultCryptoManager
import com.example.linkpad.worker.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LinkNoteRepository(
    private val dao: LinkNoteDao,
    private val collectionDao: CollectionDao,
    private val metadataFetcher: MetadataFetcher,
    private val thumbnailStore: LocalThumbnailStore,
    val fileStore: VaultFileStore,
    private val reminderScheduler: ReminderScheduler
) {

    fun observeVisibleNotes(): Flow<List<LinkNoteEntity>> = dao.observeVisible()

    /**
     * Hidden vault rows are decrypted strictly in memory while the Vault is unlocked.
     */
    fun observeHiddenNotesDecrypted(): Flow<List<LinkNoteEntity>> =
        dao.observeHidden().map { list -> list.map(VaultCryptoManager::decryptEntity) }

    fun observeHiddenNotes(): Flow<List<LinkNoteEntity>> = observeHiddenNotesDecrypted()

    fun observeTrashedNotes(): Flow<List<LinkNoteEntity>> =
        dao.observeTrashed().map { list ->
            list.map { if (it.isHidden) VaultCryptoManager.decryptEntity(it) else it }
        }

    fun observeNoteById(id: Long): Flow<LinkNoteEntity?> =
        dao.observeById(id).map { entity ->
            entity?.let { if (it.isHidden) VaultCryptoManager.decryptEntity(it) else it }
        }

    fun observeCollections(): Flow<List<CollectionEntity>> = collectionDao.observeAll()

    suspend fun getNoteById(id: Long): LinkNoteEntity? {
        val raw = dao.getById(id) ?: return null
        return if (raw.isHidden) VaultCryptoManager.decryptEntity(raw) else raw
    }

    suspend fun fetchMetadata(url: String): LinkMetadata = metadataFetcher.fetch(url)

    suspend fun recordOpened(id: Long) {
        if (id > 0L) {
            dao.recordOpened(id)
        }
    }

    suspend fun cleanupOrphanBlankNotes(): Int = dao.deleteOrphanBlankNotes()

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
            openCount = 0,
            lastOpenedAt = null,
            createdAt = createdAt,
            updatedAt = createdAt
        )
        val persisted = if (isHidden) VaultCryptoManager.encryptEntity(entity) else entity
        return dao.insert(persisted)
    }

    suspend fun restoreNote(entity: LinkNoteEntity) {
        val persisted = if (entity.isHidden) VaultCryptoManager.encryptEntity(entity) else entity
        dao.insert(persisted)
    }

    suspend fun togglePin(entity: LinkNoteEntity) {
        dao.updatePinned(entity.id, !entity.isPinned)
    }

    suspend fun updateTitleAndNote(id: Long, title: String, note: String) {
        val existing = dao.getById(id)
        val cleanTitle = title.trim().ifEmpty { "Untitled" }
        val cleanNote = note.trim()
        if (existing?.isHidden == true) {
            dao.update(
                existing.copy(
                    title = VaultCryptoManager.encrypt(cleanTitle),
                    url = VaultCryptoManager.encryptNullable(VaultCryptoManager.decryptNullable(existing.url)),
                    note = VaultCryptoManager.encrypt(cleanNote),
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            dao.updateTitleAndNote(id, cleanTitle, cleanNote)
        }
    }

    suspend fun appendNoteText(id: Long, extraText: String): LinkNoteEntity? {
        val trimmed = extraText.trim()
        if (trimmed.isEmpty()) return getNoteById(id)
        val existingRaw = dao.getById(id) ?: return null
        val existingPlain = if (existingRaw.isHidden) VaultCryptoManager.decryptEntity(existingRaw) else existingRaw
        val updatedNote = if (existingPlain.note.isBlank()) {
            trimmed
        } else {
            "${existingPlain.note}\n$trimmed"
        }
        val toStore = if (existingRaw.isHidden) VaultCryptoManager.encrypt(updatedNote) else updatedNote
        dao.updateNoteText(id, toStore)
        return existingPlain.copy(note = updatedNote, updatedAt = System.currentTimeMillis())
    }

    suspend fun updateChecklist(id: Long, items: List<ChecklistItem>) {
        val existing = dao.getById(id)
        val encoded = EntryJsonCodec.encodeChecklist(items)
        val stored = if (existing?.isHidden == true) VaultCryptoManager.encryptNullable(encoded) else encoded
        dao.updateChecklist(id, stored)
    }

    suspend fun toggleChecklistItem(entity: LinkNoteEntity, itemId: String) {
        val plain = if (entity.isHidden) VaultCryptoManager.decryptEntity(entity) else entity
        val items = EntryJsonCodec.decodeChecklist(plain.checklistJson)
        val updated = items.map { item ->
            if (item.id == itemId) item.copy(isChecked = !item.isChecked) else item
        }
        val encoded = EntryJsonCodec.encodeChecklist(updated)
        val stored = if (entity.isHidden) VaultCryptoManager.encryptNullable(encoded) else encoded
        dao.updateChecklist(entity.id, stored)
    }

    suspend fun saveAiNotes(
        id: Long,
        aiNotes: String?,
        sourceMode: String?,
        hasAiContext: Boolean = !aiNotes.isNullOrBlank()
    ) {
        val existing = dao.getById(id)
        val clean = if (hasAiContext) aiNotes?.trim()?.takeIf { it.isNotEmpty() } else null
        val stored = if (existing?.isHidden == true) VaultCryptoManager.encryptNullable(clean) else clean
        val now = System.currentTimeMillis()
        dao.updateAiNotes(
            id = id,
            aiNotes = stored,
            aiSourceMode = if (clean != null) sourceMode else null,
            hasAiContext = clean != null,
            aiUpdatedAt = if (clean != null) now else null,
            updatedAt = now
        )
    }

    suspend fun updateColorTag(id: Long, colorHex: String?) {
        dao.updateColorTag(id, colorHex)
    }

    suspend fun updateCollection(id: Long, collectionId: Long?) {
        dao.updateCollection(id, collectionId)
    }

    suspend fun updateAttachments(id: Long, attachments: List<AttachmentMeta>) {
        dao.updateAttachments(id, EntryJsonCodec.encodeAttachments(attachments))
    }

    suspend fun addAttachment(entity: LinkNoteEntity, meta: AttachmentMeta) {
        val current = EntryJsonCodec.decodeAttachments(entity.attachmentPathsJson)
        updateAttachments(entity.id, current + meta)
    }

    suspend fun removeAttachment(entity: LinkNoteEntity, meta: AttachmentMeta) {
        val current = EntryJsonCodec.decodeAttachments(entity.attachmentPathsJson)
        val remaining = current.filterNot { it.path == meta.path }
        updateAttachments(entity.id, remaining)
        fileStore.deleteAttachments(listOf(meta))
    }

    suspend fun setReminder(id: Long, triggerAtMillis: Long?) {
        dao.updateReminder(id, triggerAtMillis)
        if (triggerAtMillis == null || triggerAtMillis <= System.currentTimeMillis()) {
            reminderScheduler.cancel(id)
        } else {
            reminderScheduler.schedule(id, triggerAtMillis)
        }
    }

    suspend fun setReminder(entity: LinkNoteEntity, triggerAtMillis: Long?) {
        setReminder(entity.id, triggerAtMillis)
    }

    suspend fun setHidden(entity: LinkNoteEntity, hidden: Boolean): LinkNoteEntity {
        val plain = VaultCryptoManager.decryptEntity(entity)
        val movedThumb = thumbnailStore.moveThumbnail(plain.localThumbnailPath, toHidden = hidden)
        val currentAttachments = EntryJsonCodec.decodeAttachments(plain.attachmentPathsJson)
        val movedAttachments = fileStore.moveAttachments(currentAttachments, toHidden = hidden)
        val movedAttachmentsJson = EntryJsonCodec.encodeAttachments(movedAttachments)

        val updatedPlain = plain.copy(
            isHidden = hidden,
            localThumbnailPath = movedThumb,
            attachmentPathsJson = movedAttachmentsJson,
            isPinned = if (hidden) false else plain.isPinned,
            updatedAt = System.currentTimeMillis()
        )
        val toPersist = if (hidden) {
            VaultCryptoManager.encryptEntity(updatedPlain)
        } else {
            updatedPlain
        }
        dao.update(toPersist)
        return updatedPlain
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
        val plain = if (entity.isHidden) VaultCryptoManager.decryptEntity(entity) else entity
        val targetUrl = plain.url ?: return null
        val existingIsLowRes = if (clearLowRes) {
            thumbnailStore.deleteIfLowRes(plain.localThumbnailPath)
        } else {
            thumbnailStore.isLowResThumbnail(plain.localThumbnailPath)
        }

        val metadata = metadataFetcher.fetch(targetUrl)
        val updatedTitle = if (metadata.fetchedSuccessfully) metadata.title else plain.title
        val candidateRemoteThumb = metadata.thumbnailUrl
            ?: if (clearLowRes && existingIsLowRes) null else plain.thumbnailUrl
        val downloadedPath = if (!candidateRemoteThumb.isNullOrBlank()) {
            val newPath = thumbnailStore.downloadAndSave(candidateRemoteThumb, plain.isHidden)
            if (newPath != null && newPath != plain.localThumbnailPath) {
                thumbnailStore.deleteThumbnail(plain.localThumbnailPath)
            }
            when {
                newPath != null -> newPath
                clearLowRes && existingIsLowRes -> null
                existingIsLowRes -> null
                else -> plain.localThumbnailPath
            }
        } else {
            if (existingIsLowRes) null else plain.localThumbnailPath
        }

        val finalRemoteThumb = if (downloadedPath == null && clearLowRes) null else candidateRemoteThumb
        val storedTitle = if (plain.isHidden) VaultCryptoManager.encrypt(updatedTitle) else updatedTitle

        dao.updateMetadata(
            id = plain.id,
            title = storedTitle,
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
        val existingRaw = dao.getById(id) ?: return null
        val existing = if (isHidden) VaultCryptoManager.decryptEntity(existingRaw) else existingRaw
        val metadata = metadataFetcher.fetch(url)
        val updatedTitle = if (preserveUserTitle || !metadata.fetchedSuccessfully) existing.title else metadata.title
        val updatedRemoteThumb = metadata.thumbnailUrl ?: existing.thumbnailUrl
        val downloadedPath = if (!updatedRemoteThumb.isNullOrBlank()) {
            thumbnailStore.downloadAndSave(updatedRemoteThumb, isHidden) ?: existing.localThumbnailPath
        } else {
            existing.localThumbnailPath
        }
        val storedTitle = if (isHidden) VaultCryptoManager.encrypt(updatedTitle) else updatedTitle
        dao.updateMetadata(
            id = id,
            title = storedTitle,
            thumbnailUrl = updatedRemoteThumb,
            localThumbnailPath = downloadedPath,
            platform = metadata.platform.storageKey
        )
        return getNoteById(id)
    }

    suspend fun refreshAllHdThumbnails(onProgress: (done: Int, total: Int) -> Unit): Int {
        val allLinks = dao.getAllSnapshot()
            .filter { it.entryType == EntryType.LINK.storageKey }
            .map { if (it.isHidden) VaultCryptoManager.decryptEntity(it) else it }
            .filter { !it.url.isNullOrBlank() }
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
