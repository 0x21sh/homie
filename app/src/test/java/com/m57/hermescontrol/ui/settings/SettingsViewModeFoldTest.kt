package com.m57.hermescontrol.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModeFoldTest {
    private fun row(
        label: String,
        technical: Boolean = false,
    ) = SettingsRow(icon = Icons.Filled.Info, label = label, onClick = {}, technical = technical)

    private val sections =
        listOf(
            SettingsSection("Darstellung", listOf(row("Darstellung"), row("Chat"))),
            SettingsSection("Arbeitsbereich", listOf(row("Verbindung", true), row("Sicherheit"), row("Tresor", true))),
            SettingsSection("App", listOf(row("Erfolge", true))),
        )

    @Test
    fun `advanced view keeps every section untouched`() {
        assertEquals(sections, foldTechnicalRows(sections, advanced = true, moreTitle = "Weitere"))
    }

    @Test
    fun `simple view moves technical rows into one collapsed section and loses none`() {
        val folded = foldTechnicalRows(sections, advanced = false, moreTitle = "Weitere")

        assertEquals(listOf("Darstellung", "Arbeitsbereich", "Weitere"), folded.map { it.title })
        assertEquals(listOf("Sicherheit"), folded[1].items.map { it.label })
        assertTrue(folded.last().collapsed)
        assertEquals(listOf("Verbindung", "Tresor", "Erfolge"), folded.last().items.map { it.label })
        assertEquals(
            sections.flatMap { it.items }.map { it.label }.toSet(),
            folded.flatMap { it.items }.map { it.label }.toSet(),
        )
    }
}
