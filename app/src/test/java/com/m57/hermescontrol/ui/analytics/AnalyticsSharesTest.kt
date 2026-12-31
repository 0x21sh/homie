package com.m57.hermescontrol.ui.analytics

import com.m57.hermescontrol.data.model.ModelsAnalyticsModelEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fork (homie): the „Top models“ card shows each model's rounded share of all recorded tokens. */
class AnalyticsSharesTest {
    private fun entry(
        model: String,
        input: Long,
        output: Long = 0,
    ) = ModelsAnalyticsModelEntry(model = model, input_tokens = input, output_tokens = output)

    @Test
    fun ranksByTokensAndRoundsShareOfTotal() {
        val shares =
            modelShares(
                listOf(
                    entry("a", 10),
                    entry("b", 60),
                    entry("c", 30),
                ),
            )
        assertEquals(listOf("b", "c", "a"), shares.map { it.entry.model })
        assertEquals(listOf(60, 30, 10), shares.map { it.percent })
    }

    @Test
    fun sharesUseWholeTotalNotOnlyTheTopEntries() {
        val shares =
            modelShares(
                listOf(
                    entry("a", 50),
                    entry("b", 25),
                    entry("c", 25),
                ),
                top = 2,
            )
        assertEquals(listOf("a", "b"), shares.map { it.entry.model })
        assertEquals(listOf(50, 25), shares.map { it.percent })
    }

    @Test
    fun includesOutputTokensAndDropsEmptyUsage() {
        assertTrue(modelShares(listOf(entry("a", 0), entry("b", 0, 0))).isEmpty())
        assertTrue(modelShares(emptyList()).isEmpty())
        assertEquals(100, modelShares(listOf(entry("a", 0, 5))).single().percent)
    }
}
