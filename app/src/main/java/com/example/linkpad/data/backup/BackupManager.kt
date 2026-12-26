package com.example.linkpad.data.backup

import android.content.Context
import android.net.Uri
import com.example.linkpad.data.local.CollectionDao
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteDao
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.EntryType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupPayload(
    val version: Int = 3,
    val exportedAt: Long = System.currentTimeMillis(),
    val includesHidden: Boolean = false,
    val collections: List<BackupCollection> = emptyList(),
    val links: List<BackupLink> = emptyList()
)

@Serializable
data class BackupCollection(
    val name: String,
    val colorHex: String,
    val iconName: String
)

@Serializable
data class BackupLink(
    val entryType: String = EntryType.LINK.storageKey,
    val url: String? = null,
    val title: String,
    val note: String,
    val thumbnailUrl: String? = null,
    val platform: String = "WEB",
    val collectionName: String? = null,
    val checklistJson: String? = null,
    val colorTagHex: String? = null,
    val isPinned: Boolean = false,
    val isHidden: Boolean = false,
    val reminderAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)

data class BackupResult(
    val count: Int,
    val success: Boolean,
    val message: String
)

class BackupManager(
    private val context: Context,
    private val linkNoteDao: LinkNoteDao,
    private val collectionDao: CollectionDao
) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportToUri(uri: Uri, includeHidden: Boolean): BackupResult = withContext(Dispatchers.IO) {
        try {
            val collections = collectionDao.getAllSnapshot()
            val collectionNameById = collections.associate { it.id to it.name }
            val links = if (includeHidden) {
                linkNoteDao.getAllSnapshot()
            } else {
                linkNoteDao.getAllVisibleSnapshot()
            }

            val payload = BackupPayload(
                version = 3,
                exportedAt = System.currentTimeMillis(),
                includesHidden = includeHidden,
                collections = collections.map {
                    BackupCollection(it.name, it.colorHex, it.iconName)
                },
                links = links.map { note ->
                    BackupLink(
                        entryType = note.entryType,
                        url = note.url,
                        title = note.title,
                        note = note.note,
                        thumbnailUrl = note.thumbnailUrl,
                        platform = note.platform,
                        collectionName = note.collectionId?.let { collectionNameById[it] },
                        checklistJson = note.checklistJson,
                        colorTagHex = note.colorTagHex,
                        isPinned = note.isPinned,
                        isHidden = note.isHidden,
                        reminderAt = note.reminderAt,
                        createdAt = note.createdAt,
                        updatedAt = note.updatedAt
                    )
                }
            )

            val encoded = json.encodeToString(payload)
            val stream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext BackupResult(0, false, "Couldn't open destination file")
            stream.use { it.write(encoded.toByteArray(Charsets.UTF_8)) }

            BackupResult(
                count = links.size,
                success = true,
                message = "Exported ${links.size} items"
            )
        } catch (e: Exception) {
            BackupResult(0, false, e.message ?: "Export failed")
        }
    }

    suspend fun importFromUri(uri: Uri): BackupResult = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext BackupResult(0, false, "Couldn't read selected file")
            val raw = stream.use { it.readBytes().toString(Charsets.UTF_8) }
            val payload = json.decodeFromString<BackupPayload>(raw)

            val collectionIdsByName = mutableMapOf<String, Long>()
            collectionDao.getAllSnapshot().forEach {
                collectionIdsByName[it.name.lowercase()] = it.id
            }

            payload.collections.forEach { backupCol ->
                val key = backupCol.name.lowercase()
                if (key !in collectionIdsByName) {
                    val id = collectionDao.insert(
                        CollectionEntity(
                            name = backupCol.name,
                            colorHex = backupCol.colorHex,
                            iconName = backupCol.iconName
                        )
                    )
                    collectionIdsByName[key] = id
                }
            }

            val existingKeys = linkNoteDao.getAllSnapshot()
                .map { "${it.url.orEmpty()}|${it.title}|${it.createdAt}" }
                .toHashSet()

            var importedCount = 0
            payload.links.forEach { link ->
                val dedupeKey = "${link.url.orEmpty()}|${link.title}|${link.createdAt}"
                if (dedupeKey in existingKeys) return@forEach

                val collectionId = link.collectionName?.lowercase()?.let { collectionIdsByName[it] }
                linkNoteDao.insert(
                    LinkNoteEntity(
                        entryType = link.entryType,
                        url = link.url,
                        title = link.title,
                        note = link.note,
                        thumbnailUrl = link.thumbnailUrl,
                        localThumbnailPath = null,
                        platform = link.platform,
                        collectionId = collectionId,
                        checklistJson = link.checklistJson,
                        colorTagHex = link.colorTagHex,
                        attachmentPathsJson = null,
                        isPinned = link.isPinned,
                        isHidden = link.isHidden,
                        isTrashed = false,
                        trashedAt = null,
                        reminderAt = null,
                        createdAt = link.createdAt,
                        updatedAt = link.updatedAt
                    )
                )
                existingKeys.add(dedupeKey)
                importedCount++
            }

            BackupResult(
                count = importedCount,
                success = true,
                message = if (importedCount == 0) "No new items to import" else "Imported $importedCount items"
            )
        } catch (e: Exception) {
            BackupResult(0, false, "Invalid backup file: ${e.message ?: "parse error"}")
        }
    }
}
