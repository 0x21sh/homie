package com.m57.hermescontrol.ui.analytics

import com.m57.hermescontrol.data.model.ModelProvider
import com.m57.hermescontrol.data.model.ProviderUsage
import com.m57.hermescontrol.data.model.ProviderUsageAccount
import com.m57.hermescontrol.data.model.ProviderUsageStatus
import com.m57.hermescontrol.data.model.UsageSeverity
import com.m57.hermescontrol.data.model.UsageWindow
import com.m57.hermescontrol.data.model.parseInstantOrNull
import com.m57.hermescontrol.data.model.severityOf
import com.m57.hermescontrol.data.model.usageStatus
import java.time.Duration
import java.time.Instant
import java.util.Locale

/** One provider row of one profile's model catalogue. */
internal data class ProviderReading(
    val profile: String,
    val provider: ModelProvider,
)

internal data class UsageLimitsState(
    val readings: List<ProviderReading> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false,
)

internal data class LimitCard(
    val name: String,
    /** Profiles this reading belongs to; only shown when a provider has more than one card. */
    val profiles: List<String>,
    val showProfiles: Boolean,
    val limitedResetsAt: Instant?,
    val limited: Boolean,
    val windows: List<LimitWindow>,
    val accounts: List<LimitAccount>,
    /** Set when [windows] are a dated reference instead of a live reading. */
    val asOf: Instant?,
    val pending: Boolean,
)

internal data class LimitAccount(
    /** Null for an unnamed account; [number] is shown instead. */
    val label: String?,
    val number: Int,
    val limited: Boolean,
    val resetsAt: Instant?,
    val windows: List<LimitWindow>,
)

internal data class LimitWindow(
    val label: String,
    /** Null once the window has reset: the old percentage no longer says anything. */
    val percent: String?,
    val fraction: Float,
    val severity: UsageSeverity,
    val modelScoped: Boolean,
    val resetsAt: Instant?,
)

/** Time left until a window resets, in the two largest units worth showing. */
internal sealed interface ResetCountdown {
    data class Days(
        val days: Long,
        val hours: Long,
    ) : ResetCountdown

    data class Hours(
        val hours: Long,
        val minutes: Long,
    ) : ResetCountdown

    data class Minutes(
        val minutes: Long,
    ) : ResetCountdown

    data object Soon : ResetCountdown
}

internal fun resetCountdown(
    resetsAt: Instant,
    now: Instant,
): ResetCountdown? {
    val left = Duration.between(now, resetsAt)
    if (left.isNegative || left.isZero) return null
    return when {
        left.toDays() > 0 -> ResetCountdown.Days(left.toDays(), left.toHours() % 24)
        left.toHours() > 0 -> ResetCountdown.Hours(left.toHours(), left.toMinutes() % 60)
        left.toMinutes() > 0 -> ResetCountdown.Minutes(left.toMinutes())
        else -> ResetCountdown.Soon
    }
}

/**
 * One card per provider. Profiles sharing a login report the same windows, so their readings are
 * merged; readings that differ (another subscription) stay separate cards.
 */
internal fun limitCards(
    readings: List<ProviderReading>,
    now: Instant,
): List<LimitCard> {
    val cards =
        readings
            .groupBy { it.provider.slug }
            .values
            .flatMap { sameProvider ->
                val merged =
                    sameProvider
                        .mapNotNull { reading -> card(reading, now) }
                        .groupBy { it.signature() }
                        .values
                        .map { same ->
                            same
                                .maxBy { card -> card.windows.sumOf { it.fraction.toDouble() } }
                                .copy(profiles = same.flatMap { it.profiles })
                        }
                // A profile still waiting for its first reading adds nothing next to a real one.
                merged.filterNot { it.pending }.ifEmpty { merged.take(1) }
            }
    val repeated = cards.groupingBy { it.name }.eachCount()
    return cards.map { it.copy(showProfiles = (repeated[it.name] ?: 0) > 1) }
}

private fun LimitCard.signature(): String {
    fun windows(list: List<LimitWindow>) =
        list.joinToString { "${it.label}|${it.modelScoped}|${it.resetsAt?.epochSecond?.div(60) ?: it.percent}" }
    return "${windows(windows)}#${accounts.joinToString { "${it.label}:${windows(it.windows)}" }}#$pending"
}

/** Null when the provider has nothing to do with subscription limits or opted out of saying so. */
private fun card(
    reading: ProviderReading,
    now: Instant,
): LimitCard? {
    val provider = reading.provider
    val usage = provider.usage
    val pending = provider.usage_pending == true
    if (usage == null && !pending) return null
    val accounts = usage?.accounts.orEmpty().mapIndexed { index, account -> usage!!.account(account, index, now) }
    var windows = if (accounts.isEmpty()) usage?.windows(usage.windows, now).orEmpty() else emptyList()
    var asOf: Instant? = null
    val lastKnown = usage?.last_known
    if (accounts.isEmpty() && windows.isEmpty() && lastKnown != null) {
        val date = parseInstantOrNull(lastKnown.as_of)
        val expired = parseInstantOrNull(lastKnown.expires_at)?.isAfter(now) == false
        if (date != null && !expired) {
            windows = usage.windows(lastKnown.windows, now).filter { it.percent != null }
            asOf = date.takeIf { windows.isNotEmpty() }
        }
    }
    val empty = accounts.isEmpty() && windows.isEmpty()
    if (empty && !pending && !(usage?.unavailable == true && usage.show_unavailable == true)) return null
    val limited = provider.usageStatus(now) as? ProviderUsageStatus.Limited
    return LimitCard(
        name = provider.name.ifBlank { provider.slug },
        profiles = listOf(reading.profile),
        showProfiles = false,
        limitedResetsAt = limited?.resetsAt,
        limited = limited != null,
        windows = windows,
        accounts = accounts,
        asOf = asOf,
        pending = empty && pending,
    )
}

private fun ProviderUsage.account(
    account: ProviderUsageAccount,
    index: Int,
    now: Instant,
): LimitAccount {
    val resetsAt = parseInstantOrNull(account.resets_at)
    val limited = account.state == "limited" && resetsAt?.isAfter(now) != false
    return LimitAccount(
        label = account.label?.takeIf { it.isNotBlank() },
        number = index + 1,
        limited = limited,
        resetsAt = resetsAt.takeIf { limited },
        windows = windows(account.windows, now),
    )
}

private fun ProviderUsage.windows(
    windows: List<UsageWindow>?,
    now: Instant,
): List<LimitWindow> =
    windows
        .orEmpty()
        .mapNotNull { window ->
            val used = window.used_percent?.takeIf { it.isFinite() } ?: return@mapNotNull null
            val resetsAt = parseInstantOrNull(window.resets_at)
            val over = resetsAt?.isAfter(now) == false
            LimitWindow(
                label = window.label.orEmpty(),
                percent = if (over) null else formatPercent(used, precision),
                fraction = if (over) 0f else (used / 100.0).coerceIn(0.0, 1.0).toFloat(),
                severity = if (over) UsageSeverity.Normal else severityOf(used),
                modelScoped = window.scope == "model",
                resetsAt = resetsAt,
            )
        }
        // Model-scoped limits are secondary: they follow the account-wide windows.
        .sortedBy { it.modelScoped }

internal fun formatPercent(
    used: Double,
    precision: Int?,
    locale: Locale = Locale.getDefault(),
): String = String.format(locale, "%.${(precision ?: 0).coerceIn(0, 2)}f", used.coerceAtLeast(0.0))
