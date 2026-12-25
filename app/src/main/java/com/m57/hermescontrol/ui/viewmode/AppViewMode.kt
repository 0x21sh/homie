package com.m57.hermescontrol.ui.viewmode

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.m57.hermescontrol.AnalyticsScreen
import com.m57.hermescontrol.BillingScreen
import com.m57.hermescontrol.CapabilitiesScreen
import com.m57.hermescontrol.ChannelsScreen
import com.m57.hermescontrol.ConfigScreen
import com.m57.hermescontrol.ConnectionsScreen
import com.m57.hermescontrol.KeysScreen
import com.m57.hermescontrol.LocalModelsScreen
import com.m57.hermescontrol.LogsScreen
import com.m57.hermescontrol.PairingScreen
import com.m57.hermescontrol.ProvidersScreen
import com.m57.hermescontrol.R
import com.m57.hermescontrol.SystemScreen
import com.m57.hermescontrol.WebhooksScreen
import com.m57.hermescontrol.data.local.AppViewMode
import com.m57.hermescontrol.data.local.AppViewModeStore
import com.m57.hermescontrol.ui.settings.components.SettingsSegmentedCard

/**
 * Fork (homie): the app-wide view mode for Compose. Provided once at the root (MainActivity);
 * every screen asks [isAdvancedView] or wraps technical parts in [AdvancedCollapsible], so the
 * visibility rules live here and not in each screen.
 */
val LocalAppViewMode = staticCompositionLocalOf { AppViewMode.DEFAULT }

@Composable
fun ProvideAppViewMode(content: @Composable () -> Unit) {
    val mode by AppViewModeStore.mode.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalAppViewMode provides mode, content = content)
}

@Composable
fun isAdvancedView(): Boolean = LocalAppViewMode.current == AppViewMode.ADVANCED

/**
 * Technical/developer destinations of the app inventory (server, keys, logs, providers …).
 * In the simple view they are folded under a collapsed „Technik“ group, never removed.
 */
internal val TECHNICAL_DESTINATIONS: Set<NavKey> =
    setOf(
        ConfigScreen,
        PairingScreen,
        KeysScreen,
        ChannelsScreen,
        SystemScreen,
        LogsScreen,
        LocalModelsScreen,
        ProvidersScreen,
        CapabilitiesScreen,
        WebhooksScreen,
        AnalyticsScreen,
        BillingScreen,
        ConnectionsScreen,
    )

internal fun isTechnicalDestination(key: NavKey): Boolean = key in TECHNICAL_DESTINATIONS

/**
 * The chat's technical display preferences as stored by the user. [effective] is what the chat
 * renders: the simple view hides token/TPS stats and the provider label and folds tool steps away
 * (compact activity, grouped tools); the stored values are kept, so switching to „Erweitert“
 * restores exactly what the user had configured.
 */
data class ChatDetailPrefs(
    val messageStats: Boolean,
    val showModelProvider: Boolean,
    val groupConsecutiveTools: Boolean,
    val compactChatActivity: Boolean,
) {
    fun effective(advanced: Boolean): ChatDetailPrefs =
        if (advanced) {
            this
        } else {
            ChatDetailPrefs(
                messageStats = false,
                showModelProvider = false,
                groupConsecutiveTools = true,
                compactChatActivity = true,
            )
        }
}

/**
 * Advanced view: [content] as is. Simple view: a collapsed row „[title] · Erweitert“ that expands
 * the same content on tap — hidden, but never a dead end.
 */
@Composable
fun AdvancedCollapsible(
    title: String,
    modifier: Modifier = Modifier,
    testTag: String = "advanced_collapsible",
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isAdvancedView()) {
        // Everything in here is only visible because of the advanced view: rows mark themselves.
        CompositionLocalProvider(LocalAdvancedEntries provides true) {
            Column(modifier = modifier.fillMaxWidth(), content = content)
        }
        return
    }
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    val stateLabel =
        stringResource(if (expanded) R.string.view_mode_collapsible_shown else R.string.view_mode_collapsible_hidden)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SettingsSegmentedCard(
            index = 0,
            count = 1,
            onClick = { expanded = !expanded },
            modifier = Modifier.testTag(testTag).semantics { stateDescription = stateLabel },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(text = title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = stringResource(R.string.view_mode_collapsible_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}
