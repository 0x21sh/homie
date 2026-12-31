package com.m57.hermescontrol.ui.analytics

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.UsageSeverity
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.ui.common.ExpressiveLinearProgressIndicator
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedCardLabel
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalSectionLabel
import kotlinx.coroutines.delay
import java.time.Instant

private const val CLOCK_TICK_MS = 30_000L

/** Subscription limits of the selected profiles; renders nothing when no provider has any. */
@Composable
internal fun UsageLimits(
    state: AnalyticsUiState,
    classic: Boolean = false,
) {
    // Countdowns tick, and a window drops its gauge the moment it resets.
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(state.limits) {
        while (true) {
            now = Instant.now()
            delay(CLOCK_TICK_MS)
        }
    }
    val labels = state.availableProfiles.associate { it.name to it.label }
    UsageLimitsSection(state.limits, now, classic, profileLabel = { labels[it] ?: it })
}

@Composable
internal fun UsageLimitsSection(
    limits: UsageLimitsState,
    now: Instant,
    classic: Boolean,
    profileLabel: (String) -> String = { it },
) {
    val cards = remember(limits.readings, now) { limitCards(limits.readings, now) }
    // Nothing to say for setups without a subscription; a failed first read is worth a line.
    if (cards.isEmpty() && !limits.failed) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val title = stringResource(R.string.analytics_limits_title)
        if (classic) GroupedCardLabel(title) else TonalSectionLabel(title)
        cards.forEach { card ->
            val content: @Composable () -> Unit = { LimitCardContent(card, limits.loading, now, profileLabel) }
            if (classic) GroupedCard(rows = listOf(content)) else TonalCard { content() }
        }
        if (limits.failed) {
            Hint(stringResource(R.string.analytics_limits_failed))
        }
    }
}

@Composable
private fun LimitCardContent(
    card: LimitCard,
    loading: Boolean,
    now: Instant,
    profileLabel: (String) -> String,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(card.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (card.showProfiles) Hint(card.profiles.joinToString { profileLabel(it) })
            if (card.limited) LimitReached(card.limitedResetsAt, now)
            card.asOf?.let { Hint(stringResource(R.string.analytics_limits_last, formatMoment(it))) }
        }
        when {
            card.pending && loading -> Hint(stringResource(R.string.analytics_limits_loading))
            card.accounts.isEmpty() && card.windows.isEmpty() -> Hint(stringResource(R.string.analytics_limits_none))
        }
        card.windows.forEach { LimitWindowRow(it, now, live = card.asOf == null) }
        card.accounts.forEach { account ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = account.label ?: stringResource(R.string.analytics_limits_account, account.number),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (account.limited) LimitReached(account.resetsAt, now)
                if (account.windows.isEmpty() && !account.limited) {
                    Hint(stringResource(R.string.analytics_limits_unknown))
                }
                account.windows.forEach { LimitWindowRow(it, now, live = true) }
            }
        }
    }
}

@Composable
private fun LimitWindowRow(
    window: LimitWindow,
    now: Instant,
    live: Boolean,
) {
    val statusColors = LocalHermesStatusColors.current
    val color =
        when {
            !live || window.modelScoped -> MaterialTheme.colorScheme.onSurfaceVariant
            window.severity == UsageSeverity.Critical -> statusColors.error
            window.severity == UsageSeverity.Warning -> statusColors.warning
            else -> MaterialTheme.colorScheme.primary
        }
    val textStyle =
        if (window.modelScoped) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium
    Column(Modifier.fillMaxWidth().padding(start = if (window.modelScoped) 12.dp else 0.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = window.label,
                modifier = Modifier.weight(1f),
                style = textStyle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            window.percent?.let {
                Text(
                    text = stringResource(R.string.analytics_limits_used, it),
                    modifier = Modifier.padding(start = 8.dp),
                    style = textStyle.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (window.percent == null) {
            Hint(stringResource(R.string.analytics_limits_reset))
        } else {
            ExpressiveLinearProgressIndicator(
                progress = { window.fraction },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                color = color,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            window.resetsAt?.let { resetsAt -> countdownText(resetsAt, now)?.let { Hint(it) } }
        }
    }
}

@Composable
private fun LimitReached(
    resetsAt: Instant?,
    now: Instant,
) {
    val countdown = resetsAt?.let { countdownText(it, now) }
    Text(
        text = listOfNotNull(stringResource(R.string.analytics_limits_limited), countdown).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun countdownText(
    resetsAt: Instant,
    now: Instant,
): String? =
    when (val left = resetCountdown(resetsAt, now)) {
        is ResetCountdown.Days -> stringResource(R.string.analytics_limits_dh, left.days, left.hours)
        is ResetCountdown.Hours -> stringResource(R.string.analytics_limits_hm, left.hours, left.minutes)
        is ResetCountdown.Minutes -> stringResource(R.string.analytics_limits_m, left.minutes)
        ResetCountdown.Soon -> stringResource(R.string.analytics_limits_soon)
        null -> null
    }

@Composable
private fun formatMoment(at: Instant): String =
    DateUtils.formatDateTime(
        LocalContext.current,
        at.toEpochMilli(),
        DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_ALL,
    )

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
