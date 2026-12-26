package com.example.linkpad.domain.dsa

import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.metadata.UrlExtractor
import com.example.linkpad.data.model.EntryType
import java.util.Calendar

data class BacklinkInfo(
    val outgoing: List<LinkNoteEntity> = emptyList(),
    val incoming: List<LinkNoteEntity> = emptyList()
)

data class VaultInsights(
    val totalSaves: Int = 0,
    val linksCount: Int = 0,
    val notesCount: Int = 0,
    val checklistsCount: Int = 0,
    val filesCount: Int = 0,
    val unreadBacklogCount: Int = 0,
    val activeStreakDays: Int = 0,
    val platformDistribution: List<Pair<String, Int>> = emptyList(),
    val topDomains: List<Pair<String, Int>> = emptyList()
)

object BacklinkGraphEngine {

    private val WIKI_LINK_REGEX = Regex("""\[\[([^\]]+)]]""")

    fun parseWikiTitles(noteText: String): List<String> =
        WIKI_LINK_REGEX.findAll(noteText)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()

    /**
     * Builds bidirectional adjacency lists from [[Title]] references inside notes.
     */
    fun computeBacklinksFor(
        target: LinkNoteEntity,
        allItems: List<LinkNoteEntity>
    ): BacklinkInfo {
        val byLowerTitle = allItems.associateBy { it.title.trim().lowercase() }
        val outgoingAdj = HashMap<Long, MutableList<LinkNoteEntity>>()
        val incomingAdj = HashMap<Long, MutableList<LinkNoteEntity>>()

        for (item in allItems) {
            val refs = parseWikiTitles(item.note)
            for (ref in refs) {
                val dest = byLowerTitle[ref.lowercase()] ?: continue
                if (dest.id == item.id) continue
                outgoingAdj.getOrPut(item.id) { mutableListOf() }.add(dest)
                incomingAdj.getOrPut(dest.id) { mutableListOf() }.add(item)
            }
        }

        return BacklinkInfo(
            outgoing = outgoingAdj[target.id].orEmpty().distinctBy { it.id },
            incoming = incomingAdj[target.id].orEmpty().distinctBy { it.id }
        )
    }

    fun computeInsights(
        items: List<LinkNoteEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): VaultInsights {
        if (items.isEmpty()) return VaultInsights()

        val platformCounts = HashMap<String, Int>()
        val domainCounts = HashMap<String, Int>()
        val dayBuckets = HashSet<Long>()
        var links = 0
        var notes = 0
        var checklists = 0
        var files = 0
        var unreadBacklog = 0

        for (item in items) {
            val type = EntryType.fromKey(item.entryType)
            when (type) {
                EntryType.LINK -> {
                    links++
                    platformCounts[item.platform.uppercase()] = (platformCounts[item.platform.uppercase()] ?: 0) + 1
                    item.url?.let { UrlExtractor.extractHost(it) }?.let { host ->
                        domainCounts[host] = (domainCounts[host] ?: 0) + 1
                    }
                    if (item.note.isBlank() && item.updatedAt == item.createdAt) {
                        unreadBacklog++
                    }
                }
                EntryType.NOTE -> notes++
                EntryType.CHECKLIST -> checklists++
                EntryType.FILE -> files++
            }
            dayBuckets.add(dayIndex(item.createdAt))
        }

        val today = dayIndex(nowMillis)
        var streak = 0
        var cursor = if (today in dayBuckets) today else today - 1
        while (cursor in dayBuckets) {
            streak++
            cursor--
        }

        return VaultInsights(
            totalSaves = items.size,
            linksCount = links,
            notesCount = notes,
            checklistsCount = checklists,
            filesCount = files,
            unreadBacklogCount = unreadBacklog,
            activeStreakDays = streak,
            platformDistribution = platformCounts.entries
                .sortedByDescending { it.value }
                .map { it.key to it.value },
            topDomains = domainCounts.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { it.key to it.value }
        )
    }

    private fun dayIndex(epochMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis / (24L * 60L * 60L * 1000L)
    }
}
