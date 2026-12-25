package com.m57.hermescontrol.ui.profiles.character

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.BotSettingsKey
import com.m57.hermescontrol.BotSettingsPage
import com.m57.hermescontrol.CharacterKey
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.local.AgentDisplayName
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiRead
import com.m57.hermescontrol.profilelock.ProfileLock
import com.m57.hermescontrol.theme.HomeBotTheme
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.ExpressiveChoiceRow
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.rememberSyncedTextFieldState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveOutlinedButton as OutlinedButton
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/** Opens the guided character setup for [profileName], which need not be the active profile. */
internal fun openCharacter(profileName: String) {
    AuthManager.currentDataScope()?.let {
        NavigationController.navigateTo(CharacterKey(it.inMemoryKey(), profileName))
    }
}

/** "What it has learned": the links to the active bot's skills and routines. */
internal fun openLearned() {
    AuthManager.currentDataScope()?.let {
        NavigationController.navigateTo(BotSettingsKey(it.inMemoryKey(), BotSettingsPage.LEARNED))
    }
}

/** Subtitle of the "Character" row, e.g. "Balanced · Answer length: Medium"; null until it is known. */
@Composable
internal fun rememberCharacterSummary(
    scope: DataScope?,
    profileName: String,
): String? {
    val text by produceState<String?>(null, scope, profileName) {
        value = null
        if (scope == null) return@produceState
        val result =
            withContext(Dispatchers.IO) {
                safeApiRead { ApiClient.hermesApiForScope(scope).getProfileSoul(profileName) }
            }
        value = (result as? NetworkResult.Success)?.data?.content
    }
    return text?.let { characterSummary(it) }
}

@Composable
internal fun characterSummary(text: String): String {
    val reading = remember(text) { CharacterText.read(text) }
    val name =
        when {
            reading.template != null -> stringResource(reading.template.label)
            text.isBlank() -> return stringResource(R.string.character_not_set_up)
            else -> stringResource(R.string.character_own_text)
        }
    val length = reading.traits[CharacterTrait.LENGTH] ?: return name
    return stringResource(R.string.character_summary, name, stringResource(CharacterTrait.LENGTH.choices[length]))
}

@Composable
internal fun CharacterDestination(key: CharacterKey) {
    HomeBotTheme {
        val scope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
        val lock by ProfileLock.state.collectAsStateWithLifecycle()
        val names by AgentDisplayName.names.collectAsStateWithLifecycle()
        val current = scope?.takeIf { it.inMemoryKey() == key.scopeKey && !lock.locked }
        if (current == null) {
            HermesScaffold(
                title = { Text(stringResource(R.string.character_title)) },
                navigationIcon = NavIcon.Back { NavigationController.goBack() },
                drawerGesturesEnabled = false,
            ) {
                ErrorState(message = stringResource(R.string.bot_settings_scope_changed))
            }
        } else {
            val viewModel: CharacterViewModel =
                viewModel(key = "character:${key.scopeKey}:${key.profileName}") {
                    CharacterViewModel(key.profileName, ApiClient.hermesApiForScope(current))
                }
            CharacterFlow(
                viewModel = viewModel,
                botName = AgentDisplayName.resolve(current.connectionProfileId, key.profileName, names),
                onLeave = { NavigationController.goBack() },
            )
        }
    }
}

