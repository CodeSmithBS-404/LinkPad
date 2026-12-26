package com.example.linkpad.data

import com.example.linkpad.data.local.LinkNoteDao
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.LinkMetadata
import com.example.linkpad.data.metadata.MetadataFetcher
import kotlinx.coroutines.flow.Flow

class LinkNoteRepository(
    private val dao: LinkNoteDao,
    private val metadataFetcher: MetadataFetcher
) {

    fun observeAllNotes(): Flow<List<LinkNoteEntity>> = dao.observeAll()

    suspend fun fetchMetadata(url: String): LinkMetadata = metadataFetcher.fetch(url)

    suspend fun saveNote(
        url: String,
        title: String,
        note: String,
        thumbnailUrl: String?,
        platform: String,
        createdAt: Long = System.currentTimeMillis()
    ): Long {
        val cleanTitle = title.trim().ifEmpty { url }
        val entity = LinkNoteEntity(
            url = url.trim(),
            title = cleanTitle,
            note = note.trim(),
            thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
            platform = platform,
            createdAt = createdAt,
            isPinned = false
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

    suspend fun deleteNote(entity: LinkNoteEntity) {
        dao.delete(entity)
    }

    suspend fun retryMetadataFetch(entity: LinkNoteEntity): LinkMetadata {
        val metadata = metadataFetcher.fetch(entity.url)
        val updatedTitle = if (metadata.fetchedSuccessfully) metadata.title else entity.title
        val updatedThumb = metadata.thumbnailUrl ?: entity.thumbnailUrl
        dao.updateMetadata(
            id = entity.id,
            title = updatedTitle,
            thumbnailUrl = updatedThumb,
            platform = metadata.platform.storageKey
        )
        return metadata
    }
}
