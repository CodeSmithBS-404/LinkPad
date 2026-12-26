package com.example.linkpad

import com.example.linkpad.data.local.LinkPadDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager

class RoomMigrationTest {

    @Test
    fun migratesV1ThroughV6WithHasAiContextBackfill() {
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
                stmt.execute(
                    """
                    INSERT INTO `link_notes` (`id`, `url`, `title`, `note`, `thumbnailUrl`, `platform`, `createdAt`, `isPinned`)
                    VALUES (7, 'https://youtu.be/abc12345678', 'Kotlin Tips', 'Watch later', NULL, 'YOUTUBE', 1735200000000, 1)
                    """.trimIndent()
                )
                stmt.execute(
                    """
                    INSERT INTO `link_notes` (`id`, `url`, `title`, `note`, `thumbnailUrl`, `platform`, `createdAt`, `isPinned`)
                    VALUES (8, 'https://youtu.be/short123456', 'Thor || Thunder', '', NULL, 'YOUTUBE', 1735200000000, 0)
                    """.trimIndent()
                )

                LinkPadDatabase.MIGRATION_1_2_STATEMENTS.forEach { stmt.execute(it) }
                LinkPadDatabase.MIGRATION_2_3_STATEMENTS.forEach { stmt.execute(it) }
                LinkPadDatabase.MIGRATION_3_4_STATEMENTS.forEach { stmt.execute(it) }
                LinkPadDatabase.MIGRATION_4_5_STATEMENTS.forEach { stmt.execute(it) }

                // Simulate row 7 having real AI notes in v5 before upgrading to v6
                stmt.execute(
                    "UPDATE `link_notes` SET `aiNotes` = 'Insight headline\n• Bullet one', `aiSourceMode` = 'SMART_LOCAL' WHERE `id` = 7"
                )

                LinkPadDatabase.MIGRATION_5_6_STATEMENTS.forEach { stmt.execute(it) }

                stmt.executeQuery("SELECT `hasAiContext`, `aiNotes`, `openCount` FROM `link_notes` WHERE `id` = 7").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(1, rs.getInt("hasAiContext"))
                    assertEquals(0, rs.getInt("openCount"))
                }
                stmt.executeQuery("SELECT `hasAiContext`, `aiNotes` FROM `link_notes` WHERE `id` = 8").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(0, rs.getInt("hasAiContext"))
                    assertNull(rs.getString("aiNotes"))
                }
            }
        }
    }
}
