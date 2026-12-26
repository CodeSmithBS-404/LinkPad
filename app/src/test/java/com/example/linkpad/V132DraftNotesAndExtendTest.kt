package com.example.linkpad

import com.example.linkpad.ai.ExtractedPageData
import com.example.linkpad.ai.LocalContentSummaryEngine
import com.example.linkpad.ai.VideoNoteAiEngine
import com.example.linkpad.data.local.LinkPadDatabase
import com.example.linkpad.data.model.DraftNotePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager

class V132DraftNotesAndExtendTest {

    @Test
    fun draftFirstPolicyRejectsBlankAndAcceptsContent() {
        assertFalse(DraftNotePolicy.shouldPersistDraft("", ""))
        assertFalse(DraftNotePolicy.shouldPersistDraft("   ", "\n\t  "))
        assertTrue(DraftNotePolicy.shouldPersistDraft("Shopping", ""))
        assertTrue(DraftNotePolicy.shouldPersistDraft("", "Remember milk"))
        assertTrue(DraftNotePolicy.shouldPersistDraft("", "", checklistCount = 1))
        assertTrue(DraftNotePolicy.shouldPersistDraft("", "", attachmentCount = 1))
    }

    @Test
    fun orphanBlankNoteDetectionAndSqlCleanupWork() {
        assertTrue(DraftNotePolicy.isOrphanBlankNote("NOTE", "New Note", "", null, null))
        assertTrue(DraftNotePolicy.isOrphanBlankNote("NOTE", "   ", "  ", "", ""))
        assertFalse(DraftNotePolicy.isOrphanBlankNote("NOTE", "New Note", "Has text", null, null))
        assertFalse(DraftNotePolicy.isOrphanBlankNote("NOTE", "My Idea", "", null, null))
        assertFalse(DraftNotePolicy.isOrphanBlankNote("LINK", "New Note", "", null, null))

        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { stmt ->
                stmt.execute(
                    """
                    CREATE TABLE `link_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `entryType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `checklistJson` TEXT,
                        `attachmentPathsJson` TEXT
                    )
                    """.trimIndent()
                )
                stmt.execute("INSERT INTO `link_notes` (`entryType`, `title`, `note`) VALUES ('NOTE', 'New Note', '')")
                stmt.execute("INSERT INTO `link_notes` (`entryType`, `title`, `note`) VALUES ('NOTE', '   ', '   ')")
                stmt.execute("INSERT INTO `link_notes` (`entryType`, `title`, `note`) VALUES ('NOTE', 'Real Note', 'Keep me')")
                stmt.execute("INSERT INTO `link_notes` (`entryType`, `title`, `note`) VALUES ('LINK', 'New Note', '')")

                val deleted = stmt.executeUpdate(
                    """
                    DELETE FROM `link_notes`
                    WHERE `entryType` = 'NOTE'
                      AND (TRIM(`title`) = '' OR `title` = 'New Note')
                      AND TRIM(`note`) = ''
                      AND (`checklistJson` IS NULL OR TRIM(`checklistJson`) = '')
                      AND (`attachmentPathsJson` IS NULL OR TRIM(`attachmentPathsJson`) = '')
                    """.trimIndent()
                )
                assertEquals(2, deleted)

                stmt.executeQuery("SELECT COUNT(*) FROM `link_notes`").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(2, rs.getInt(1))
                }
            }
        }
    }

    @Test
    fun inlineAiNoteGenerationProducesEditableStructuredNotes() {
        val content = ExtractedPageData(
            title = "Kotlin Coroutines Deep Dive",
            author = "Kotlin",
            description = "Structured concurrency simplifies async code cleanly across Android apps.\n00:00 Intro\n04:20 Dispatchers Explained",
            timestamps = VideoNoteAiEngine.extractTimestamps("00:00 Intro\n04:20 Dispatchers Explained")
        )
        val generated = LocalContentSummaryEngine.buildLocalSummary(content)!!
        assertTrue(generated.contains("04:20"))
        assertTrue(LinkPadDatabase.MIGRATION_5_6_STATEMENTS.isNotEmpty())
    }
}
