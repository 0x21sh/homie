package com.m57.hermescontrol.ui.chat.markdown

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class MarkdownTableSortTest {
    @Test
    fun stableMixedGroupsAndEmptyEdges() {
        // #176 Empty leading cells must not shift the other columns.
        val table = parseBlocks("| A | B |\n|---|---|\n||x|\n|2||").single() as MdBlock.Table
        assertEquals(listOf(listOf("", "x"), listOf("2", "")), table.rows)
        val rows =
            listOf("", "10", "2", "002", "2.00", "12/31/2024", "2025-01-01", "abc").map { listOf(it) } +
                listOf(emptyList<String>())

        fun checkOrder(
            descending: Boolean,
            vararg indices: Int,
        ) {
            assertEquals(indices.map { rows[it] }, MarkdownTableSort(0, descending).sortedRows(rows, Locale.US))
        }
        checkOrder(false, 2, 4, 1, 5, 6, 3, 7, 0, 8)
        checkOrder(true, 1, 2, 4, 6, 5, 7, 3, 0, 8)
    }

    @Test
    fun localizedAmountsAndStrictDates() {
        val rows = listOf("1.234,50 €", "EUR 12,5", "01.01.2026", "31.12.2025", "31.02.2024", "3,3x").map { listOf(it) }
        assertEquals(listOf(1, 0, 3, 2).map { rows[it] }, MarkdownTableSort(0).sortedRows(rows, Locale.GERMANY).take(4))
    }
}
