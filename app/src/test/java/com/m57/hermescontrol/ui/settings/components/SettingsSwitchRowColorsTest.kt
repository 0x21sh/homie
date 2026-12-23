package com.m57.hermescontrol.ui.settings.components

import androidx.compose.material3.ListItemColors
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsSwitchRowColorsTest {
    private val base =
        ListItemColors(
            containerColor = Color.Black,
            contentColor = Color.White,
            leadingContentColor = Color.White,
            trailingContentColor = Color.White,
            overlineContentColor = Color.Gray,
            supportingContentColor = Color.Gray,
            disabledContainerColor = Color.Black,
            disabledContentColor = Color.DarkGray,
            disabledLeadingContentColor = Color.DarkGray,
            disabledTrailingContentColor = Color.DarkGray,
            disabledOverlineContentColor = Color.DarkGray,
            disabledSupportingContentColor = Color.DarkGray,
            selectedContainerColor = Color.Blue,
            selectedContentColor = Color.Yellow,
            selectedLeadingContentColor = Color.Yellow,
            selectedTrailingContentColor = Color.Yellow,
            selectedOverlineContentColor = Color.Yellow,
            selectedSupportingContentColor = Color.Yellow,
            draggedContainerColor = Color.Red,
            draggedContentColor = Color.White,
            draggedLeadingContentColor = Color.White,
            draggedTrailingContentColor = Color.White,
            draggedOverlineContentColor = Color.White,
            draggedSupportingContentColor = Color.White,
        )

    @Test
    fun checkedRowKeepsUncheckedBackgroundAndText() {
        val colors = base.withStaticSelection()
        assertEquals(colors.containerColor, colors.selectedContainerColor)
        assertEquals(colors.contentColor, colors.selectedContentColor)
        assertEquals(colors.supportingContentColor, colors.selectedSupportingContentColor)
        assertEquals(colors.trailingContentColor, colors.selectedTrailingContentColor)
    }
}
