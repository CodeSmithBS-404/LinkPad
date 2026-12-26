package com.example.linkpad.domain.dsa

import com.example.linkpad.data.local.CollectionEntity
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.UrlExtractor

class InvertedIndexRecommender {

    private val invertedIndex = HashMap<String, MutableSet<Long>>()
    private val itemTokens = HashMap<Long, Set<String>>()
    private val itemsById = HashMap<Long, LinkNoteEntity>()

    fun rebuild(items: List<LinkNoteEntity>) {
        invertedIndex.clear()
        itemTokens.clear()
        itemsById.clear()

        for (item in items) {
            itemsById[item.id] = item
            val tokens = extractKeywords(item.url, item.title, item.note, item.platform)
            itemTokens[item.id] = tokens
            for (token in tokens) {
                invertedIndex.getOrPut(token) { HashSet() }.add(item.id)
            }
        }
    }

    /**
     * Finds top related saved items using inverted-index candidate retrieval + Jaccard similarity.
     */
    fun findRelated(
        target: LinkNoteEntity,
        allItems: List<LinkNoteEntity>,
        limit: Int = 4
    ): List<LinkNoteEntity> {
        if (itemsById.isEmpty() || itemsById.size != allItems.size) {
            rebuild(allItems)
        }

        val targetTokens = itemTokens[target.id]
            ?: extractKeywords(target.url, target.title, target.note, target.platform)
        if (targetTokens.isEmpty()) return emptyList()

        val candidates = HashSet<Long>()
        for (token in targetTokens) {
            invertedIndex[token]?.let { candidates.addAll(it) }
        }
        candidates.remove(target.id)

        val scored = mutableListOf<Pair<LinkNoteEntity, Double>>()
        for (candidateId in candidates) {
            val candidate = itemsById[candidateId] ?: continue
            val otherTokens = itemTokens[candidateId] ?: continue
            val intersection = targetTokens.intersect(otherTokens).size.toDouble()
            val union = targetTokens.union(otherTokens).size.toDouble().coerceAtLeast(1.0)
            var similarity = intersection / union
            if (candidate.platform.equals(target.platform, ignoreCase = true) && target.platform != "WEB") {
                similarity += 0.08
            }
            if (similarity > 0.06) {
                scored.add(candidate to similarity)
            }
        }

        return scored
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    /**
     * Smart Collection auto-suggest based on domain heuristics + inverted index neighbor vote.
     */
    fun suggestCollection(
        url: String?,
        title: String,
        note: String,
        platform: String,
        collections: List<CollectionEntity>,
        existingItems: List<LinkNoteEntity> = emptyList()
    ): CollectionEntity? {
        if (collections.isEmpty()) return null
        val byName = collections.associateBy { it.name.lowercase() }
        val host = url?.let { UrlExtractor.extractHost(it) }.orEmpty().lowercase()
        val combinedText = "$title $note $host".lowercase()

        // High-confidence domain & keyword heuristics
        val heuristicTarget = when {
            CODING_DOMAINS.any { host == it || host.endsWith(".$it") } ||
                CODING_KEYWORDS.any { combinedText.contains(it) } -> "coding"
            WATCH_PLATFORMS.contains(platform.uppercase()) ||
                host.contains("vimeo.com") || host.contains("tiktok.com") -> "watch later"
            INSPIRATION_DOMAINS.any { host == it || host.endsWith(".$it") } ||
                platform.equals("INSTAGRAM", ignoreCase = true) -> "inspiration"
            READS_DOMAINS.any { host == it || host.endsWith(".$it") } ||
                platform.equals("REDDIT", ignoreCase = true) -> "reads"
            else -> null
        }
        if (heuristicTarget != null && heuristicTarget in byName) {
            return byName[heuristicTarget]
        }

        // Fallback: majority collection vote among similar indexed items
        if (existingItems.isNotEmpty()) {
            if (itemsById.isEmpty()) rebuild(existingItems)
            val queryTokens = extractKeywords(url, title, note, platform)
            val votes = HashMap<Long, Int>()
            for (token in queryTokens) {
                val ids = invertedIndex[token] ?: continue
                for (id in ids) {
                    val colId = itemsById[id]?.collectionId ?: continue
                    votes[colId] = (votes[colId] ?: 0) + 1
                }
            }
            val topColId = votes.maxByOrNull { it.value }?.key
            if (topColId != null) {
                return collections.firstOrNull { it.id == topColId }
            }
        }
        return null
    }

    companion object {
        private val STOP_WORDS = setOf(
            "the", "and", "for", "with", "that", "this", "from", "are", "was", "were",
            "have", "has", "had", "not", "but", "what", "all", "can", "when", "your",
            "how", "you", "our", "out", "about", "into", "more", "https", "http", "www", "com"
        )

        private val CODING_DOMAINS = setOf(
            "github.com", "stackoverflow.com", "leetcode.com", "developer.android.com",
            "kotlinlang.org", "developer.mozilla.org", "gist.github.com", "gitlab.com"
        )
        private val CODING_KEYWORDS = listOf("kotlin", "compose", "android", "algorithm", "programming", "tutorial", "api")
        private val WATCH_PLATFORMS = setOf("YOUTUBE", "TWITCH")
        private val INSPIRATION_DOMAINS = setOf("dribbble.com", "behance.net", "figma.com", "pinterest.com", "awwwards.com")
        private val READS_DOMAINS = setOf("medium.com", "substack.com", "wikipedia.org", "dev.to", "news.ycombinator.com")

        fun extractKeywords(url: String?, title: String, note: String, platform: String): Set<String> {
            val hostPart = url?.let { UrlExtractor.extractHost(it) }?.replace('.', ' ').orEmpty()
            val raw = "$title $note $hostPart $platform".lowercase()
            return Regex("[\\p{L}\\p{N}]{3,}")
                .findAll(raw)
                .map { it.value }
                .filter { it !in STOP_WORDS }
                .toSet()
        }
    }
}
