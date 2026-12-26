package com.example.linkpad.domain.dsa

import androidx.compose.runtime.Immutable
import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.Platform
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.model.SortMode
import com.example.linkpad.domain.NaturalSortComparator
import java.util.Calendar
import java.util.PriorityQueue
import kotlin.math.exp
import kotlin.math.ln

@Immutable
data class FeedSection(
    val key: String,
    val title: String,
    val items: List<LinkNoteEntity>
)

@Immutable
data class SortAndGroupResult(
    val sortedItems: List<LinkNoteEntity>,
    val sections: List<FeedSection>
)

/**
 * Zero-GC-friendly sorting & grouping engine:
 *  - Precomputes Frecency scores ONCE in O(n) into a HashMap (never inside Comparator.compare())
 *  - Uses bounded Min-Heap (PriorityQueue) for O(n log k) Top-K selection
 *  - Uses TimSort + zero-allocation NaturalSortComparator with deterministic tie-breaking
 *  - Partitions into real-world section buckets in a single O(n) pass
 */
object RealWorldSortEngine {

    private const val HALF_LIFE_HOURS = 72.0
    private val LN_2 = ln(2.0)
    private const val MS_PER_HOUR = 3_600_000.0
    private const val MS_PER_DAY = 86_400_000L

    fun frecencyScore(
        entity: LinkNoteEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Double {
        val referenceTs = maxOf(entity.lastOpenedAt ?: 0L, entity.updatedAt, entity.createdAt)
        val ageHours = ((nowMillis - referenceTs).coerceAtLeast(0L)) / MS_PER_HOUR
        val recencyDecay = exp(-LN_2 * ageHours / HALF_LIFE_HOURS)
        val frequencyWeight = 1.0 + ln(1.0 + entity.openCount.coerceAtLeast(0).toDouble())
        val pinBoost = if (entity.isPinned) 100.0 else 0.0
        val unreadBoost = if (entity.openCount == 0 && ageHours < 168.0) 0.35 else 0.0
        return pinBoost + (frequencyWeight * recencyDecay) + unreadBoost
    }

    /**
     * Precomputes Frecency scores once in O(n) and performs both sorting & optional grouping.
     */
    fun sortAndGroup(
        items: List<LinkNoteEntity>,
        mode: SortMode,
        groupIntoSections: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): SortAndGroupResult {
        if (items.isEmpty()) return SortAndGroupResult(emptyList(), emptyList())

        val frecencyMap = if (mode == SortMode.SMART_FRECENCY) {
            HashMap<Long, Double>(items.size * 2).apply {
                for (item in items) put(item.id, frecencyScore(item, nowMillis))
            }
        } else {
            emptyMap()
        }

        val sorted = sortWithPrecomputed(items, mode, frecencyMap)
        val sections = if (groupIntoSections) {
            groupWithPrecomputed(sorted, mode, frecencyMap, nowMillis)
        } else {
            emptyList()
        }
        return SortAndGroupResult(sorted, sections)
    }

    fun sort(
        items: List<LinkNoteEntity>,
        mode: SortMode,
        nowMillis: Long = System.currentTimeMillis()
    ): List<LinkNoteEntity> {
        if (items.size <= 1) return items
        val frecencyMap = if (mode == SortMode.SMART_FRECENCY) {
            HashMap<Long, Double>(items.size * 2).apply {
                for (item in items) put(item.id, frecencyScore(item, nowMillis))
            }
        } else {
            emptyMap()
        }
        return sortWithPrecomputed(items, mode, frecencyMap)
    }

    private fun sortWithPrecomputed(
        items: List<LinkNoteEntity>,
        mode: SortMode,
        frecencyMap: Map<Long, Double>
    ): List<LinkNoteEntity> {
        if (items.size <= 1) return items
        return items.sortedWith { a, b ->
            val pinCmp = b.isPinned.compareTo(a.isPinned)
            if (pinCmp != 0) return@sortedWith pinCmp

            val primary = when (mode) {
                SortMode.SMART_FRECENCY -> {
                    val sa = frecencyMap[a.id] ?: 0.0
                    val sb = frecencyMap[b.id] ?: 0.0
                    sb.compareTo(sa)
                }
                SortMode.NEWEST_FIRST -> b.createdAt.compareTo(a.createdAt)
                SortMode.OLDEST_FIRST -> a.createdAt.compareTo(b.createdAt)
                SortMode.TITLE_NATURAL_ASC -> NaturalSortComparator.compareNatural(a.title, b.title)
                SortMode.TITLE_NATURAL_DESC -> NaturalSortComparator.compareNatural(b.title, a.title)
                SortMode.RECENTLY_MODIFIED -> b.updatedAt.compareTo(a.updatedAt)
                SortMode.PLATFORM_GROUPED -> {
                    val groupCmp = platformGroupSortKey(a).compareTo(platformGroupSortKey(b), ignoreCase = true)
                    if (groupCmp != 0) groupCmp else NaturalSortComparator.compareNatural(a.title, b.title)
                }
            }
            if (primary != 0) primary else deterministicTieBreak(a, b)
        }
    }

    fun topKFrecency(
        items: List<LinkNoteEntity>,
        k: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): List<LinkNoteEntity> {
        if (k <= 0 || items.isEmpty()) return emptyList()
        if (k >= items.size) return sort(items, SortMode.SMART_FRECENCY, nowMillis)

        data class Scored(val entity: LinkNoteEntity, val score: Double)

        val minHeap = PriorityQueue<Scored>(k + 1) { a, b ->
            val scoreCmp = a.score.compareTo(b.score)
            if (scoreCmp != 0) scoreCmp
            else {
                val updCmp = a.entity.updatedAt.compareTo(b.entity.updatedAt)
                if (updCmp != 0) updCmp else a.entity.id.compareTo(b.entity.id)
            }
        }

        for (item in items) {
            val scored = Scored(item, frecencyScore(item, nowMillis))
            if (minHeap.size < k) {
                minHeap.offer(scored)
            } else {
                val smallest = minHeap.peek()
                if (smallest != null && scored.score > smallest.score) {
                    minHeap.poll()
                    minHeap.offer(scored)
                }
            }
        }

        return minHeap.sortedWith { a, b ->
            val scoreCmp = b.score.compareTo(a.score)
            if (scoreCmp != 0) scoreCmp else deterministicTieBreak(a.entity, b.entity)
        }.map { it.entity }
    }

    fun <T : Any> quickSelectTopK(
        items: List<T>,
        k: Int,
        descendingComparator: Comparator<T>
    ): List<T> {
        if (k <= 0 || items.isEmpty()) return emptyList()
        if (k >= items.size) return items.sortedWith(descendingComparator)

        val minHeap = PriorityQueue(k + 1, descendingComparator.reversed())
        for (item in items) {
            if (minHeap.size < k) {
                minHeap.offer(item)
            } else {
                val worst = minHeap.peek()
                if (worst != null && descendingComparator.compare(item, worst) < 0) {
                    minHeap.poll()
                    minHeap.offer(item)
                }
            }
        }
        return minHeap.sortedWith(descendingComparator)
    }

    fun groupIntoSections(
        sortedItems: List<LinkNoteEntity>,
        mode: SortMode,
        nowMillis: Long = System.currentTimeMillis()
    ): List<FeedSection> {
        val frecencyMap = if (mode == SortMode.SMART_FRECENCY) {
            HashMap<Long, Double>(sortedItems.size * 2).apply {
                for (item in sortedItems) put(item.id, frecencyScore(item, nowMillis))
            }
        } else {
            emptyMap()
        }
        return groupWithPrecomputed(sortedItems, mode, frecencyMap, nowMillis)
    }

    private fun groupWithPrecomputed(
        sortedItems: List<LinkNoteEntity>,
        mode: SortMode,
        frecencyMap: Map<Long, Double>,
        nowMillis: Long
    ): List<FeedSection> {
        if (sortedItems.isEmpty()) return emptyList()

        val startOfToday = startOfDayMillis(nowMillis)
        val startOfYesterday = startOfToday - MS_PER_DAY
        val startOfWeek = startOfToday - (6L * MS_PER_DAY)
        val startOfMonth = startOfToday - (29L * MS_PER_DAY)

        val buckets = LinkedHashMap<String, MutableList<LinkNoteEntity>>()

        for (item in sortedItems) {
            val label = if (item.isPinned) {
                "Pinned"
            } else {
                when (mode) {
                    SortMode.SMART_FRECENCY -> {
                        val score = frecencyMap[item.id] ?: 0.0
                        val ageHours = ((nowMillis - item.createdAt).coerceAtLeast(0L)) / MS_PER_HOUR
                        when {
                            score >= 1.15 -> "Most Relevant"
                            ageHours <= 72.0 -> "Recently Saved"
                            else -> "Archive"
                        }
                    }
                    SortMode.NEWEST_FIRST, SortMode.OLDEST_FIRST -> dateBucket(
                        item.createdAt, startOfToday, startOfYesterday, startOfWeek, startOfMonth
                    )
                    SortMode.RECENTLY_MODIFIED -> dateBucket(
                        item.updatedAt, startOfToday, startOfYesterday, startOfWeek, startOfMonth
                    )
                    SortMode.TITLE_NATURAL_ASC, SortMode.TITLE_NATURAL_DESC -> {
                        val first = item.title.trim().firstOrNull()?.uppercaseChar()
                        if (first != null && first in 'A'..'Z') first.toString() else "#"
                    }
                    SortMode.PLATFORM_GROUPED -> platformGroupLabel(item)
                }
            }
            buckets.getOrPut(label) { mutableListOf() }.add(item)
        }

        return buckets.entries.map { (title, list) ->
            FeedSection(key = "section_${mode.storageKey}_$title", title = title, items = list)
        }
    }

    private fun dateBucket(
        timestamp: Long,
        startOfToday: Long,
        startOfYesterday: Long,
        startOfWeek: Long,
        startOfMonth: Long
    ): String = when {
        timestamp >= startOfToday -> "Today"
        timestamp >= startOfYesterday -> "Yesterday"
        timestamp >= startOfWeek -> "This Week"
        timestamp >= startOfMonth -> "This Month"
        else -> "Older"
    }

    private fun platformGroupLabel(item: LinkNoteEntity): String = when (EntryType.fromKey(item.entryType)) {
        EntryType.NOTE -> "Notes"
        EntryType.CHECKLIST -> "Checklists"
        EntryType.FILE -> "Files"
        EntryType.LINK -> Platform.fromKey(item.platform).displayName
    }

    private fun platformGroupSortKey(item: LinkNoteEntity): String = when (EntryType.fromKey(item.entryType)) {
        EntryType.LINK -> "0_${Platform.fromKey(item.platform).displayName}"
        EntryType.NOTE -> "1_Notes"
        EntryType.CHECKLIST -> "2_Checklists"
        EntryType.FILE -> "3_Files"
    }

    private fun deterministicTieBreak(a: LinkNoteEntity, b: LinkNoteEntity): Int {
        val updCmp = b.updatedAt.compareTo(a.updatedAt)
        return if (updCmp != 0) updCmp else b.id.compareTo(a.id)
    }

    private fun startOfDayMillis(nowMillis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
