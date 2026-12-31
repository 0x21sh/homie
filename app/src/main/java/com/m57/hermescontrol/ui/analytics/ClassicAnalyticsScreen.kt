package com.m57.hermescontrol.ui.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.ModelsAnalyticsModelEntry
import com.m57.hermescontrol.data.model.summary
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedCardLabel
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.settings.components.SettingsPageColumn
import java.util.Locale
import com.m57.hermescontrol.ui.common.HapticFilterChip as FilterChip

private const val TOP_MODELS = 5

private typealias UsageRow = @Composable () -> Unit

/** Usage of the active bot on one page: totals and the models that used the most. */
@Composable
fun ClassicAnalyticsScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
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
                        UsageLimits(state, classic = true)
                        return@SettingsPageColumn
                    }
                    val totals =
                        listOfNotNull(
                            R.string.analytics_recorded_tokens to formatTokens(summary.tokens),
                            R.string.analytics_sessions to usage.totals.total_sessions.toString(),
                            R.string.analytics_api_calls to (usage.totals.total_api_calls ?: 0).toString(),
                            usage.totals.total_estimated_cost?.let {
                                R.string.analytics_estimated_cost to formatCost(it)
                            },
                        )
                    GroupedCard(
                        rows =
                            totals.map<Pair<Int, String>, UsageRow> { (label, value) ->
                                { GroupedRow(title = stringResource(label), value = value, onClick = null) }
                            },
                    )
                    val models =
                        state.models.data
                            ?.models
                            .orEmpty()
                            .sortedByDescending { it.tokens() }
                            .take(TOP_MODELS)
                    if (models.isNotEmpty()) {
                        GroupedCardLabel(stringResource(R.string.screen_models))
                        GroupedCard(
                            rows =
                                models.map<ModelsAnalyticsModelEntry, UsageRow> { model ->
                                    {
                                        GroupedRow(
                                            title = model.model,
                                            value = formatTokens(model.tokens()),
                                            onClick = null,
                                        )
                                    }
                                },
                        )
                    }
                    UsageLimits(state, classic = true)
                }
            }
        }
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
