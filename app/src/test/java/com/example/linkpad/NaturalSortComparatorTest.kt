package com.example.linkpad

import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.model.SortMode
import com.example.linkpad.domain.NaturalSortComparator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class NaturalSortComparatorTest {

    @Test
    fun sortsMixedAlphanumericStringsNaturally() {
        val input = listOf("Item 10", "Item 2", "Item 1", "item 20", "Item 3a", "Item 3b")
        val sorted = input.sortedWith(NaturalSortComparator(Locale.US))
        assertEquals(
            listOf("Item 1", "Item 2", "Item 3a", "Item 3b", "Item 10", "item 20"),
            sorted
        )
    }

    @Test
    fun handlesLeadingZerosAndHugeIntegers() {
        val input = listOf(
            "Episode 12",
            "Episode 2",
            "Episode 02",
            "Episode 1",
            "Build 999999999999999999999999",
            "Build 1000000000000000000000000"
        )
        val sorted = input.sortedWith(NaturalSortComparator(Locale.US))
        assertEquals(
            listOf(
                "Build 999999999999999999999999",
                "Build 1000000000000000000000000",
                "Episode 1",
                "Episode 2",
                "Episode 02",
                "Episode 12"
            ),
            sorted
        )
    }

    @Test
    fun pinnedItemsAlwaysAppearFirstInEverySortMode() {
        val items = listOf(
            LinkNoteEntity(id = 1, title = "Note 10", platform = "WEB", createdAt = 300, updatedAt = 300, isPinned = false),
            LinkNoteEntity(id = 2, title = "Note 2", platform = "YOUTUBE", createdAt = 200, updatedAt = 500, isPinned = false),
            LinkNoteEntity(id = 3, title = "Zebra", platform = "INSTAGRAM", createdAt = 100, updatedAt = 100, isPinned = true)
        )

        val asc = NaturalSortComparator.sortEntities(items, SortMode.TITLE_NATURAL_ASC, Locale.US)
        assertEquals(listOf(3L, 2L, 1L), asc.map { it.id })

        val desc = NaturalSortComparator.sortEntities(items, SortMode.TITLE_NATURAL_DESC, Locale.US)
        assertEquals(listOf(3L, 1L, 2L), desc.map { it.id })

        val newest = NaturalSortComparator.sortEntities(items, SortMode.NEWEST_FIRST, Locale.US)
        assertEquals(listOf(3L, 1L, 2L), newest.map { it.id })

        val modified = NaturalSortComparator.sortEntities(items, SortMode.RECENTLY_MODIFIED, Locale.US)
        assertEquals(listOf(3L, 2L, 1L), modified.map { it.id })
    }

    @Test
    fun platformGroupedSortsGroupsThenNaturalOrder() {
        val items = listOf(
            LinkNoteEntity(id = 1, entryType = EntryType.NOTE.storageKey, title = "Note 10", platform = "WEB"),
            LinkNoteEntity(id = 2, entryType = EntryType.NOTE.storageKey, title = "Note 2", platform = "WEB"),
            LinkNoteEntity(id = 3, entryType = EntryType.LINK.storageKey, title = "Video 10", platform = "YOUTUBE"),
            LinkNoteEntity(id = 4, entryType = EntryType.LINK.storageKey, title = "Video 2", platform = "YOUTUBE")
        )
        val sorted = NaturalSortComparator.sortEntities(items, SortMode.PLATFORM_GROUPED, Locale.US)
        assertEquals(listOf(4L, 3L, 2L, 1L), sorted.map { it.id })
    }
}
