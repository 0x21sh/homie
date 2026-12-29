package com.m57.hermescontrol.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.MainActivity
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.livecall.WidgetBot
import com.m57.hermescontrol.shortcuts.shortcutScopeId
import com.m57.hermescontrol.ui.bots.BotsViewModel
import com.m57.hermescontrol.ui.bots.connectionOwner
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon

class LiveCallWidgetConfigureActivity : MainActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    private fun bound() =
        widgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
            AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider ==
            ComponentName(this, LiveCallWidgetProvider::class.java)

    override fun onCreate(savedInstanceState: Bundle?) {
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        // Do not feed launcher extras or unrelated actions into MainActivity's chat handlers.
        intent =
            Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        if (!bound()) finish()
    }

    private fun configure(bot: WidgetBot) {
        if (!bound()) return
        LiveCallWidgets.save(this, widgetId, bot)
        AppWidgetManager.getInstance(this).updateAppWidget(widgetId, LiveCallWidgets.views(this, widgetId, bot))
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    @Composable
    override fun AdmittedContent() {
        val token by AuthManager.tokenFlow.collectAsStateWithLifecycle()
        HermesScaffold(
            title = { Text(stringResource(R.string.widget_configure_title)) },
            navigationIcon = NavIcon.Back { finish() },
        ) { _ ->
            if (token.isNullOrBlank()) {
                EmptyState(title = stringResource(R.string.widget_configure_empty))
                return@HermesScaffold
            }
            val bots: BotsViewModel = viewModel { BotsViewModel() }
            val state by bots.uiState.collectAsStateWithLifecycle()
            val owner = state.connectionOwner
            val profiles = state.displayProfiles
            when {
                owner != null && profiles.isNotEmpty() -> {
                    LazyColumn {
                        item { Text(stringResource(R.string.widget_configure_subtitle), Modifier.padding(16.dp)) }
                        items(profiles, key = { it.name }) { profile ->
                            Text(
                                profile.effectiveTitle,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (AuthManager.currentDataScope()?.connectionOwner() == owner) {
                                                val name = profile.name
                                                val title = profile.effectiveTitle
                                                configure(WidgetBot(shortcutScopeId(owner), name, title))
                                            }
                                        }.padding(20.dp),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }

                state.isLoading -> {
                    LoadingState()
                }

                state.errorMessage != null -> {
                    ErrorState(state.errorMessage.orEmpty(), onRetry = { bots.loadBots() })
                }

                else -> {
                    EmptyState(title = stringResource(R.string.widget_configure_empty))
                }
            }
        }
    }
}
