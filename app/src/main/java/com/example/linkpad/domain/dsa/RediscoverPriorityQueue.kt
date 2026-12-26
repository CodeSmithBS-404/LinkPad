package com.example.linkpad.domain.dsa

import com.example.linkpad.data.local.LinkNoteEntity
import java.util.PriorityQueue
import kotlin.math.ln

object RediscoverPriorityQueue {

    data class ScoredCandidate(
        val entity: LinkNoteEntity,
        val score: Double
    )

    /**
     * Uses a binary max-heap (PriorityQueue) with a time-decay heuristic to pick
     * the best older saved item worth revisiting. Returns null when fewer than 3 items exist.
     */
    fun pickTopCandidate(
        items: List<LinkNoteEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        minItemsThreshold: Int = 3,
        dismissedIds: Set<Long> = emptySet()
    ): LinkNoteEntity? {
        if (items.size < minItemsThreshold) return null

        val maxHeap = PriorityQueue<ScoredCandidate>(compareByDescending { it.score })
        for (item in items) {
            if (item.isHidden || item.isTrashed || item.id in dismissedIds) continue
            val ageHours = ((nowMillis - item.updatedAt).coerceAtLeast(0L)) / (1000.0 * 60.0 * 60.0)
            // Favor older, un-pinned, un-reminded items with rich notes
            var score = ln(1.0 + ageHours) * 2.4
            if (!item.isPinned) score += 1.2
            if (item.note.isNotBlank()) score += 1.0
            if (item.reminderAt == null) score += 0.6
            if (!item.url.isNullOrBlank()) score += 0.5
            maxHeap.offer(ScoredCandidate(item, score))
        }
        return maxHeap.poll()?.entity
    }
}
