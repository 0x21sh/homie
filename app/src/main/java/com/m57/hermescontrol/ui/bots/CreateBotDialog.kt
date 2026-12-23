package com.m57.hermescontrol.ui.bots

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.ExternalActivityLifecycleGuard
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.ws.contract.PetGalleryEntry
import com.m57.hermescontrol.launchExternalActivityWithLease
import com.m57.hermescontrol.theme.parseHexColor
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedCardDefaults
import com.m57.hermescontrol.ui.common.GroupedCardLabel
import com.m57.hermescontrol.ui.common.GroupedCircleButton
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.pet.create.ReferenceImageEncoder
import kotlinx.coroutines.launch
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator

private val AVAILABLE_SHAPES = listOf("circle", "square", "rounded", "hexagon")
private val PALETTE_COLORS =
    listOf(
        "#4F46E5", // Indigo
        "#2563EB", // Blue
        "#0D9488", // Teal
        "#16A34A", // Green
        "#D97706", // Amber
        "#EA580C", // Orange
        "#DC2626", // Red
        "#DB2777", // Pink
        "#9333EA", // Purple
        "#4B5563", // Gray
    )

/**
 * New-bot sheet (home „+“ and bot list). Fork (homie): same grouped-card sheet as
 * [EditBotBottomSheet] / the bot profile — × left, centred bold title, avatar header,
 * „Profilbild“, „Allgemein“ and „Erscheinungsbild“ groups, pill primary button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateBotDialog(
    state: BotsUiState,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        title: String,
        description: String,
        shape: String,
        color: String,
        imageUrl: String?,
        icon: BotIcon?,
    ) -> Unit,
    petPickerState: PetAvatarPickerState = PetAvatarPickerState(),
    onLoadPetOptions: () -> Unit = {},
    onRequestPetThumb: (slug: String, url: String?) -> Unit = { _, _ -> },
    onPickPet: (PetGalleryEntry, (String) -> Unit) -> Unit = { _, _ -> },
) {
    var name by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedShape by remember { mutableStateOf("circle") }
    var selectedColor by remember { mutableStateOf(PALETTE_COLORS[0]) }
    var selectedImageUrl by remember { mutableStateOf<String?>(null) }
    var showPetPicker by remember { mutableStateOf(false) }
    var isUploadingImage by remember { mutableStateOf(false) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uploadFailedMessage = stringResource(R.string.bots_avatar_upload_failed)
    val photoPickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            ExternalActivityLifecycleGuard.externalActivityReturned()
            if (uri != null) {
                isUploadingImage = true
                uploadError = null
                scope.launch {
                    runCatching { ReferenceImageEncoder.encodeUri(context, uri) }
                        .onSuccess { selectedImageUrl = it.dataUri }
                        .onFailure { e ->
                            Log.e("CreateBotDialog", "Avatar photo upload failed", e)
                            uploadError = uploadFailedMessage
                        }
                    isUploadingImage = false
                }
            }
        }

    var selectedIcon by remember { mutableStateOf<BotIcon?>(null) }
    var showIconPicker by remember { mutableStateOf(false) }
    val owners = state.iconOwners
    val suggested = state.createdBotName?.let(state::iconFor) ?: BotIcon.entries.firstOrNull { it !in owners }

    if (showIconPicker) {
        BotIconPickerDialog(
            state = state,
            ownName = state.createdBotName,
            selected = selectedIcon,
            automatic = true,
            onSelect = {
                selectedIcon = it
                showIconPicker = false
            },
            onDismiss = { showIconPicker = false },
        )
    }

    if (showPetPicker) {
        BotPetAvatarPickerDialog(
            state = petPickerState,
            onLoadPets = onLoadPetOptions,
            onRequestThumb = onRequestPetThumb,
            onSelectPet = { pet ->
                onPickPet(pet) { dataUri ->
                    selectedImageUrl = dataUri
                    showPetPicker = false
                }
            },
            onDismiss = { showPetPicker = false },
        )
    }

    val isValid = name.isNotBlank() && name.trim().matches(Regex("^[a-zA-Z0-9_-]+$"))
    val busy = state.creatingBot
    val iconStep = state.createdBotName != null

    ModalBottomSheet(
        onDismissRequest = { if (!busy) onDismiss() },
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        sheetGesturesEnabled = !busy,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("bot_create_sheet")
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(GroupedCardDefaults.GroupSpacing),
        ) {
            Box(Modifier.fillMaxWidth()) {
                if (!busy) {
                    GroupedCircleButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.grouped_close),
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.CenterStart),
                    )
                }
                Text(
                    text = stringResource(R.string.bots_create_title),
                    modifier = Modifier.align(Alignment.Center).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Avatar header like the bot profile page.
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BotAvatar(
                    name = (state.createdBotName ?: name).ifBlank { "bot" },
                    avatar =
                        BotAvatarMeta(
                            shape = selectedShape,
                            color = selectedColor,
                            image_url = selectedImageUrl,
                        ),
                    size = 104.dp,
                    showPresence = false,
                )
                Text(
                    text =
                        title.ifBlank { state.createdBotName ?: name }
                            .ifBlank { stringResource(R.string.bots_create_title) },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val iconMessage =
                state.createIconError ?: when {
                    !state.iconRosterReady -> R.string.bots_icon_roster_unavailable
                    suggested == null -> R.string.bots_icon_exhausted
                    else -> null
                }
            val hints =
                listOfNotNull(
                    state.createError?.let { it to MaterialTheme.colorScheme.error },
                    iconMessage?.let { stringResource(it) to MaterialTheme.colorScheme.onSurfaceVariant },
                    // The form below only applies before creation — make clear this is a second,
                    // smaller step, not a lost form.
                    if (iconStep) {
                        stringResource(R.string.bots_create_icon_step_hint) to
                            MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        null
                    },
                )
            if (hints.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    hints.forEach { (text, color) ->
                        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = color)
                    }
                }
            }

            // Profilbild
            Column(Modifier.fillMaxWidth()) {
                GroupedCardLabel(stringResource(R.string.grouped_profile_picture))
                GroupedCard(
                    rows =
                        listOfNotNull(
                            {
                                GroupedIconRow(
                                    title = stringResource(R.string.bots_icon_change),
                                    icon = Icons.Outlined.Face,
                                    onClick = { if (!busy) showIconPicker = true },
                                    trailingIcon = selectedIcon ?: suggested,
                                )
                            },
                            (@Composable {
                                GroupedRow(
                                    title = stringResource(R.string.bots_avatar_upload_photo),
                                    icon = Icons.Outlined.PhotoLibrary,
                                    subtitle = uploadError,
                                    showChevron = !isUploadingImage,
                                    onClick =
                                        if (isUploadingImage || busy) {
                                            null
                                        } else {
                                            {
                                                launchExternalActivityWithLease(context) {
                                                    photoPickerLauncher.launch(
                                                        PickVisualMediaRequest(
                                                            ActivityResultContracts.PickVisualMedia.ImageOnly,
                                                        ),
                                                    )
                                                }
                                            }
                                        },
                                    trailing = {
                                        if (isUploadingImage) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                                        }
                                    },
                                )
                            }).takeIf { !iconStep },
                            (@Composable {
                                GroupedRow(
                                    title = stringResource(R.string.bots_avatar_pick_pet),
                                    icon = Icons.Outlined.Pets,
                                    onClick = if (busy) null else ({ showPetPicker = true }),
                                )
                            }).takeIf { !iconStep },
                            (@Composable {
                                GroupedRow(
                                    title = stringResource(R.string.bots_avatar_back_to_shape),
                                    icon = Icons.Outlined.Restore,
                                    showChevron = false,
                                    onClick = if (busy) null else ({ selectedImageUrl = null }),
                                )
                            }).takeIf { !iconStep && selectedImageUrl != null },
                        ),
                )
            }

            if (!iconStep) {
                // Allgemein: handle, title, description as borderless fields in one card.
                Column(Modifier.fillMaxWidth()) {
                    GroupedCardLabel(stringResource(R.string.grouped_general))
                    GroupedCard(
                        insetDividers = false,
                        rows =
                            listOf(
                                {
                                    GroupedTextField(
                                        value = name,
                                        onValueChange = {
                                            name = it.filter { c -> c.isLetterOrDigit() || c == '_' || c == '-' }
                                        },
                                        label = stringResource(R.string.bots_create_name_label),
                                        placeholder = stringResource(R.string.bots_create_name_placeholder),
                                        singleLine = true,
                                        enabled = !busy,
                                    )
                                },
                                {
                                    GroupedTextField(
                                        value = title,
                                        onValueChange = { title = it },
                                        label = stringResource(R.string.bots_create_title_label),
                                        placeholder = stringResource(R.string.bots_create_title_placeholder),
                                        singleLine = true,
                                        enabled = !busy,
                                    )
                                },
                                {
                                    GroupedTextField(
                                        value = description,
                                        onValueChange = { description = it },
                                        label = stringResource(R.string.bots_create_desc_label),
                                        placeholder = stringResource(R.string.bots_create_desc_placeholder),
                                        singleLine = false,
                                        enabled = !busy,
                                    )
                                },
                            ),
                    )
                }

                // Erscheinungsbild: shape + accent colour.
                Column(Modifier.fillMaxWidth()) {
                    GroupedCardLabel(stringResource(R.string.grouped_appearance))
                    GroupedCard(
                        insetDividers = false,
                        rows =
                            listOf(
                                {
                                    GroupedPickerBlock(stringResource(R.string.bots_create_avatar_shape)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            AVAILABLE_SHAPES.forEach { shape ->
                                                FilterChip(
                                                    selected = selectedShape == shape,
                                                    onClick = { selectedShape = shape },
                                                    label = { Text(shape.replaceFirstChar { it.uppercase() }) },
                                                    shape = CircleShape,
                                                )
                                            }
                                        }
                                    }
                                },
                                {
                                    GroupedPickerBlock(stringResource(R.string.bots_create_avatar_color)) {
                                        val swatch: @Composable (String) -> Unit = { hex ->
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .size(32.dp)
                                                        .clip(CircleShape)
                                                        .background(parseHexColor(hex, Color.Unspecified))
                                                        .clickable(role = Role.RadioButton) { selectedColor = hex }
                                                        .then(
                                                            if (selectedColor == hex) {
                                                                Modifier.border(
                                                                    2.dp,
                                                                    MaterialTheme.colorScheme.onSurface,
                                                                    CircleShape,
                                                                )
                                                            } else {
                                                                Modifier
                                                            },
                                                        ),
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                PALETTE_COLORS.take(5).forEach { swatch(it) }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                PALETTE_COLORS.drop(5).forEach { swatch(it) }
                                            }
                                        }
                                    }
                                },
                            ),
                    )
                }
            }

            Button(
                onClick = {
                    if (isValid) {
                        onCreate(
                            name.trim(),
                            title.trim(),
                            description.trim(),
                            selectedShape,
                            selectedColor,
                            selectedImageUrl,
                            selectedIcon,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = GroupedCardDefaults.RowMinHeight),
                shape = CircleShape,
                enabled = isValid && !busy && !isUploadingImage,
            ) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                } else {
                    Text(stringResource(if (iconStep) R.string.bots_icon_retry else R.string.bots_create_button))
                }
            }
        }
    }
}
