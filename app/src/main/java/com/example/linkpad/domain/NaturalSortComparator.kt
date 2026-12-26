package com.example.linkpad.domain

import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.model.SortMode
import java.math.BigInteger
import java.text.Collator
import java.util.Locale

class NaturalSortComparator(
    locale: Locale = Locale.getDefault()
) : Comparator<String> {

    private val collator: Collator = Collator.getInstance(locale).apply {
        strength = Collator.SECONDARY
    }

    override fun compare(a: String, b: String): Int {
        var ia = 0
        var ib = 0
        val lenA = a.length
        val lenB = b.length

        while (ia < lenA && ib < lenB) {
            val aIsDigit = a[ia].isAsciiDigit()
            val bIsDigit = b[ib].isAsciiDigit()

            if (aIsDigit && bIsDigit) {
                val endA = findRunEnd(a, ia, isDigit = true)
                val endB = findRunEnd(b, ib, isDigit = true)
                val numA = BigInteger(a.substring(ia, endA))
                val numB = BigInteger(b.substring(ib, endB))
                val numCmp = numA.compareTo(numB)
                if (numCmp != 0) return numCmp

                // Tie-break identical numeric values cleanly (e.g., "02" vs "2")
                val lenCmp = (endA - ia).compareTo(endB - ib)
                if (lenCmp != 0) return lenCmp

                ia = endA
                ib = endB
            } else if (!aIsDigit && !bIsDigit) {
                val endA = findRunEnd(a, ia, isDigit = false)
                val endB = findRunEnd(b, ib, isDigit = false)
                val textA = a.substring(ia, endA)
                val textB = b.substring(ib, endB)
                val textCmp = collator.compare(textA, textB)
                if (textCmp != 0) return textCmp
                ia = endA
                ib = endB
            } else {
                // Digits naturally sort before letters
                return if (aIsDigit) -1 else 1
            }
        }

        val lengthCmp = lenA.compareTo(lenB)
        if (lengthCmp != 0) return lengthCmp
        return a.compareTo(b, ignoreCase = false)
    }

    private fun findRunEnd(s: String, start: Int, isDigit: Boolean): Int {
        var i = start
        while (i < s.length && s[i].isAsciiDigit() == isDigit) {
            i++
        }
        return i
    }

    private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

    companion object {
        fun sortEntities(
            items: List<LinkNoteEntity>,
            mode: SortMode,
            locale: Locale = Locale.getDefault()
        ): List<LinkNoteEntity> {
            val natural = NaturalSortComparator(locale)
            val baseComparator: Comparator<LinkNoteEntity> = when (mode) {
                SortMode.NEWEST_FIRST -> compareByDescending<LinkNoteEntity> { it.createdAt }
                    .thenComparator { a, b -> natural.compare(a.title, b.title) }
                SortMode.OLDEST_FIRST -> compareBy<LinkNoteEntity> { it.createdAt }
                    .thenComparator { a, b -> natural.compare(a.title, b.title) }
                SortMode.TITLE_NATURAL_ASC -> Comparator { a, b ->
                    natural.compare(a.title, b.title)
                }
                SortMode.TITLE_NATURAL_DESC -> Comparator { a, b ->
                    natural.compare(b.title, a.title)
                }
                SortMode.RECENTLY_MODIFIED -> compareByDescending<LinkNoteEntity> { it.updatedAt }
                    .thenByDescending { it.createdAt }
                SortMode.PLATFORM_GROUPED -> compareBy<LinkNoteEntity> { groupKey(it) }
                    .thenComparator { a, b -> natural.compare(a.title, b.title) }
            }

            // Pinned items always appear first
            return items.sortedWith(
                compareByDescending<LinkNoteEntity> { it.isPinned }.then(baseComparator)
            )
        }

        private fun groupKey(entity: LinkNoteEntity): String {
            return when (EntryType.fromKey(entity.entryType)) {
                EntryType.LINK -> "0_${entity.platform.uppercase()}"
                EntryType.NOTE -> "1_NOTE"
                EntryType.CHECKLIST -> "2_CHECKLIST"
                EntryType.FILE -> "3_FILE"
            }
        }
    }
}
