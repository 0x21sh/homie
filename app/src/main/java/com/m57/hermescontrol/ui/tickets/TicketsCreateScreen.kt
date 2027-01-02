package com.m57.hermescontrol.ui.tickets

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.ExternalActivityLifecycleGuard
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.TICKETS_MAX_MESSAGE_LENGTH
import com.m57.hermescontrol.data.model.VoiceInputMode
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.VoiceNoteRepository
import com.m57.hermescontrol.launchExternalActivityWithLease
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.ui.chat.SpeechInputHelper
import com.m57.hermescontrol.ui.chat.VoiceNoteRecorder
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator
import com.m57.hermescontrol.ui.common.HapticBackHandler
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveFilledTonalButton as FilledTonalButton
import com.m57.hermescontrol.ui.common.ExpressiveOutlinedButton as OutlinedButton
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

private enum class TicketsDictationAction {
    NONE,
    ON_DEVICE,
    GATEWAY,
}

@Composable
fun TicketsCreateScreen(
    onBack: () -> Unit,
    onOpenTicket: (Int) -> Unit,
    modifier: Modifier = Modifier,
    project: String = "",
    repo: String = "",
    viewModel: TicketsCreateViewModel = viewModel { TicketsCreateViewModel(project) },
    openUrlHandler: ((String) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val open = openUrlHandler ?: defaultOpenUrlHandler()

    val storedMode = remember { runCatching { AuthManager.getVoiceInputMode() }.getOrDefault(VoiceInputMode.GATEWAY) }
    // VOICE_MESSAGE is chat-only (it sends raw audio); in a text field it falls back to gateway transcription.
    val voiceMode = if (storedMode == VoiceInputMode.ON_DEVICE) VoiceInputMode.ON_DEVICE else VoiceInputMode.GATEWAY
    val speechAvailable = remember(context) { SpeechInputHelper.isSpeechInputAvailable(context) }
    val showMic = voiceMode == VoiceInputMode.GATEWAY || speechAvailable

    val listeningPrompt = stringResource(R.string.chat_mic_listening)
    val notAvailableMsg = stringResource(R.string.stt_not_available)
    val permissionDeniedMsg = stringResource(R.string.stt_permission_denied)
    val voiceRecordFailedMsg = stringResource(R.string.chat_voice_record_failed)
    val transcriptionFailedMsg = stringResource(R.string.tickets_create_dictation_failed)

    var isListening by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var isTranscribing by remember { mutableStateOf(false) }
    var dictationMessage by remember { mutableStateOf<String?>(null) }
    var pendingAction by remember { mutableStateOf(TicketsDictationAction.NONE) }
    val recorder = remember { VoiceNoteRecorder(context) }
    val transcribeRepository = remember { VoiceNoteRepository() }
    val scope = rememberCoroutineScope()

    DisposableEffect(recorder) {
        onDispose { recorder.cancel() }
    }

    val speechLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            ExternalActivityLifecycleGuard.externalActivityReturned()
            isListening = false
            if (result.resultCode == Activity.RESULT_OK) {
                val spoken =
                    result.data
                        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                        ?.firstOrNull()
                        .orEmpty()
                if (spoken.isNotBlank()) viewModel.appendNote(spoken)
            }
        }

    fun startOnDeviceSpeech() {
        if (!speechAvailable) {
            dictationMessage = notAvailableMsg
            return
        }
        isListening = true
        launchExternalActivityWithLease(context) {
            try {
                speechLauncher.launch(SpeechInputHelper.createSpeechIntent(listeningPrompt))
            } catch (_: ActivityNotFoundException) {
                isListening = false
                ExternalActivityLifecycleGuard.externalActivityReturned()
                dictationMessage = notAvailableMsg
            }
        }
    }

    fun startGatewayRecording() {
        if (recorder.start()) {
            isRecording = true
            dictationMessage = null
        } else {
            dictationMessage = voiceRecordFailedMsg
        }
    }

    val stopRecording: () -> Unit = {
        val file = recorder.stop()
        isRecording = false
        if (file == null) {
            dictationMessage = voiceRecordFailedMsg
        } else {
            isTranscribing = true
            dictationMessage = null
            scope.launch {
                val result = withContext(Dispatchers.IO) { transcribeRepository.transcribe(file) }
                file.delete()
                when (result) {
                    is NetworkResult.Success -> {
                        if (result.data.isNotBlank()) viewModel.appendNote(result.data)
                        dictationMessage = null
                    }

                    is NetworkResult.Failure -> {
                        dictationMessage = transcriptionFailedMsg
                    }
                }
                isTranscribing = false
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            delay(VoiceNoteRecorder.MAX_DURATION_MS.toLong())
            if (isRecording && recorder.isActive) stopRecording()
        }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            ExternalActivityLifecycleGuard.externalActivityReturned()
            val action = pendingAction
            pendingAction = TicketsDictationAction.NONE
            if (granted) {
                when (action) {
                    TicketsDictationAction.ON_DEVICE -> {
                        startOnDeviceSpeech()
                    }

                    TicketsDictationAction.GATEWAY -> {
                        startGatewayRecording()
                    }

                    TicketsDictationAction.NONE -> {}
                }
            } else {
                dictationMessage = permissionDeniedMsg
            }
        }

    fun requestMic(action: TicketsDictationAction) {
        pendingAction = action
        launchExternalActivityWithLease(context) {
            try {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } catch (_: Exception) {
                pendingAction = TicketsDictationAction.NONE
                ExternalActivityLifecycleGuard.externalActivityReturned()
                dictationMessage = permissionDeniedMsg
            }
        }
    }

    val onMicTap: () -> Unit = {
        if (isTranscribing || isListening) {
            // Single-flight: one dictation path at a time.
        } else if (isRecording) {
            stopRecording()
        } else {
            val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
            if (voiceMode == VoiceInputMode.ON_DEVICE) {
                if (granted) startOnDeviceSpeech() else requestMic(TicketsDictationAction.ON_DEVICE)
            } else {
                if (granted) startGatewayRecording() else requestMic(TicketsDictationAction.GATEWAY)
            }
        }
    }

    var showDiscard by rememberSaveable { mutableStateOf(false) }
    val leave: () -> Unit = {
        if (state.stage == TicketsCreateStage.CREATED || !state.hasContent) {
            onBack()
        } else {
            showDiscard = true
        }
    }
    HapticBackHandler(enabled = !showDiscard) { leave() }

    val title =
        when (state.stage) {
            TicketsCreateStage.CREATED -> {
                stringResource(R.string.tickets_create_screen_created)
            }

            TicketsCreateStage.REVIEW, TicketsCreateStage.CREATING -> {
                stringResource(
                    R.string.tickets_create_review_title,
                )
            }

            else -> {
                stringResource(R.string.tickets_create_title)
            }
        }

    HermesScaffold(
        modifier = modifier,
        title = { Text(title) },
        navigationIcon = NavIcon.Close(onClose = leave),
    ) {
        when (state.stage) {
            TicketsCreateStage.CREATED -> {
                val created = state.created
                TicketsCreatedContent(
                    number = created?.number ?: 0,
                    title = state.title,
                    url = created?.url.orEmpty(),
                    onOpenTicket = { onOpenTicket(created?.number ?: 0) },
                    onBackToList = onBack,
                    openUrl = open,
                )
            }

            TicketsCreateStage.DRAFTING -> {
                TicketsDraftingContent(note = state.note, onCancel = viewModel::cancelDraft)
            }

            TicketsCreateStage.REVIEW, TicketsCreateStage.CREATING -> {
                TicketsReviewContent(
                    state = state,
                    onTitle = viewModel::setTitle,
                    onBody = viewModel::setBody,
                    onLabels = viewModel::setLabelsInput,
                    onEditNote = viewModel::editNote,
                    onCreate = viewModel::create,
                    onCancel = leave,
                    onReloadList = onBack,
                    openRepo = {
                        repo.takeIf { it.isNotBlank() }?.let { open("https://github.com/$it/issues") }
                    },
                )
            }

            TicketsCreateStage.INPUT -> {
                TicketsNoteContent(
                    note = state.note,
                    draftFailure = state.draftFailure,
                    isDrafting = false,
                    showMic = showMic,
                    isDictating = isRecording || isListening,
                    isTranscribing = isTranscribing,
                    dictationMessage = dictationMessage,
                    onNote = viewModel::setNote,
                    onMic = onMicTap,
                    onDraft = viewModel::draft,
                )
            }
        }
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text(stringResource(R.string.tickets_create_discard_title)) },
            text = { Text(stringResource(R.string.tickets_create_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscard = false
                        onBack()
                    },
                    modifier = Modifier.testTag("tickets_create_discard"),
                ) {
                    Text(stringResource(R.string.tickets_create_discard_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscard = false }) {
                    Text(stringResource(R.string.tickets_create_keep_editing))
                }
            },
        )
    }
}

