package com.m57.hermescontrol.ui.analytics

import com.m57.hermescontrol.data.model.LastKnownUsage
import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.ProviderUsage
import com.m57.hermescontrol.data.model.ProviderUsageAccount
import com.m57.hermescontrol.data.model.UsageSeverity
import com.m57.hermescontrol.data.model.UsageWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.Locale

/** Subscription limits on the Analytics screen (#130). */
class UsageLimitsTest {
    private val now = Instant.parse("2026-12-31T12:00:00Z")
    private val later = "2026-12-31T14:15:00+00:00"
    private val past = "2026-12-31T11:00:00+00:00"

    private fun window(
        used: Double?,
        resetsAt: String? = later,
        scope: String = "account",
        label: String = "Current session",
    ) = UsageWindow(label, used, resetsAt, scope)

    private fun reading(
        usage: ProviderUsage?,
        profile: String = "default",
        pending: Boolean? = null,
    ) = ProviderReading(
        profile,
        ModelProvider(name = "Anthropic", slug = "anthropic", usage = usage, usage_pending = pending),
    )

    private fun cards(vararg readings: ProviderReading) = limitCards(readings.toList(), now)

    @Test
    fun percentagesAndCountdownsAreFormatted() {
        assertEquals("43", formatPercent(42.6, null, Locale.US))
        assertEquals("42,6", formatPercent(42.6, 1, Locale.GERMANY))
        assertEquals(ResetCountdown.Days(2, 3), resetCountdown(now.plusSeconds(51 * 3600 + 60), now))
        assertEquals(ResetCountdown.Hours(2, 15), resetCountdown(Instant.parse("2026-12-31T14:15:00Z"), now))
        assertEquals(ResetCountdown.Minutes(1), resetCountdown(now.plusSeconds(90), now))
        assertEquals(ResetCountdown.Soon, resetCountdown(now.plusSeconds(20), now))
        assertNull(resetCountdown(now, now))
    }

    @Test
    fun resetWindowDropsItsGauge() {
        val window = cards(reading(ProviderUsage(windows = listOf(window(97.0, past))))).single().windows.single()

        assertNull(window.percent)
        assertEquals(0f, window.fraction)
        assertEquals(UsageSeverity.Normal, window.severity)
    }

    @Test
    fun exhaustedModelWindowIsSecondaryAndLeavesTheAccountUsable() {
        val usage =
            ProviderUsage(
                windows = listOf(window(100.0, scope = "model", label = "Opus week"), window(20.0)),
            )

        val card = cards(reading(usage)).single()

        assertFalse(card.limited)
        assertEquals(listOf(false, true), card.windows.map { it.modelScoped })
        assertEquals(UsageSeverity.Normal, card.windows.first().severity)
    }

    @Test
    fun credentialPoolShowsOneRowPerAccount() {
        val usage =
            ProviderUsage(
                accounts =
                    listOf(
                        ProviderUsageAccount(label = "work", windows = listOf(window(10.0)), state = "ready"),
                        ProviderUsageAccount(label = "", windows = emptyList(), state = "limited", resets_at = later),
                    ),
            )

        val card = cards(reading(usage)).single()

        assertTrue(card.windows.isEmpty())
        assertEquals(listOf("work", null), card.accounts.map { it.label })
        assertEquals(2, card.accounts[1].number)
        assertTrue(card.accounts[1].limited)
    }

    @Test
    fun lastKnownReadingIsDatedAndExpires() {
        fun usage(expiresAt: String) =
            ProviderUsage(
                windows = emptyList(),
                last_known = LastKnownUsage(listOf(window(55.0)), "2026-12-31T09:00:00+00:00", expiresAt),
            )

        assertEquals(Instant.parse("2026-12-31T09:00:00Z"), cards(reading(usage(later))).single().asOf)
        assertTrue(cards(reading(usage(past))).isEmpty())
    }

    @Test
    fun missingNumbersNeverBecomeAGauge() {
        assertTrue(cards(reading(null)).isEmpty())
        assertTrue(cards(reading(ProviderUsage(windows = listOf(window(null))))).isEmpty())
        assertTrue(cards(reading(ProviderUsage(unavailable = true))).isEmpty())
        val pending = cards(reading(null, pending = true)).single()
        assertTrue(pending.pending)
        assertTrue(pending.windows.isEmpty())
    }

    @Test
    fun profilesSharingALoginShareOneCard() {
        val shared =
            cards(
                reading(ProviderUsage(windows = listOf(window(30.0))), "a"),
                reading(ProviderUsage(windows = listOf(window(31.0))), "b"),
                reading(null, "c", pending = true),
            ).single()
        assertEquals(listOf("a", "b"), shared.profiles)
        assertEquals("31", shared.windows.single().percent)

        val separate =
            cards(
                reading(ProviderUsage(windows = listOf(window(30.0))), "a"),
                reading(ProviderUsage(windows = listOf(window(30.0, "2026-12-31T16:00:00+00:00"))), "b"),
            )
        assertEquals(2, separate.size)
        assertTrue(separate.all { it.showProfiles })
    }
}
