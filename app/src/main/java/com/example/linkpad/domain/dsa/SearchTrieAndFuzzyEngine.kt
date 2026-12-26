package com.example.linkpad.domain.dsa

import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.UrlExtractor
import kotlin.math.min

class SearchTrieAndFuzzyEngine {

    private class TrieNode {
        val children = HashMap<Char, TrieNode>()
        var isEnd = false
        var frequency = 0
        var displayTerm: String? = null
    }

    private val root = TrieNode()
    private val indexedTokens = mutableMapOf<String, Int>()

    fun rebuild(items: List<LinkNoteEntity>) {
        root.children.clear()
        root.isEnd = false
        root.frequency = 0
        root.displayTerm = null
        indexedTokens.clear()

        for (item in items) {
            val terms = buildList {
                addAll(tokenize(item.title))
                addAll(tokenize(item.platform))
                item.url?.let { UrlExtractor.extractHost(it) }?.let { host ->
                    add(host)
                    addAll(host.split('.').filter { it.length >= 2 && it !in COMMON_TLDS })
                }
                addAll(tokenize(item.note).take(12))
            }
            for (raw in terms) {
                val clean = raw.lowercase()
                if (clean.length < 2) continue
                insert(clean, raw)
                indexedTokens[clean] = (indexedTokens[clean] ?: 0) + 1
            }
        }
    }

    private fun insert(lowerTerm: String, display: String) {
        var node = root
        for (ch in lowerTerm) {
            node = node.children.getOrPut(ch) { TrieNode() }
        }
        node.isEnd = true
        node.frequency++
        if (node.displayTerm == null) {
            node.displayTerm = display.lowercase()
        }
    }

    /**
     * O(L + k) prefix autocomplete returning highest-frequency suggestions.
     */
    fun autocomplete(prefix: String, limit: Int = 5): List<String> {
        val clean = prefix.trim().lowercase().substringAfterLast(' ')
        if (clean.length < 2) return emptyList()

        var node = root
        for (ch in clean) {
            node = node.children[ch] ?: return emptyList()
        }

        val matches = mutableListOf<Pair<String, Int>>()
        collect(node, matches, maxCollect = 64)
        return matches
            .filter { it.first != clean }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.length })
            .take(limit)
            .map { it.first }
    }

    private fun collect(node: TrieNode, out: MutableList<Pair<String, Int>>, maxCollect: Int) {
        if (out.size >= maxCollect) return
        if (node.isEnd) {
            node.displayTerm?.let { out.add(it to node.frequency) }
        }
        for (child in node.children.values) {
            collect(child, out, maxCollect)
            if (out.size >= maxCollect) return
        }
    }

    /**
     * Ranked search combining exact substring matching and bounded Damerau-Levenshtein fallback (distance <= 2).
     */
    fun search(items: List<LinkNoteEntity>, rawQuery: String): List<LinkNoteEntity> {
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty()) return items

        val exactScored = mutableListOf<Pair<LinkNoteEntity, Int>>()
        for (item in items) {
            val score = exactMatchScore(item, query)
            if (score > 0) exactScored.add(item to score)
        }

        if (exactScored.size >= 3) {
            return exactScored.sortedByDescending { it.second }.map { it.first }
        }

        // Fallback to bounded Damerau-Levenshtein fuzzy match when exact results are scarce
        val matchedIds = exactScored.map { it.first.id }.toMutableSet()
        val fuzzyScored = mutableListOf<Pair<LinkNoteEntity, Int>>()
        val queryTokens = tokenize(query)

        if (queryTokens.isNotEmpty()) {
            for (item in items) {
                if (item.id in matchedIds) continue
                val candidateTokens = (tokenize(item.title) +
                    tokenize(item.platform) +
                    tokenize(item.note).take(16) +
                    listOfNotNull(item.url?.let { UrlExtractor.extractHost(it) }))
                    .map { it.lowercase() }
                    .distinct()

                var bestBonus = 0
                for (qToken in queryTokens) {
                    val threshold = if (qToken.length <= 4) 1 else 2
                    var tokenBest = Int.MAX_VALUE
                    for (cToken in candidateTokens) {
                        val dist = damerauLevenshtein(qToken, cToken, threshold)
                        if (dist < tokenBest) tokenBest = dist
                        if (tokenBest == 0) break
                    }
                    if (tokenBest <= threshold) {
                        bestBonus += (threshold + 1 - tokenBest) * 15
                    }
                }
                if (bestBonus > 0) {
                    fuzzyScored.add(item to bestBonus)
                }
            }
        }

        return (exactScored.sortedByDescending { it.second } + fuzzyScored.sortedByDescending { it.second })
            .map { it.first }
    }

    private fun exactMatchScore(item: LinkNoteEntity, query: String): Int {
        var score = 0
        val title = item.title.lowercase()
        val note = item.note.lowercase()
        val url = item.url.orEmpty().lowercase()
        val platform = item.platform.lowercase()

        if (title == query) score += 120
        else if (title.startsWith(query)) score += 90
        else if (title.contains(query)) score += 60

        if (platform.contains(query)) score += 50
        if (url.contains(query)) score += 40
        if (note.contains(query)) score += 30
        if (item.aiNotes.orEmpty().lowercase().contains(query)) score += 28
        if (item.checklistJson.orEmpty().lowercase().contains(query)) score += 25
        if (item.attachmentPathsJson.orEmpty().lowercase().contains(query)) score += 20
        return score
    }

    companion object {
        private val TOKEN_REGEX = Regex("[\\p{L}\\p{N}]+")
        private val COMMON_TLDS = setOf("com", "org", "net", "io", "co", "www", "http", "https", "gg", "tv", "be", "me")

        fun tokenize(text: String): List<String> =
            TOKEN_REGEX.findAll(text).map { it.value }.toList()

        /**
         * Bounded Damerau-Levenshtein distance with early exit when > maxDistance.
         */
        fun damerauLevenshtein(a: String, b: String, maxDistance: Int = 2): Int {
            val lenA = a.length
            val lenB = b.length
            if (kotlin.math.abs(lenA - lenB) > maxDistance) return maxDistance + 1
            if (a == b) return 0
            if (lenA == 0) return lenB
            if (lenB == 0) return lenA

            val dp = Array(lenA + 1) { IntArray(lenB + 1) }
            for (i in 0..lenA) dp[i][0] = i
            for (j in 0..lenB) dp[0][j] = j

            for (i in 1..lenA) {
                var rowMin = Int.MAX_VALUE
                for (j in 1..lenB) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    var value = min(
                        min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost
                    )
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                        value = min(value, dp[i - 2][j - 2] + 1)
                    }
                    dp[i][j] = value
                    if (value < rowMin) rowMin = value
                }
                if (rowMin > maxDistance) return maxDistance + 1
            }
            return dp[lenA][lenB]
        }
    }
}