@Composable
private fun TicketsNoteContent(
    note: String,
    draftFailure: TicketsFailure?,
    isDrafting: Boolean,
    showMic: Boolean,
    isDictating: Boolean,
    isTranscribing: Boolean,
    dictationMessage: String?,
    onNote: (String) -> Unit,
    onMic: () -> Unit,
    onDraft: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.tickets_create_rough_note),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = note,
                onValueChange = onNote,
                placeholder = { Text(stringResource(R.string.tickets_create_note_hint)) },
                enabled = !isDrafting,
                minLines = 4,
                maxLines = 8,
                trailingIcon = {
                    when {
                        isTranscribing -> {
                            ExpressiveCircularProgressIndicator(
                                modifier = Modifier.size(20.dp).testTag("tickets_create_transcribing"),
                                strokeWidth = 2.dp,
                            )
                        }

                        showMic -> {
                            HermesIconButton(
                                imageVector = Icons.Filled.Mic,
                                label =
                                    stringResource(
                                        when {
                                            isDictating -> R.string.tickets_create_tap_to_stop
                                            else -> R.string.tickets_create_dictate
                                        },
                                    ),
                                onClick = onMic,
                                enabled = !isDrafting,
                                tint =
                                    if (isDictating) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                modifier = Modifier.testTag("tickets_create_dictate"),
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("tickets_create_note"),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text =
                        if (isDictating) {
                            stringResource(R.string.tickets_create_dictation_appended)
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text =
                        stringResource(
                            R.string.tickets_create_note_counter,
                            note.length,
                            TICKETS_MAX_MESSAGE_LENGTH.toString(),
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isDictating || isTranscribing) {
                TonalCard(modifier = Modifier.testTag("tickets_create_dictating")) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text =
                                    stringResource(
                                        when {
                                            isTranscribing -> R.string.tickets_create_transcribing
                                            isDictating -> R.string.tickets_create_recording
                                            else -> R.string.tickets_create_listening
                                        },
                                    ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            if (isDictating) {
                                Text(
                                    text = stringResource(R.string.tickets_create_tap_to_stop),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            dictationMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalHermesStatusColors.current.error,
                    modifier = Modifier.testTag("tickets_create_dictation_error"),
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = TonalDefaults.CardShape,
            ) {
                Text(
                    text = stringResource(R.string.tickets_create_language_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
            draftFailure?.let { failure ->
                TicketsErrorCard(
                    title = stringResource(R.string.tickets_create_draft_failed_title),
                    message = ticketsFailureText(failure),
                    modifier = Modifier.testTag("tickets_create_error"),
                )
                Text(
                    text = stringResource(R.string.tickets_create_draft_failed_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Button(
            onClick = onDraft,
            enabled = note.isNotBlank() && !isDrafting,
            modifier = Modifier.fillMaxWidth().testTag("tickets_create_draft"),
        ) {
            Text(
                stringResource(
                    if (draftFailure != null) R.string.tickets_create_try_again else R.string.tickets_create_draft,
                ),
            )
        }
        Text(
            text = stringResource(R.string.tickets_create_nothing_posted),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun TicketsDraftingContent(
    note: String,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.tickets_create_your_note),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TonalCard(modifier = Modifier.testTag("tickets_create_note_card")) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().padding(14.dp),
            )
        }
        TonalCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveCircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                Column {
                    Text(
                        text = stringResource(R.string.tickets_create_drafting),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.tickets_create_drafting_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        FilledTonalButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().testTag("tickets_create_cancel_drafting"),
        ) {
            Text(stringResource(R.string.tickets_create_cancel))
        }
        Text(
            text = stringResource(R.string.tickets_create_nothing_posted),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun TicketsReviewContent(
    state: TicketsCreateUiState,
    onTitle: (String) -> Unit,
    onBody: (String) -> Unit,
    onLabels: (String) -> Unit,
    onEditNote: () -> Unit,
    onCreate: () -> Unit,
    onCancel: () -> Unit,
    onReloadList: () -> Unit,
    openRepo: () -> Unit,
) {
    val busy = state.stage == TicketsCreateStage.CREATING
    val problem = state.createProblem
    val unknown = problem?.outcomeUnknown == true
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.tickets_create_ai_draft),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.tickets_create_draft_caption),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TonalCard(modifier = Modifier.testTag("tickets_create_note_card")) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.tickets_create_your_note),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onEditNote,
                            enabled = !busy,
                            modifier = Modifier.testTag("tickets_create_edit_note"),
                        ) {
                            Text(stringResource(R.string.tickets_create_edit_note))
                        }
                    }
                    Text(
                        text = state.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedTextField(
                value = state.title,
                onValueChange = onTitle,
                label = { Text(stringResource(R.string.tickets_create_title_label)) },
                enabled = !busy && !unknown,
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("tickets_create_title"),
            )
            OutlinedTextField(
                value = state.body,
                onValueChange = onBody,
                label = { Text(stringResource(R.string.tickets_create_body_label)) },
                enabled = !busy && !unknown,
                minLines = 6,
                maxLines = 14,
                modifier = Modifier.fillMaxWidth().testTag("tickets_create_body"),
            )
            OutlinedTextField(
                value = state.labelsInput,
                onValueChange = onLabels,
                label = { Text(stringResource(R.string.tickets_create_labels_label)) },
                supportingText = { Text(stringResource(R.string.tickets_create_labels_hint)) },
                enabled = !busy && !unknown,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tickets_create_labels"),
            )
            if (problem != null && unknown) {
                TicketsErrorCard(
                    title = stringResource(R.string.tickets_create_create_unknown_title),
                    message = stringResource(R.string.tickets_create_create_unknown_body),
                    warning = true,
                    modifier = Modifier.testTag("tickets_create_unknown"),
                )
                Text(
                    text = stringResource(R.string.tickets_create_no_retry_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (problem != null) {
                TicketsErrorCard(
                    title = stringResource(R.string.tickets_create_create_failed_title),
                    message = ticketsCreateProblemText(problem),
                    modifier = Modifier.testTag("tickets_create_error"),
                )
            }
        }
        if (unknown) {
            Button(
                onClick = onReloadList,
                modifier = Modifier.fillMaxWidth().testTag("tickets_create_reload_list"),
            ) {
                Text(stringResource(R.string.tickets_create_reload_list))
            }
            OutlinedButton(
                onClick = openRepo,
                modifier = Modifier.fillMaxWidth().testTag("tickets_create_open_github"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.tickets_create_open_github))
            }
        } else {
            Button(
                onClick = onCreate,
                enabled = !busy && state.title.isNotBlank() && state.body.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("tickets_create_create"),
            ) {
                if (busy) {
                    ExpressiveCircularProgressIndicator(
                        modifier = Modifier.size(18.dp).testTag("tickets_create_creating"),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.tickets_create_creating))
                } else {
                    Text(
                        stringResource(
                            if (problem != null) R.string.tickets_create_try_again else R.string.tickets_create_create,
                        ),
                    )
                }
            }
            TextButton(
                onClick = onCancel,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("tickets_create_cancel"),
            ) {
                Text(stringResource(R.string.tickets_create_cancel))
            }
        }
    }
}

@Composable
private fun TicketsCreatedContent(
    number: Int,
    title: String,
    url: String,
    onOpenTicket: () -> Unit,
    onBackToList: () -> Unit,
    openUrl: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.size(12.dp))
        Text(
            text = stringResource(R.string.tickets_create_created_title, number),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("tickets_create_created"),
        )
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = stringResource(R.string.tickets_create_created_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.size(16.dp))
        TonalCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (url.isNotBlank()) {
                    TextButton(
                        onClick = { openUrl(url) },
                        modifier = Modifier.testTag("tickets_create_github_link"),
                    ) {
                        Text(url, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.size(16.dp))
        Button(
            onClick = onOpenTicket,
            enabled = number > 0,
            modifier = Modifier.fillMaxWidth().testTag("tickets_create_open_ticket"),
        ) {
            Text(stringResource(R.string.tickets_create_open_ticket))
        }
        Spacer(modifier = Modifier.size(8.dp))
        FilledTonalButton(
            onClick = onBackToList,
            modifier = Modifier.fillMaxWidth().testTag("tickets_create_back_to_list"),
        ) {
            Text(stringResource(R.string.tickets_create_back_to_list))
        }
        Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = stringResource(R.string.tickets_create_refresh_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun TicketsErrorCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    warning: Boolean = false,
) {
    val statusColors = LocalHermesStatusColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (warning) statusColors.warningContainer else statusColors.errorContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = TonalDefaults.CardShape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = if (warning) statusColors.warning else statusColors.error,
                modifier = Modifier.size(21.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun ticketsFailureText(failure: TicketsFailure): String =
    when (failure) {
        TicketsFailure.PluginMissing -> {
            stringResource(R.string.tickets_plugin_missing_body)
        }

        TicketsFailure.DevUnreachable -> {
            stringResource(R.string.tickets_dev_unreachable_body)
        }

        is TicketsFailure.Server -> {
            listOfNotNull(
                stringResource(serverErrorTitleRes(failure.code)),
                failure.message?.takeIf { it.isNotBlank() },
            ).joinToString("\n")
        }

        is TicketsFailure.General -> {
            failure.message?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.tickets_error_general_body)
        }
    }

@Composable
private fun ticketsCreateProblemText(problem: TicketsCreateProblem): String =
    when {
        problem.code == TICKETS_CODE_NOT_SUPPORTED -> {
            stringResource(R.string.tickets_create_reason_not_supported)
        }

        problem.code != null -> {
            listOfNotNull(
                stringResource(serverErrorTitleRes(problem.code)),
                problem.message?.takeIf { it.isNotBlank() },
            ).joinToString("\n")
        }

        else -> {
            problem.message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.tickets_create_reason_unknown)
        }
    }
