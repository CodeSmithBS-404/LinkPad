package com.example.linkpad

import com.example.linkpad.data.local.LinkPadDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager

class RoomMigrationTest {

    @Test
    fun migratesV1ToV2ToV3WithoutDataLoss() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { stmt ->
                // Create original v1 schema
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
                    VALUES (7, 'https://youtu.be/abc12345678', 'Kotlin Tips', 'Watch later', 'https://img.youtube.com/vi/abc12345678/hqdefault.jpg', 'YOUTUBE', 1735200000000, 1)
                    """.trimIndent()
                )

                // Run exact SQL statements from MIGRATION_1_2
                LinkPadDatabase.MIGRATION_1_2_STATEMENTS.forEach { sql ->
                    stmt.execute(sql)
                }

                // Run exact SQL statements from MIGRATION_2_3
                LinkPadDatabase.MIGRATION_2_3_STATEMENTS.forEach { sql ->
                    stmt.execute(sql)
                }

                // Verify migrated v1 row survived intact with proper v3 defaults
                stmt.executeQuery("SELECT * FROM `link_notes` WHERE `id` = 7").use { rs ->
                    assertTrue("Row id=7 must survive migration", rs.next())
                    assertEquals("LINK", rs.getString("entryType"))
                    assertEquals("https://youtu.be/abc12345678", rs.getString("url"))
                    assertEquals("Kotlin Tips", rs.getString("title"))
                    assertEquals("Watch later", rs.getString("note"))
                    assertEquals("YOUTUBE", rs.getString("platform"))
                    assertEquals(1, rs.getInt("isPinned"))
                    assertEquals(0, rs.getInt("isHidden"))
                    assertEquals(0, rs.getInt("isTrashed"))
                    assertEquals(1735200000000L, rs.getLong("createdAt"))
                    assertEquals(1735200000000L, rs.getLong("updatedAt"))
                    assertNull(rs.getString("checklistJson"))
                    assertNull(rs.getString("attachmentPathsJson"))
                }

                // Verify standalone NOTE with NULL url can be inserted in v3
                stmt.execute(
                    """
                    INSERT INTO `link_notes` (`entryType`, `url`, `title`, `note`, `platform`, `isPinned`, `isHidden`, `isTrashed`, `createdAt`, `updatedAt`)
                    VALUES ('NOTE', NULL, 'Scratchpad Note', 'No URL needed', 'WEB', 0, 0, 0, 1735200100000, 1735200100000)
                    """.trimIndent()
                )
                stmt.executeQuery("SELECT COUNT(*) FROM `link_notes`").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(2, rs.getInt(1))
                }
            }
        }
    }
}
