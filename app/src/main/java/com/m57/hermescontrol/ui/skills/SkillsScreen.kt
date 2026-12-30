package com.m57.hermescontrol.ui.skills

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.ui.common.Card
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.ExpressiveFilledTonalButton
import com.m57.hermescontrol.ui.common.ExpressiveSwitch
import com.m57.hermescontrol.ui.common.ExpressiveTextButton
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.listContentPadding
import com.m57.hermescontrol.ui.common.listItemSpacing

@Composable
fun SkillsBody(
    viewModel: SkillsViewModel,
    onRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf<String?>(null) }
    val spacing = LocalSpacing.current
    Column(modifier = modifier.fillMaxSize().imePadding()) {
        ExpressiveFilledTonalButton(onClick = onRequest, modifier = Modifier.padding(horizontal = spacing.md)) {
            Text(stringResource(R.string.skill_request_button))
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.skill_search)) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.md),
            singleLine = true,
        )
        when {
            state.isLoading && state.skills.isEmpty() -> {
                SkeletonListState()
            }

            state.errorMessage != null -> {
                ErrorState(message = state.errorMessage.orEmpty(), onRetry = { viewModel.loadSkills(true) })
            }

            else -> {
                val filtered =
                    state.skills.filter { skill ->
                        skill.name.contains(query.trim(), true) ||
                            skill.description.orEmpty().contains(query.trim(), true)
                    }
                LazyColumn(contentPadding = listContentPadding, verticalArrangement = listItemSpacing) {
                    if (filtered.isEmpty()) item { Text(stringResource(R.string.skill_no_results)) }
                    items(filtered, key = { it.name }) { skill ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
                            ) {
                                Column(
                                    Modifier.weight(1f).clickable { details = skill.name },
                                ) {
                                    Text(skill.name, style = MaterialTheme.typography.titleMedium)
                                    skill.description?.let {
                                        Text(
                                            text = it,
                                            modifier = Modifier.padding(top = 2.dp),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                ExpressiveSwitch(
                                    checked = skill.enabled,
                                    onCheckedChange = { viewModel.toggleSkill(skill) },
                                    enabled = skill.locked != true,
                                    modifier = Modifier.semantics { contentDescription = skill.name },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    state.skills.firstOrNull { it.name == details }?.let { skill ->
        val loaded by produceState<NetworkResult<String>?>(null, viewModel, skill.name) {
            value = viewModel.readSkill(skill.name)
        }
        AlertDialog(
            onDismissRequest = { details = null },
            title = { Text(skill.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    skill.description?.let { Text(it) }
                    when (val result = loaded) {
                        null -> LoadingState()
                        is NetworkResult.Success -> Text(result.data, modifier = Modifier.padding(top = spacing.sm))
                        is NetworkResult.Failure -> Text(result.error.message)
                    }
                }
            },
            confirmButton = {
                ExpressiveTextButton(onClick = { details = null }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }
    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)
}
