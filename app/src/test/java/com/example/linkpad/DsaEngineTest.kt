package com.example.linkpad

import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.domain.dsa.BacklinkGraphEngine
import com.example.linkpad.domain.dsa.InvertedIndexRecommender
import com.example.linkpad.domain.dsa.RediscoverPriorityQueue
import com.example.linkpad.domain.dsa.SearchTrieAndFuzzyEngine
import com.example.linkpad.domain.dsa.UrlCanonicalizerAndDedup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DsaEngineTest {

    private val sampleCollections = listOf(
        CollectionEntity(id = 1, name = "Watch Later", colorHex = "#EF4444", iconName = "play"),
        CollectionEntity(id = 2, name = "Inspiration", colorHex = "#A855F7", iconName = "sparkle"),
        CollectionEntity(id = 3, name = "Coding", colorHex = "#3B82F6", iconName = "code"),
        CollectionEntity(id = 4, name = "Reads", colorHex = "#10B981", iconName = "book")
    )

    @Test
    fun trieAutocompleteAndFuzzyTypoSearchWork() {
        val items = listOf(
            LinkNoteEntity(id = 1, title = "Kotlin Coroutines Guide", url = "https://kotlinlang.org", platform = "WEB"),
            LinkNoteEntity(id = 2, title = "Instagram Reel Lighting", url = "https://instagram.com/reel/1", platform = "INSTAGRAM"),
            LinkNoteEntity(id = 3, title = "YouTube Compose Talk", url = "https://youtube.com/watch?v=abc", platform = "YOUTUBE")
        )
        val engine = SearchTrieAndFuzzyEngine().apply { rebuild(items) }

        val suggestions = engine.autocomplete("kot")
        assertTrue(suggestions.contains("kotlin"))

        // Typo: "yutube" -> should fuzzy-match YouTube Compose Talk (distance 1)
        val fuzzyYt = engine.search(items, "yutube")
        assertEquals(listOf(3L), fuzzyYt.map { it.id })

        // Typo: "instgram" -> should fuzzy-match Instagram Reel Lighting (distance 1)
        val fuzzyIg = engine.search(items, "instgram")
        assertEquals(listOf(2L), fuzzyIg.map { it.id })
    }

    @Test
    fun canonicalizerStripsTrackingParamsAndDetectsDuplicatesInO1() {
        val a = UrlCanonicalizerAndDedup.canonicalize("https://youtu.be/dQw4w9WgXcQ?si=tracking123&t=42")
        val b = UrlCanonicalizerAndDedup.canonicalize("https://m.youtube.com/shorts/dQw4w9WgXcQ?feature=share")
        assertEquals(a, b)

        val ig1 = UrlCanonicalizerAndDedup.canonicalize("https://www.instagram.com/reel/ABC/?igsh=xyz&utm_source=ig_web")
        val ig2 = UrlCanonicalizerAndDedup.canonicalize("https://instagr.am/reel/ABC")
        assertEquals(ig1, ig2)

        val saved = LinkNoteEntity(
            id = 9,
            title = "Cool Reel",
            url = "https://www.instagram.com/reel/ABC/?igsh=original",
            platform = "INSTAGRAM"
        )
        val index = UrlCanonicalizerAndDedup.DuplicateIndex(listOf(saved))
        assertEquals(9L, index.findDuplicate("https://instagram.com/reel/ABC/")?.id)
        assertNull(index.findDuplicate("https://instagram.com/reel/OTHER/"))
    }

    @Test
    fun invertedIndexAutoSuggestsCollectionAndFindsRelatedSaves() {
        val items = listOf(
            LinkNoteEntity(id = 1, title = "Kotlin Compose Animations", note = "Spring physics guide", platform = "YOUTUBE", url = "https://youtube.com/watch?v=1", collectionId = 3),
            LinkNoteEntity(id = 2, title = "Compose Shared Element Transitions", note = "Android spring animations", platform = "WEB", url = "https://developer.android.com/compose", collectionId = 3),
            LinkNoteEntity(id = 3, title = "Pasta Carbonara Recipe", note = "Italian dinner cooking", platform = "INSTAGRAM", url = "https://instagram.com/reel/2", collectionId = 2)
        )
        val recommender = InvertedIndexRecommender().apply { rebuild(items) }

        val codingPick = recommender.suggestCollection(
            url = "https://github.com/androidx/androidx",
            title = "AndroidX Repo",
            note = "",
            platform = "WEB",
            collections = sampleCollections,
            existingItems = items
        )
        assertEquals("Coding", codingPick?.name)

        val watchPick = recommender.suggestCollection(
            url = "https://www.youtube.com/watch?v=999",
            title = "Documentary",
            note = "",
            platform = "YOUTUBE",
            collections = sampleCollections,
            existingItems = items
        )
        assertEquals("Watch Later", watchPick?.name)

        val related = recommender.findRelated(items[0], items, limit = 3)
        assertEquals(listOf(2L), related.map { it.id })
    }

    @Test
    fun rediscoverPriorityQueueFavorsOlderItems() {
        val now = 1_800_000_000_000L
        val items = listOf(
            LinkNoteEntity(id = 1, title = "Fresh link", url = "https://a.com", updatedAt = now - 60_000L, createdAt = now - 60_000L),
            LinkNoteEntity(id = 2, title = "Old gem", note = "Important reference", url = "https://b.com", updatedAt = now - 10L * 24 * 3600 * 1000, createdAt = now - 10L * 24 * 3600 * 1000),
            LinkNoteEntity(id = 3, title = "Mid link", url = "https://c.com", updatedAt = now - 3600_000L, createdAt = now - 3600_000L)
        )
        val pick = RediscoverPriorityQueue.pickTopCandidate(items, nowMillis = now)
        assertNotNull(pick)
        assertEquals(2L, pick?.id)
        assertNull(RediscoverPriorityQueue.pickTopCandidate(items.take(2), nowMillis = now))
    }

    @Test
    fun backlinkGraphParsesWikiLinksAndComputesInsights() {
        val day = 24L * 60 * 60 * 1000
        val now = 1_750_000_000_000L
        val a = LinkNoteEntity(id = 1, entryType = EntryType.NOTE.storageKey, title = "Compose Guide", note = "See also [[Kotlin Flows]]", platform = "WEB", createdAt = now)
        val b = LinkNoteEntity(id = 2, entryType = EntryType.LINK.storageKey, title = "Kotlin Flows", url = "https://kotlinlang.org/flows", platform = "WEB", createdAt = now - day, updatedAt = now - day)
        val c = LinkNoteEntity(id = 3, entryType = EntryType.LINK.storageKey, title = "Cool Video", url = "https://youtube.com/watch?v=1", platform = "YOUTUBE", createdAt = now - day, updatedAt = now - day)

        val linksForA = BacklinkGraphEngine.computeBacklinksFor(a, listOf(a, b, c))
        assertEquals(listOf(2L), linksForA.outgoing.map { it.id })
        assertTrue(linksForA.incoming.isEmpty())

        val linksForB = BacklinkGraphEngine.computeBacklinksFor(b, listOf(a, b, c))
        assertEquals(listOf(1L), linksForB.incoming.map { it.id })

        val insights = BacklinkGraphEngine.computeInsights(listOf(a, b, c), nowMillis = now)
        assertEquals(3, insights.totalSaves)
        assertEquals(2, insights.linksCount)
        assertEquals(1, insights.notesCount)
        assertEquals(2, insights.activeStreakDays)
        assertEquals(2, insights.unreadBacklogCount)
    }
}
