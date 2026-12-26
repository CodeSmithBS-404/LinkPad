package com.example.linkpad.domain

import com.example.linkpad.data.local.LinkNoteEntity
import com.example.linkpad.data.model.EntryType
import com.example.linkpad.data.model.SortMode
import com.example.linkpad.domain.dsa.RealWorldSortEngine

import java.util.Locale

/**
 * Zero-allocation natural alphanumeric comparator.
 * Scans character-by-character without Regex splits, substring creation, or BigInteger allocations.
 * Handles arbitrarily large numbers by skipping leading zeros, comparing significant digit-run lengths,
 * then comparing digits lexicographically in O(L) time and O(1) extra space.
 */
class NaturalSortComparator(
    @Suppress("unused") locale: Locale = Locale.getDefault()
) : Comparator<String> {

    override fun compare(a: String, b: String): Int = compareNatural(a, b)

    companion object {

        fun compareNatural(a: String, b: String): Int {
            val lenA = a.length
            val lenB = b.length
            var ia = 0
            var ib = 0

            while (ia < lenA && ib < lenB) {
                val ca = a[ia]
                val cb = b[ib]
                val aDigit = isAsciiDigit(ca)
                val bDigit = isAsciiDigit(cb)

                if (aDigit && bDigit) {
                    // Skip leading zeros in both numeric runs
                    var za = ia
                    while (za < lenA && a[za] == '0') za++
                    var zb = ib
                    while (zb < lenB && b[zb] == '0') zb++

                    // Find end of numeric runs
                    var endA = za
                    while (endA < lenA && isAsciiDigit(a[endA])) endA++
                    var endB = zb
                    while (endB < lenB && isAsciiDigit(b[endB])) endB++

                    val sigLenA = endA - za
                    val sigLenB = endB - zb
                    if (sigLenA != sigLenB) {
                        return if (sigLenA < sigLenB) -1 else 1
                    }

                    // Same significant length: compare digit-by-digit
                    var pa = za
                    var pb = zb
                    while (pa < endA) {
                        val diff = a[pa] - b[pb]
                        if (diff != 0) return diff
                        pa++
                        pb++
                    }

                    // Identical numeric value: tie-break by total run length (e.g., "02" vs "2")
                    val runLenA = endA - ia
                    val runLenB = endB - ib
                    if (runLenA != runLenB) {
                        return if (runLenA < runLenB) -1 else 1
                    }

                    ia = endA
                    ib = endB
                } else if (aDigit != bDigit) {
                    // Digits naturally sort before letters
                    return if (aDigit) -1 else 1
                } else {
                    val la = ca.lowercaseChar()
                    val lb = cb.lowercaseChar()
                    if (la != lb) return la.compareTo(lb)
                    ia++
                    ib++
                }
            }

            if (lenA != lenB) return lenA - lenB
            return a.compareTo(b, ignoreCase = false)
        }

        private fun isAsciiDigit(ch: Char): Boolean = ch in '0'..'9'

        fun sortEntities(
            items: List<LinkNoteEntity>,
            mode: SortMode,
            @Suppress("unused") locale: Locale = Locale.getDefault()
        ): List<LinkNoteEntity> = RealWorldSortEngine.sort(items, mode)

        @Suppress("unused")
        private fun groupKey(entity: LinkNoteEntity): String = when (EntryType.fromKey(entity.entryType)) {
            EntryType.LINK -> "0_${entity.platform.uppercase()}"
            EntryType.NOTE -> "1_NOTE"
            EntryType.CHECKLIST -> "2_CHECKLIST"
            EntryType.FILE -> "3_FILE"
        }
    }
}