@Composable
internal fun CharacterFlow(
    viewModel: CharacterViewModel,
    botName: String,
    onLeave: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val phrases = CharacterPhrases.forLanguage(LocalConfiguration.current.locales[0].language)
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val leave = {
        viewModel.close()
        onLeave()
    }
    val close = { if (state.changed) confirmLeave = true else leave() }
    val back = {
        when (state.page) {
            CharacterPage.TEMPLATE -> close()
            CharacterPage.TUNE -> viewModel.show(CharacterPage.TEMPLATE)
            CharacterPage.TEXT -> viewModel.show(CharacterPage.TUNE)
        }
    }
    LaunchedEffect(viewModel) { viewModel.open() }
    BackHandler(onBack = back)

    val undoHost = remember { SnackbarHostState() }
    val savedText = stringResource(R.string.character_saved)
    val undoLabel = stringResource(R.string.cron_inbox_action_undo)
    val canUndo = state.undo != null
    // Keyed on busy too, so a failed undo is offered again.
    LaunchedEffect(canUndo, state.busy) {
        if (!canUndo || state.busy) return@LaunchedEffect
        when (undoHost.showSnackbar(savedText, undoLabel, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> viewModel.undo()
            SnackbarResult.Dismissed -> viewModel.undoExpired()
        }
    }

    HermesScaffold(
        title = {
            Text(
                stringResource(
                    if (state.page == CharacterPage.TEXT) R.string.character_text_title else R.string.character_title,
                ),
            )
        },
        navigationIcon = NavIcon.Back(back),
        drawerGesturesEnabled = false,
        pinTopBar = true,
        actions = {
            HermesIconButton(
                imageVector = Icons.Filled.Close,
                label = stringResource(R.string.action_close),
                onClick = close,
                modifier = Modifier.testTag("character_close"),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().consumeWindowInsets(padding).imePadding()) {
            when {
                state.loadError != null -> {
                    ErrorState(
                        message = stringResource(R.string.character_load_failed) + "\n" + state.loadError,
                        onRetry = viewModel::retryLoad,
                    )
                }

                state.original == null -> {
                    LoadingState()
                }

                else -> {
                    if (state.page != CharacterPage.TEXT) StepIndicator(if (state.page == CharacterPage.TUNE) 2 else 1)
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        // Each page starts at its own top.
                        key(state.page) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = TonalDefaults.PagePadding)
                                        .padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                when (state.page) {
                                    CharacterPage.TEMPLATE -> TemplatePage(state, viewModel, botName, phrases)
                                    CharacterPage.TUNE -> TunePage(state, viewModel, phrases)
                                    CharacterPage.TEXT -> TextPage(state, viewModel)
                                }
                            }
                        }
                        SnackbarHost(undoHost, Modifier.align(Alignment.BottomCenter))
                    }
                    Footer(state, viewModel)
                }
            }
        }
    }

    CharacterDialogs(state, viewModel, phrases)
    if (confirmLeave) {
        ChoiceDialog(
            title = stringResource(R.string.skills_discard_title),
            body = stringResource(R.string.skills_discard_message),
            confirm = stringResource(R.string.action_discard),
            dismiss = stringResource(R.string.action_cancel),
            onConfirm = {
                confirmLeave = false
                leave()
            },
            onDismiss = { confirmLeave = false },
        )
    }
}

@Composable
private fun StepIndicator(step: Int) {
    val label = stringResource(R.string.character_step, step)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = TonalDefaults.PagePadding, vertical = 6.dp)
                .semantics(mergeDescendants = true) { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(2) { index ->
            val scheme = MaterialTheme.colorScheme
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(if (index < step) scheme.primary else scheme.surfaceContainerHighest),
            )
        }
    }
}

@Composable
private fun PageHead(
    title: String,
    description: String,
) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TemplatePage(
    state: CharacterUiState,
    viewModel: CharacterViewModel,
    botName: String,
    phrases: CharacterPhrases,
) {
    PageHead(
        title = stringResource(R.string.character_step1_title, botName),
        description = stringResource(R.string.character_step1_desc),
    )
    val hasTextOutside = remember(state.draft) { CharacterText.withoutSection(state.draft).isNotBlank() }
    if (hasTextOutside) Notice(stringResource(R.string.character_own_text_stays))
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CharacterTemplate.entries.forEach { template ->
            ChoiceCard(
                name = stringResource(template.label),
                description = stringResource(template.description),
                example = stringResource(template.example),
                selected = state.selectedTemplate == template,
                onClick = { viewModel.chooseTemplate(template, phrases) },
                modifier = Modifier.testTag("character_template_${template.name}"),
            )
        }
        if (state.hasKeepCard) {
            ChoiceCard(
                name = stringResource(R.string.character_keep),
                description = stringResource(R.string.character_keep_desc),
                example = null,
                selected = state.keep,
                onClick = viewModel::keepCurrentText,
                modifier = Modifier.testTag("character_keep"),
            )
        }
    }
}

