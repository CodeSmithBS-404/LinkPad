package com.example.linkpad

import com.example.linkpad.ai.ExtractedPageData
import com.example.linkpad.ai.LocalContentSummaryEngine
import com.example.linkpad.ai.VideoNoteAiEngine
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.SortMode
import com.example.linkpad.domain.NaturalSortComparator
import com.example.linkpad.domain.dsa.RealWorldSortEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V131AiAndZeroGcDsaTest {

    @Test
    fun zeroAllocNaturalSortHandlesHugeNumbersAndLeadingZeros() {
        val raw = listOf(
            "Episode 100000000000000000000000002",
            "Episode 2",
            "Episode 02",
            "Episode 100000000000000000000000001",
            "Episode 10",
            "alpha 3b",
            "Alpha 3a"
        )
        val sorted = raw.sortedWith(NaturalSortComparator())
        assertEquals(
            listOf(
                "Alpha 3a",
                "alpha 3b",
                "Episode 2",
                "Episode 02",
                "Episode 10",
                "Episode 100000000000000000000000001",
                "Episode 100000000000000000000000002"
            ),
            sorted
        )
    }

    @Test
    fun precomputedSortAndGroupProducesConsistentBuckets() {
        val now = 1_766_700_000_000L
        val items = listOf(
            LinkNoteEntity(id = 1, title = "Pinned Top", createdAt = now - 86_400_000L * 20, isPinned = true),
            LinkNoteEntity(id = 2, title = "Active Doc", createdAt = now - 3_600_000L, openCount = 6, lastOpenedAt = now - 600_000L),
            LinkNoteEntity(id = 3, title = "Older Doc", createdAt = now - 86_400_000L * 15, openCount = 0)
        )
        val result = RealWorldSortEngine.sortAndGroup(items, SortMode.SMART_FRECENCY, groupIntoSections = true, nowMillis = now)
        assertEquals(listOf(1L, 2L, 3L), result.sortedItems.map { it.id })
        assertTrue(result.sections.any { it.title == "Pinned" })
        assertTrue(result.sections.any { it.title == "Most Relevant" })
    }

    @Test
    fun videoNoteAiEngineExtractsTimestampsAndTfIdfTakeaways() {
        val desc = """
            Learn Jetpack Compose performance optimization from scratch.
            Always hoist state cleanly and minimize unnecessary recompositions in lists.
            Use stable keys on LazyColumn items for smooth 120Hz scrolling.

            00:00 Intro & Benchmarks
            02:35 State Hoisting Patterns
            07:10 LazyColumn Optimization Tips
        """.trimIndent()

        val timestamps = VideoNoteAiEngine.extractTimestamps(desc)
        assertEquals(3, timestamps.size)
        assertTrue(timestamps[0].startsWith("00:00"))
        assertTrue(timestamps[1].contains("State Hoisting"))

        val content = ExtractedPageData(
            title = "Jetpack Compose 120Hz Guide",
            author = "Android Developers",
            description = desc,
            timestamps = timestamps
        )
        val markdown = LocalContentSummaryEngine.buildLocalSummary(content)!!
        assertTrue(markdown.contains("• "))
        assertTrue(markdown.contains("Chapters:"))
        assertTrue(markdown.contains("02:35"))
    }
}
