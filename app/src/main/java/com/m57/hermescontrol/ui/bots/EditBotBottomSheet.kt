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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.BotAvatarMeta
import com.m57.hermescontrol.data.model.BotIcon
import com.m57.hermescontrol.data.model.ProfileInfo
import com.m57.hermescontrol.data.ws.contract.PetGalleryEntry
import com.m57.hermescontrol.launchExternalActivityWithLease
import com.m57.hermescontrol.theme.parseHexColor
import com.m57.hermescontrol.ui.common.BotAvatar
import com.m57.hermescontrol.ui.common.GroupedCard
import com.m57.hermescontrol.ui.common.GroupedCardDefaults
import com.m57.hermescontrol.ui.common.GroupedCardLabel
import com.m57.hermescontrol.ui.common.GroupedCircleButton
import com.m57.hermescontrol.ui.common.GroupedRow
import com.m57.hermescontrol.ui.common.MobileBotIcon
import com.m57.hermescontrol.ui.common.resolvedBotAvatar
import com.m57.hermescontrol.ui.pet.create.ReferenceImageEncoder
import kotlinx.coroutines.launch
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBotBottomSheet(
    bot: ProfileInfo,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        shape: String,
        color: String,
        imageUrl: String?,
        removeAvatar: Boolean,
    ) -> Unit,
    onDelete: () -> Unit,
    state: BotsUiState,
    onChangeIcon: () -> Unit,
    onEditModel: () -> Unit = {},
    petPickerState: PetAvatarPickerState = PetAvatarPickerState(),
    onLoadPetOptions: () -> Unit = {},
    onRequestPetThumb: (slug: String, url: String?) -> Unit = { _, _ -> },
    onPickPet: (PetGalleryEntry, (String) -> Unit) -> Unit = { _, _ -> },
) {
    val meta = bot.botMeta()
    var title by remember { mutableStateOf(meta?.title ?: bot.effectiveTitle) }
    var description by remember { mutableStateOf(meta?.description ?: bot.effectiveDescription) }
    var selectedShape by remember { mutableStateOf(meta?.avatar?.shape ?: "circle") }
    var selectedColor by remember { mutableStateOf(meta?.avatar?.color ?: PALETTE_COLORS[0]) }
    var showCustomColor by remember { mutableStateOf(selectedColor.uppercase() !in PALETTE_COLORS) }
    var selectedImageUrl by remember { mutableStateOf<String?>(null) }
    // #2040: preview the gateway-stored avatar when ui_meta has no image, until the user opts back to a shape.
    var hideServerAvatar by remember { mutableStateOf(false) }
    var showPetPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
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
                            Log.e("EditBotBottomSheet", "Avatar photo upload failed", e)
                            uploadError = uploadFailedMessage
                        }
                    isUploadingImage = false
                }
            }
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

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text(
                    text = stringResource(R.string.bots_edit_delete_confirm_title, bot.effectiveTitle),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(stringResource(R.string.bots_edit_delete_confirm_msg))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                ) {
                    Text(stringResource(R.string.bots_edit_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("bot_edit_sheet")
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(GroupedCardDefaults.GroupSpacing),
        ) {
            // Sheet chrome like the settings sheet: round × left, bold centred title.
            Box(Modifier.fillMaxWidth()) {
                GroupedCircleButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.grouped_close),
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                Text(
                    text = stringResource(R.string.bots_edit_title),
                    modifier = Modifier.align(Alignment.Center).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            // #2040: an uploaded photo lives in the gateway asset store, not ui_meta —
            // resolve it through the same map the bot rows use so reopening the sheet
            // still shows it.
            val serverAvatarUrl = bot.resolvedBotAvatar(state.avatarDataUrls)?.image_url
            val previewImageUrl =
                selectedImageUrl
                    ?: if (hideServerAvatar) null else serverAvatarUrl
            val icon = state.iconFor(bot.name)

            // Avatar header like the bot profile page.
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BotAvatar(
                    name = bot.name,
                    avatar =
                        BotAvatarMeta(
                            shape = selectedShape,
                            color = selectedColor,
                            image_url = previewImageUrl,
                        ),
                    size = 104.dp,
                    showPresence = false,
                )
                Text(
                    text = title.ifBlank { bot.effectiveTitle },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
                                    onClick = onChangeIcon,
                                    trailingIcon = icon,
                                )
                            },
                            {
                                GroupedRow(
                                    title = stringResource(R.string.bots_avatar_upload_photo),
                                    icon = Icons.Outlined.PhotoLibrary,
                                    subtitle = uploadError,
                                    showChevron = !isUploadingImage,
                                    onClick =
                                        if (isUploadingImage) {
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
                            },
                            {
                                GroupedRow(
                                    title = stringResource(R.string.bots_avatar_pick_pet),
                                    icon = Icons.Outlined.Pets,
                                    onClick = { showPetPicker = true },
                                )
                            },
                            (@Composable {
                                GroupedRow(
                                    title = stringResource(R.string.bots_avatar_back_to_shape),
                                    icon = Icons.Outlined.Restore,
                                    showChevron = false,
                                    onClick = {
                                        selectedImageUrl = null
                                        hideServerAvatar = true
                                    },
                                )
                            }).takeIf { previewImageUrl != null },
                        ),
                )
            }

            // Allgemein: name + description as borderless fields inside one card.
            Column(Modifier.fillMaxWidth()) {
                GroupedCardLabel(stringResource(R.string.grouped_general))
                GroupedCard(
                    insetDividers = false,
                    rows =
                        listOf(
                            {
                                GroupedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = stringResource(R.string.bots_create_title_label),
                                    singleLine = true,
                                )
                            },
                            {
                                GroupedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    label = stringResource(R.string.bots_create_desc_label),
                                    singleLine = false,
                                )
                            },
                            {
                                GroupedRow(
                                    title = stringResource(R.string.bots_model_label),
                                    icon = null,
                                    value =
                                        bot.model?.takeIf { it.isNotBlank() }
                                            ?: stringResource(R.string.bots_model_default),
                                    onClick = onEditModel,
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
                                        val color = parseHexColor(hex, Color.Unspecified)
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(color)
                                                    .clickable(role = Role.RadioButton) {
                                                        selectedColor = hex
                                                        showCustomColor = false
                                                    }.then(
                                                        if (!showCustomColor && selectedColor == hex) {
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
                                            CustomColorSwatch(
                                                selected = showCustomColor,
                                                color =
                                                    if (showCustomColor) {
                                                        parseHexColor(selectedColor, Color.Unspecified)
                                                    } else {
                                                        null
                                                    },
                                                onClick = { showCustomColor = true },
                                            )
                                        }
                                        if (showCustomColor) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            BubbleColorSpectrumPicker(
                                                initialHex = selectedColor,
                                                onColorChange = { selectedColor = it },
                                            )
                                        }
                                    }
                                }
                            },
                        ),
                )
            }

            Button(
                onClick = {
                    // Only an explicit "back to shape" removes the stored photo — saving
                    // without a fresh upload keeps it.
                    onSave(
                        title.trim(),
                        description.trim(),
                        selectedShape,
                        selectedColor,
                        selectedImageUrl,
                        selectedImageUrl == null && hideServerAvatar,
                    )
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = GroupedCardDefaults.RowMinHeight),
                shape = CircleShape,
                enabled = !isUploadingImage,
            ) {
                Text(stringResource(R.string.bots_edit_save))
            }

            if (bot.name != "default") {
                GroupedCard(
                    rows =
                        listOf(
                            {
                                GroupedRow(
                                    title = stringResource(R.string.bots_edit_delete),
                                    icon = Icons.Outlined.Delete,
                                    danger = true,
                                    showChevron = false,
                                    onClick = { showDeleteConfirm = true },
                                )
                            },
                        ),
                )
            }
        }
    }
}

/** Row with the bot's current pack icon as trailing preview. */
@Composable
internal fun GroupedIconRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    trailingIcon: BotIcon?,
) {
    GroupedRow(
        title = title,
        icon = icon,
        onClick = onClick,
        trailing = { if (trailingIcon != null) MobileBotIcon(trailingIcon, Modifier, 32.dp) },
    )
}

/** Borderless text field that sits flush inside a [GroupedCard] row. */
@Composable
internal fun GroupedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    singleLine: Boolean,
    placeholder: String? = null,
    enabled: Boolean = true,
) {
    val clear = Color.Transparent
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        enabled = enabled,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 3,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = clear,
                unfocusedContainerColor = clear,
                disabledContainerColor = clear,
                errorContainerColor = clear,
                focusedIndicatorColor = clear,
                unfocusedIndicatorColor = clear,
                disabledIndicatorColor = clear,
                errorIndicatorColor = clear,
            ),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = GroupedCardDefaults.RowMinHeight)
                .padding(horizontal = 0.dp),
    )
}

/** Labelled picker area (chips, swatches) inside a [GroupedCard]. */
@Composable
internal fun GroupedPickerBlock(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = GroupedCardDefaults.HorizontalPadding, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        content()
    }
}