@Composable
private fun ChoiceCard(
    name: String,
    description: String,
    example: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(TonalDefaults.CardShape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = TonalDefaults.CardShape,
        color = if (selected) scheme.surfaceContainerHigh else scheme.surfaceContainer,
        contentColor = scheme.onSurface,
        border =
            if (selected) {
                BorderStroke(2.dp, scheme.primary)
            } else {
                BorderStroke(TonalDefaults.Hairline, scheme.outlineVariant)
            },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = scheme.primary)
            }
            Text(description, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            if (example != null) {
                Text(
                    text = example,
                    modifier =
                        Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth()
                            .clip(TonalDefaults.FieldShape)
                            .background(scheme.background)
                            .padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun TunePage(
    state: CharacterUiState,
    viewModel: CharacterViewModel,
    phrases: CharacterPhrases,
) {
    val template = state.reading.template
    PageHead(
        title = stringResource(template?.label ?: R.string.character_own_text),
        description =
            stringResource(
                if (template == null) R.string.character_step2_own_desc else R.string.character_step2_desc,
            ),
    )
    CharacterTrait.entries.forEach { trait ->
        val choice = state.reading.traits[trait]
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(trait.label),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
                // The selected button already says this to TalkBack.
                Text(
                    text = stringResource(choice?.let { trait.choices[it] } ?: R.string.character_not_set),
                    modifier = Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpressiveChoiceRow(
                options = trait.choices.map { stringResource(it) },
                selectedIndex = choice ?: -1,
                onSelect = { viewModel.setTrait(trait, it, phrases) },
                modifier = Modifier.testTag("character_trait_${trait.name}"),
            )
        }
    }
    OutlinedTextField(
        state =
            rememberSyncedTextFieldState(state.reading.extra) { viewModel.setExtra(it, phrases) },
        modifier = Modifier.fillMaxWidth().testTag("character_extra"),
        label = { Text(stringResource(R.string.character_extra)) },
        placeholder = { Text(stringResource(R.string.character_extra_hint)) },
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3),
        shape = TonalDefaults.FieldShape,
    )
    GroupedCard(
        rows =
            listOf {
                GroupedRow(
                    title = stringResource(R.string.character_edit_text),
                    subtitle = stringResource(R.string.character_edit_text_desc),
                    icon = Icons.Outlined.Edit,
                    onClick = { viewModel.show(CharacterPage.TEXT) },
                    modifier = Modifier.testTag("character_edit_text"),
                )
            },
    )
    Notice(stringResource(R.string.character_new_chats_long))
}

@Composable
private fun TextPage(
    state: CharacterUiState,
    viewModel: CharacterViewModel,
) {
    Text(
        text = stringResource(R.string.character_text_note),
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val label = stringResource(R.string.character_text_title)
    OutlinedTextField(
        state = rememberSyncedTextFieldState(state.draft, viewModel::editText),
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("character_text")
                .semantics { contentDescription = label },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 8),
        shape = TonalDefaults.FieldShape,
    )
}

@Composable
private fun Notice(
    text: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = TonalDefaults.FieldShape,
        color = if (isError) scheme.errorContainer else scheme.surfaceContainerHigh,
        contentColor = if (isError) scheme.onErrorContainer else scheme.onSurfaceVariant,
    ) {
        Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Footer(
    state: CharacterUiState,
    viewModel: CharacterViewModel,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = TonalDefaults.PagePadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.problem?.let { problem ->
            Notice(
                text = listOfNotNull(stringResource(problem.label), state.problemDetail).joinToString("\n"),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("character_problem"),
                isError = true,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when (state.page) {
                CharacterPage.TEMPLATE -> {
                    FooterButton(
                        label = stringResource(R.string.character_next),
                        enabled = state.canContinue,
                        tag = "character_next",
                        onClick = { viewModel.show(CharacterPage.TUNE) },
                    )
                }

                CharacterPage.TUNE -> {
                    SaveButton(state, viewModel)
                }

                CharacterPage.TEXT -> {
                    OutlinedButton(
                        onClick = viewModel::cancelTextEdit,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("character_text_cancel"),
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    SaveButton(state, viewModel)
                }
            }
        }
        if (state.page != CharacterPage.TEMPLATE) {
            Text(
                text = stringResource(R.string.character_new_chats),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RowScope.SaveButton(
    state: CharacterUiState,
    viewModel: CharacterViewModel,
) = FooterButton(
    label = stringResource(R.string.action_save),
    enabled = state.canSave,
    tag = "character_save",
    onClick = viewModel::save,
)

@Composable
private fun RowScope.FooterButton(
    label: String,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(tag),
        enabled = enabled,
    ) {
        Text(label)
    }
}

@Composable
private fun CharacterDialogs(
    state: CharacterUiState,
    viewModel: CharacterViewModel,
    phrases: CharacterPhrases,
) {
    state.confirmTemplate?.let { template ->
        ChoiceDialog(
            title = stringResource(R.string.character_custom_title),
            body = stringResource(R.string.character_custom_body, stringResource(template.label)),
            confirm = stringResource(R.string.character_custom_apply),
            dismiss = stringResource(R.string.character_custom_keep),
            onConfirm = { viewModel.confirmTemplate(phrases) },
            onDismiss = viewModel::dismissTemplate,
        )
    }
    if (state.conflict != null) {
        ChoiceDialog(
            title = stringResource(R.string.character_conflict_title),
            body = stringResource(R.string.character_conflict_body),
            confirm = stringResource(R.string.character_conflict_mine),
            dismiss = stringResource(R.string.character_conflict_theirs),
            onConfirm = viewModel::keepMine,
            onDismiss = viewModel::takeTheirs,
            // Tapping outside decides nothing: the draft stays unsaved.
            onCancel = viewModel::dismissConflict,
        )
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    body: String,
    confirm: String,
    dismiss: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onCancel: () -> Unit = onDismiss,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = { Text(body, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("character_dialog_confirm")) { Text(confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("character_dialog_dismiss")) { Text(dismiss) }
        },
    )
}

@get:StringRes
private val CharacterProblem.label: Int
    get() =
        when (this) {
            CharacterProblem.SAVE -> R.string.character_save_failed
            CharacterProblem.UNDO -> R.string.character_undo_failed
            CharacterProblem.UNDO_CHANGED -> R.string.character_undo_changed
        }

@get:StringRes
private val CharacterTemplate.label: Int
    get() =
        when (this) {
            CharacterTemplate.BALANCED -> R.string.character_balanced
            CharacterTemplate.DIRECT -> R.string.character_direct
            CharacterTemplate.COACH -> R.string.character_coach
            CharacterTemplate.EXPERT -> R.string.character_expert
            CharacterTemplate.TEACHER -> R.string.character_teacher
            CharacterTemplate.CREATIVE -> R.string.character_creative
        }

@get:StringRes
private val CharacterTemplate.description: Int
    get() =
        when (this) {
            CharacterTemplate.BALANCED -> R.string.character_balanced_desc
            CharacterTemplate.DIRECT -> R.string.character_direct_desc
            CharacterTemplate.COACH -> R.string.character_coach_desc
            CharacterTemplate.EXPERT -> R.string.character_expert_desc
            CharacterTemplate.TEACHER -> R.string.character_teacher_desc
            CharacterTemplate.CREATIVE -> R.string.character_creative_desc
        }

@get:StringRes
private val CharacterTemplate.example: Int
    get() =
        when (this) {
            CharacterTemplate.BALANCED -> R.string.character_balanced_say
            CharacterTemplate.DIRECT -> R.string.character_direct_say
            CharacterTemplate.COACH -> R.string.character_coach_say
            CharacterTemplate.EXPERT -> R.string.character_expert_say
            CharacterTemplate.TEACHER -> R.string.character_teacher_say
            CharacterTemplate.CREATIVE -> R.string.character_creative_say
        }

@get:StringRes
private val CharacterTrait.label: Int
    get() =
        when (this) {
            CharacterTrait.LENGTH -> R.string.character_length
            CharacterTrait.TONE -> R.string.character_tone
            CharacterTrait.INITIATIVE -> R.string.character_initiative
            CharacterTrait.DISAGREEMENT -> R.string.character_disagreement
            CharacterTrait.ADDRESS -> R.string.character_address
        }

/** Labels in the order of the sentences in [CharacterPhrases]. */
private val CharacterTrait.choices: List<Int>
    get() =
        when (this) {
            CharacterTrait.LENGTH -> {
                listOf(R.string.character_length_0, R.string.character_length_1, R.string.character_length_2)
            }

            CharacterTrait.TONE -> {
                listOf(
                    R.string.character_tone_0,
                    R.string.character_tone_1,
                    R.string.character_tone_2,
                    R.string.character_tone_3,
                )
            }

            CharacterTrait.INITIATIVE -> {
                listOf(
                    R.string.character_initiative_0,
                    R.string.character_initiative_1,
                    R.string.character_initiative_2,
                )
            }

            CharacterTrait.DISAGREEMENT -> {
                listOf(
                    R.string.character_disagreement_0,
                    R.string.character_disagreement_1,
                    R.string.character_disagreement_2,
                )
            }

            CharacterTrait.ADDRESS -> {
                listOf(R.string.character_address_0, R.string.character_address_1)
            }
        }
