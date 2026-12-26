package com.example.linkpad

import com.example.linkpad.data.backup.BackupCollection
import com.example.linkpad.data.backup.BackupLink
import com.example.linkpad.data.backup.BackupPayload
import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkPadDatabase
import com.example.linkpad.data.model.AttachmentMeta
import com.example.linkpad.data.model.ChecklistItem
import com.example.linkpad.data.model.EntryJsonCodec
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager

class StartupSmokeTest {

    @Test
    fun databaseSchemaCreationAndDefaultCollectionSeedingSucceed() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute(
                    """
                    CREATE TABLE IF NOT EXISTS `link_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `url` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `thumbnailUrl` TEXT,
                        `platform` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                LinkPadDatabase.MIGRATION_1_2_STATEMENTS.forEach { stmt.execute(it) }
                LinkPadDatabase.MIGRATION_2_3_STATEMENTS.forEach { stmt.execute(it) }

                CollectionEntity.DEFAULT_COLLECTIONS.forEach { col ->
                    stmt.execute(
                        "INSERT INTO `collections` (`name`, `colorHex`, `iconName`) " +
                            "VALUES ('${col.name}', '${col.colorHex}', '${col.iconName}')"
                    )
                }

                stmt.executeQuery("SELECT COUNT(*) FROM `collections`").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(CollectionEntity.DEFAULT_COLLECTIONS.size, rs.getInt(1))
                }
            }
        }
    }

    @Test
    fun backupPayloadAndNestedModelsSerializeCleanly() {
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
        val checklistJson = EntryJsonCodec.encodeChecklist(
            listOf(ChecklistItem(id = "c1", text = "Test item", isChecked = true))
        )
        val attachmentsJson = EntryJsonCodec.encodeAttachments(
            listOf(AttachmentMeta(path = "/app_files/a.pdf", displayName = "a.pdf", mimeType = "application/pdf"))
        )
        val payload = BackupPayload(
            version = 3,
            exportedAt = 1_750_000_000_000L,
            includesHidden = false,
            collections = listOf(BackupCollection("Coding", "#3B82F6", "code")),
            links = listOf(
                BackupLink(
                    entryType = "CHECKLIST",
                    url = null,
                    title = "Launch Checklist",
                    note = "Verify release APK",
                    collectionName = "Coding",
                    checklistJson = checklistJson,
                    createdAt = 1_750_000_000_000L,
                    updatedAt = 1_750_000_000_000L
                )
            )
        )

        val encoded = json.encodeToString(payload)
        val decoded = json.decodeFromString<BackupPayload>(encoded)

        assertEquals(payload, decoded)
        assertEquals(1, EntryJsonCodec.decodeChecklist(decoded.links.first().checklistJson).size)
        assertEquals(1, EntryJsonCodec.decodeAttachments(attachmentsJson).size)
    }
}
