package com.m57.hermescontrol.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.ModelsAnalyticsModelEntry
import com.m57.hermescontrol.data.model.summary
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.ExpressiveLinearProgressIndicator
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalSectionLabel
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn
import java.util.Locale
import com.m57.hermescontrol.ui.common.HapticFilterChip as FilterChip

private const val TOP_MODELS = 5

/** One entry of the „Top models“ card: the model and its rounded share of all tokens. */
internal data class ModelShare(
    val entry: ModelsAnalyticsModelEntry,
    val percent: Int,
)

/** The [top] models by token count, each with its rounded percentage of all recorded tokens. */
internal fun modelShares(
    entries: List<ModelsAnalyticsModelEntry>,
    top: Int = TOP_MODELS,
): List<ModelShare> {
    val total = entries.sumOf { it.tokens() }
    if (total <= 0L) return emptyList()
    return entries
        .sortedByDescending { it.tokens() }
        .take(top)
        .map { entry -> ModelShare(entry, ((entry.tokens() * 100 + total / 2) / total).toInt()) }
}

/** Usage of the active bot on one page: KPI cards and the models that used the most. */
@Composable
fun AnalyticsScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    if (com.m57.hermescontrol.theme.LocalAppDesign.current == com.m57.hermescontrol.theme.AppDesign.CLASSIC) {
        ClassicAnalyticsScreen(modifier = modifier, onBack = onBack)
        return
    }
    val viewModel: AnalyticsViewModel = viewModel { AnalyticsViewModel() }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    HermesScaffold(
        modifier = modifier,
        title = { Text(stringResource(R.string.bot_settings_usage)) },
        navigationIcon = onBack?.let { NavIcon.Back(it) },
        isRefreshing = state.loading && state.hasData,
        onRefresh = viewModel::refresh,
    ) {
        val usage = state.usage.data
        val error = state.usage.error
        when {
            usage == null && error != null -> {
                ErrorState(message = error, onRetry = viewModel::refresh)
            }

            usage == null -> {
                SkeletonListState()
            }

            else -> {
                SettingsPageColumn {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        analyticsWindows.forEach { days ->
                            FilterChip(
                                modifier = Modifier.weight(1f),
                                selected = days == state.days,
                                onClick = { viewModel.setDays(days) },
                                label = {
                                    Text(
                                        stringResource(R.string.analytics_days_short, days),
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center,
                                    )
                                },
                            )
                        }
                    }
                    val summary = usage.summary()
                    if (summary.tokens == 0L && usage.totals.total_sessions == 0) {
                        EmptyState(title = stringResource(R.string.analytics_empty_title))
                        UsageLimits(state)
                        return@SettingsPageColumn
                    }
                    val kpis =
                        listOfNotNull(
                            AnalyticsKpi(R.string.analytics_recorded_tokens, formatTokens(summary.tokens)),
                            usage.totals.total_estimated_cost?.let {
                                AnalyticsKpi(R.string.analytics_estimated_cost, formatCost(it), accent = true)
                            },
                            AnalyticsKpi(R.string.analytics_sessions, usage.totals.total_sessions.toString()),
                            AnalyticsKpi(R.string.analytics_api_calls, (usage.totals.total_api_calls ?: 0).toString()),
                        )
                    kpis.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { kpi -> KpiCard(kpi, Modifier.weight(1f)) }
                            repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    val shares =
                        modelShares(
                            state.models.data
                                ?.models
                                .orEmpty(),
                        )
                    if (shares.isNotEmpty()) {
                        TonalSectionLabel(stringResource(R.string.screen_models))
                        TonalCard {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                shares.forEach { share -> ModelShareRow(share) }
                            }
                        }
                    }
                    UsageLimits(state)
                }
            }
        }
    }
}

private data class AnalyticsKpi(
    val label: Int,
    val value: String,
    val accent: Boolean = false,
)

@Composable
private fun KpiCard(
    kpi: AnalyticsKpi,
    modifier: Modifier = Modifier,
) {
    TonalCard(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(kpi.label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = kpi.value,
                modifier = Modifier.padding(top = 2.dp),
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                color = if (kpi.accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ModelShareRow(share: ModelShare) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = share.entry.model,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${formatTokens(share.entry.tokens())} · ${share.percent}%",
                modifier = Modifier.padding(start = 8.dp),
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        ExpressiveLinearProgressIndicator(
            progress = { share.percent / 100f },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

private fun ModelsAnalyticsModelEntry.tokens(): Long = (input_tokens ?: 0) + (output_tokens ?: 0)

private fun formatCost(value: Double): String =
    if (value in 0.000001..0.01) "<$0.01" else "$" + String.format(Locale.getDefault(), "%.2f", value)

private fun formatTokens(value: Long): String =
    when {
        value >= 1_000_000_000L -> "%.1fB".format(value / 1_000_000_000.0)
        value >= 1_000_000L -> "%.1fM".format(value / 1_000_000.0)
        value >= 1_000L -> "%.1fK".format(value / 1_000.0)
        else -> value.toString()
    }
