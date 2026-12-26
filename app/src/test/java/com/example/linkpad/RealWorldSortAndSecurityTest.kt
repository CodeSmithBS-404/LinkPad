package com.example.linkpad

import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.SortMode
import com.example.linkpad.data.preferences.AppearanceConfig
import com.example.linkpad.data.preferences.WorkspaceMode
import com.example.linkpad.data.security.PinHasher
import com.example.linkpad.domain.dsa.RealWorldSortEngine
import com.example.linkpad.ui.components.SafeUrlGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RealWorldSortAndSecurityTest {

    private val now = 1_766_700_000_000L
    private val hour = 3_600_000L
    private val day = 24L * hour

    @Test
    fun frecencyRewardsPinnedFrequentAndRecentItems() {
        val pinned = LinkNoteEntity(id = 1, title = "Pinned Old", createdAt = now - 30 * day, updatedAt = now - 30 * day, isPinned = true)
        val frequentRecent = LinkNoteEntity(id = 2, title = "Frequent", createdAt = now - 12 * hour, updatedAt = now - 12 * hour, openCount = 8, lastOpenedAt = now - 2 * hour)
        val stale = LinkNoteEntity(id = 3, title = "Stale", createdAt = now - 20 * day, updatedAt = now - 20 * day, openCount = 1, lastOpenedAt = now - 20 * day)

        val sorted = RealWorldSortEngine.sort(listOf(stale, frequentRecent, pinned), SortMode.SMART_FRECENCY, now)
        assertEquals(listOf(1L, 2L, 3L), sorted.map { it.id })

        val top2 = RealWorldSortEngine.topKFrecency(listOf(stale, frequentRecent, pinned), k = 2, nowMillis = now)
        assertEquals(listOf(1L, 2L), top2.map { it.id })
    }

    @Test
    fun naturalOrderAndDeterministicTieBreakWork() {
        val items = listOf(
            LinkNoteEntity(id = 10, title = "Note 10", createdAt = now, updatedAt = now),
            LinkNoteEntity(id = 2, title = "Note 2", createdAt = now, updatedAt = now),
            LinkNoteEntity(id = 3, title = "Part 1b", createdAt = now, updatedAt = now),
            LinkNoteEntity(id = 4, title = "Part 1a", createdAt = now, updatedAt = now),
            LinkNoteEntity(id = 5, title = "Note 2", createdAt = now, updatedAt = now + 5_000L)
        )
        val sorted = RealWorldSortEngine.sort(items, SortMode.TITLE_NATURAL_ASC, now)
        // Newer Note 2 (id=5) must deterministically beat older Note 2 (id=2)
        assertEquals(listOf("Note 2", "Note 2", "Note 10", "Part 1a", "Part 1b"), sorted.map { it.title })
        assertEquals(5L, sorted[0].id)
        assertEquals(2L, sorted[1].id)
    }

    @Test
    fun sectionBucketingPartitionsDateAlphaAndPlatform() {
        val items = listOf(
            LinkNoteEntity(id = 1, title = "Pinned Item", createdAt = now - 40 * day, isPinned = true, platform = "YOUTUBE"),
            LinkNoteEntity(id = 2, title = "Alpha", createdAt = now - hour, platform = "YOUTUBE"),
            LinkNoteEntity(id = 3, title = "Beta", createdAt = now - day - hour, entryType = "NOTE"),
            LinkNoteEntity(id = 4, title = "99 Bottles", createdAt = now - 10 * day, platform = "DISCORD")
        )

        val byDate = RealWorldSortEngine.groupIntoSections(
            RealWorldSortEngine.sort(items, SortMode.NEWEST_FIRST, now),
            SortMode.NEWEST_FIRST,
            now
        )
        assertTrue(byDate.any { it.title == "Pinned" })
        assertTrue(byDate.any { it.title == "Today" })
        assertTrue(byDate.any { it.title == "Yesterday" })

        val byAlpha = RealWorldSortEngine.groupIntoSections(
            RealWorldSortEngine.sort(items, SortMode.TITLE_NATURAL_ASC, now),
            SortMode.TITLE_NATURAL_ASC,
            now
        )
        assertEquals(listOf("Pinned", "#", "A", "B"), byAlpha.map { it.title })

        val byPlatform = RealWorldSortEngine.groupIntoSections(
            RealWorldSortEngine.sort(items, SortMode.PLATFORM_GROUPED, now),
            SortMode.PLATFORM_GROUPED,
            now
        )
        assertTrue(byPlatform.map { it.title }.containsAll(listOf("Pinned", "YouTube", "Notes", "Discord")))
    }

    @Test
    fun pbkdf2PinHashingLegacyCompatibilityAndLockoutWork() {
        val salt = PinHasher.generateSaltHex()
        val pbkdf2Hash = PinHasher.hashPin("4829", salt)
        assertTrue(pbkdf2Hash.startsWith(PinHasher.PBKDF2_PREFIX))
        assertFalse(PinHasher.isLegacyHash(pbkdf2Hash))
        assertTrue(PinHasher.verifyPin("4829", salt, pbkdf2Hash))
        assertFalse(PinHasher.verifyPin("0000", salt, pbkdf2Hash))

        // Legacy SHA-256 verification remains backward-compatible
        val legacyHash = PinHasher.hashPinLegacySha256("1234", salt)
        assertTrue(PinHasher.isLegacyHash(legacyHash))
        assertTrue(PinHasher.verifyPin("1234", salt, legacyHash))
        assertFalse(PinHasher.verifyPin("4321", salt, legacyHash))

        // Lockout helper
        assertEquals(15_000L, PinHasher.computeLockoutRemainingMs(now + 15_000L, now))
        assertEquals(0L, PinHasher.computeLockoutRemainingMs(now - 5_000L, now))
    }

    @Test
    fun safeUrlGuardFlagsNonHttpsSchemes() {
        assertFalse(SafeUrlGuard.needsWarning("https://youtube.com/watch?v=abc"))
        assertTrue(SafeUrlGuard.needsWarning("http://example.com"))
        assertTrue(SafeUrlGuard.needsWarning("javascript:alert(1)"))
        assertTrue(SafeUrlGuard.needsWarning("intent://evil/#Intent;end"))
    }

    @Test
    fun workspaceModeDefaultsAndFallbacksWork() {
        assertEquals(WorkspaceMode.UNIFIED, AppearanceConfig().workspaceMode)
        assertEquals(WorkspaceMode.SIDE_BY_SIDE, WorkspaceMode.fromKey("SIDE_BY_SIDE"))
        assertEquals(WorkspaceMode.DUAL_TABS, WorkspaceMode.fromKey("DUAL_TABS"))
        assertEquals(WorkspaceMode.UNIFIED, WorkspaceMode.fromKey("invalid"))
    }
}
