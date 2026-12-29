package com.m57.hermescontrol.ui.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.model.ProjectInfo
import com.m57.hermescontrol.data.ws.ProjectsRepository
import com.m57.hermescontrol.theme.LocalSpacing
import com.m57.hermescontrol.theme.parseProjectColor
import com.m57.hermescontrol.ui.common.ActionSheet
import com.m57.hermescontrol.ui.common.ConfirmDialog
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SearchBar
import com.m57.hermescontrol.ui.common.SheetHeader
import com.m57.hermescontrol.ui.common.SheetRow
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.StatusBadge
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.TonalCard
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.common.TonalDivider
import com.m57.hermescontrol.ui.common.TonalFilterChip
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/** Swatches matching the desktop project color picker: 12 evenly spaced hues at one saturation/lightness. */
internal val PROJECT_SWATCHES: List<String> = List(12) { "hsl(${it * 30} 68% 58%)" }

@Composable
fun ProjectsScreen(
    modifier: Modifier = Modifier,
    viewModel: ProjectsViewModel = viewModel { ProjectsViewModel() },
    onBack: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var menuProjectId by remember { mutableStateOf<String?>(null) }
    val menuProject = state.projects.firstOrNull { it.id == menuProjectId }

    ToastEffect(
        toastMessage = state.toastMessage?.let { projectErrorText(it) },
        onClearToast = viewModel::clearToast,
        isError = true,
    )

    HermesScaffold(
        modifier = modifier,
        title = { Text(stringResource(R.string.screen_projects)) },
        navigationIcon = onBack?.let { NavIcon.Back(it) },
        isRefreshing = state.isLoading && state.projects.isNotEmpty(),
        onRefresh = viewModel::load,
        actions = {
            HermesIconButton(
                imageVector = Icons.Filled.Add,
                label = stringResource(R.string.projects_action_new),
                onClick = viewModel::startCreate,
                modifier = Modifier.testTag("projects_add_button"),
            )
        },
    ) {
        when {
            state.errorMessage != null && state.projects.isEmpty() -> {
                ErrorState(message = state.errorMessage.orEmpty(), onRetry = viewModel::load)
            }

            state.isLoading && state.projects.isEmpty() -> {
                SkeletonListState()
            }

            state.projects.isEmpty() -> {
                EmptyState(
                    title = stringResource(R.string.projects_empty_title),
                    subtitle = stringResource(R.string.projects_empty_subtitle),
                    icon = Icons.Outlined.Folder,
                    actionLabel = stringResource(R.string.projects_action_new),
                    onAction = viewModel::startCreate,
                )
            }

            else -> {
                ProjectsList(
                    state = state,
                    viewModel = viewModel,
                    onMenu = { menuProjectId = it.id },
                )
            }
        }
    }

    state.editor?.let { draft ->
        ProjectEditorSheet(
            draft = draft,
            isSaving = state.isSaving,
            error = state.editorError?.let { projectErrorText(it) },
            onSave = viewModel::save,
            onDismiss = viewModel::dismissEditor,
        )
    }

    if (menuProject != null) {
        ProjectMenuSheet(
            project = menuProject,
            onDismiss = { menuProjectId = null },
            onEdit = {
                menuProjectId = null
                viewModel.startEdit(menuProject)
            },
            onAddFolder = {
                menuProjectId = null
                viewModel.requestAddFolder(menuProject)
            },
            onArchive = {
                menuProjectId = null
                viewModel.requestArchive(menuProject)
            },
            onDelete = {
                menuProjectId = null
                viewModel.requestDelete(menuProject)
            },
        )
    }

    state.addFolderTarget?.let { project ->
        AddFolderDialog(
            onAdd = { path ->
                viewModel.addFolder(project, path)
                viewModel.dismissAddFolder()
            },
            onDismiss = viewModel::dismissAddFolder,
        )
    }

    state.archiveTarget?.let { project ->
        val restoring = project.isArchived
        ConfirmDialog(
            title =
                stringResource(
                    if (restoring) R.string.projects_restore_title else R.string.projects_archive_title,
                    project.displayName(),
                ),
            message =
                stringResource(
                    if (restoring) R.string.projects_restore_message else R.string.projects_archive_message,
                ),
            confirmText =
                stringResource(
                    if (restoring) R.string.projects_action_restore else R.string.projects_action_archive,
                ),
            onConfirm = viewModel::confirmArchive,
            onDismiss = viewModel::dismissArchive,
            modifier = Modifier.testTag("project_archive_dialog"),
        )
    }

    state.deleteTarget?.let { project ->
        ConfirmDialog(
            title = stringResource(R.string.projects_delete_title, project.displayName()),
            message = stringResource(R.string.projects_delete_message),
            confirmText = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::dismissDelete,
            modifier = Modifier.testTag("project_delete_dialog"),
        )
    }
}

@Composable
private fun projectErrorText(raw: String): String =
    when (raw) {
        ProjectsViewModel.NAME_REQUIRED -> stringResource(R.string.projects_error_name_required)
        ProjectsRepository.ERROR_NOT_FOUND -> stringResource(R.string.projects_error_not_found)
        ProjectsRepository.ERROR_GENERIC -> stringResource(R.string.projects_error_generic)
        else -> raw
    }

@Composable
private fun ProjectsList(
    state: ProjectsUiState,
    viewModel: ProjectsViewModel,
    onMenu: (ProjectInfo) -> Unit,
) {
    val visible = state.visibleProjects
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchBar(
                    query = state.query,
                    onQueryChange = viewModel::setQuery,
                    placeholder = stringResource(R.string.projects_search_placeholder),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProjectsFilter.entries.forEach { filter ->
                        TonalFilterChip(
                            label =
                                when (filter) {
                                    ProjectsFilter.ACTIVE -> {
                                        stringResource(R.string.projects_filter_active)
                                    }

                                    ProjectsFilter.ARCHIVED -> {
                                        stringResource(R.string.projects_filter_archived, state.archivedCount)
                                    }
                                },
                            selected = state.filter == filter,
                            onClick = { viewModel.setFilter(filter) },
                            modifier = Modifier.testTag("projects_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        if (visible.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    title =
                        stringResource(
                            if (state.filter == ProjectsFilter.ARCHIVED) {
                                R.string.projects_empty_archived
                            } else {
                                R.string.projects_empty_title
                            },
                        ),
                    subtitle =
                        stringResource(R.string.projects_empty_subtitle)
                            .takeIf { state.filter == ProjectsFilter.ACTIVE && state.query.isBlank() },
                    icon = Icons.Outlined.Folder,
                    actionLabel =
                        stringResource(R.string.projects_action_new)
                            .takeIf { state.filter == ProjectsFilter.ACTIVE },
                    onAction = viewModel::startCreate,
                )
            }
        }

        items(visible, key = { it.id }) { project ->
            ProjectCard(
                project = project,
                active = project.id == state.activeId,
                busy = state.busyId == project.id,
                selectable = !state.selecting && !project.isArchived,
                onSelect = { viewModel.select(project) },
                onMenu = { onMenu(project) },
                onSetPrimary = { viewModel.setPrimaryFolder(project, it) },
                onRemoveFolder = { viewModel.removeFolder(project, it) },
            )
        }
    }
}

@Composable
private fun ProjectCard(
    project: ProjectInfo,
    active: Boolean,
    busy: Boolean,
    selectable: Boolean,
    onSelect: () -> Unit,
    onMenu: () -> Unit,
    onSetPrimary: (String) -> Unit,
    onRemoveFolder: (String) -> Unit,
) {
    val spacing = LocalSpacing.current
    TonalCard(modifier = Modifier.testTag("project_card_${project.id}")) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = selectable, role = Role.Button, onClick = onSelect)
                    .semantics { selected = active }
                    .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
                    .testTag("project_row_${project.id}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProjectColorDot(project.color)
            Column(modifier = Modifier.weight(1f).padding(start = spacing.sm)) {
                Text(
                    text = project.displayName(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = project.description?.takeIf(String::isNotBlank) ?: project.primaryPath
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.padding(top = spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusBadge(
                        text =
                            pluralStringResource(
                                R.plurals.projects_folder_count,
                                project.folders.size,
                                project.folders.size,
                            ),
                    )
                    if (project.isArchived) {
                        StatusBadge(text = stringResource(R.string.projects_badge_archived))
                    }
                }
            }
            if (active) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = stringResource(R.string.projects_filter_active),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.padding(horizontal = 12.dp).size(20.dp))
            }
            HermesIconButton(
                imageVector = Icons.Filled.MoreVert,
                label = stringResource(R.string.profiles_more_options),
                onClick = onMenu,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("project_menu_${project.id}"),
            )
        }
        TonalDivider()
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (project.folders.isEmpty()) {
                Text(
                    text = stringResource(R.string.projects_no_folders),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
            project.folders.forEach { folder ->
                val primary = folder.isPrimary == true
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HermesIconButton(
                        imageVector = if (primary) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        label =
                            stringResource(
                                if (primary) {
                                    R.string.projects_folder_primary
                                } else {
                                    R.string.projects_folder_make_primary
                                },
                            ),
                        onClick = { onSetPrimary(folder.path) },
                        enabled = !busy && !primary,
                        tint =
                            if (primary) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        modifier = Modifier.testTag("project_folder_primary_${project.id}_${folder.path}"),
                    )
                    Text(
                        text = folder.path,
                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                        maxLines = 1,
                        overflow = TextOverflow.StartEllipsis,
                        modifier = Modifier.weight(1f),
                    )
                    HermesIconButton(
                        imageVector = Icons.Filled.Close,
                        label = stringResource(R.string.projects_folder_remove, folder.path),
                        onClick = { onRemoveFolder(folder.path) },
                        enabled = !busy,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("project_folder_remove_${project.id}_${folder.path}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectMenuSheet(
    project: ProjectInfo,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onAddFolder: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    ActionSheet(onDismiss = onDismiss, modifier = Modifier.testTag("project_menu_sheet")) {
        SheetHeader(title = project.displayName(), onClose = onDismiss)
        SheetRow(
            label = stringResource(R.string.projects_action_edit),
            icon = Icons.Outlined.Edit,
            onClick = onEdit,
            modifier = Modifier.testTag("project_menu_edit"),
        )
        SheetRow(
            label = stringResource(R.string.projects_action_add_folder),
            icon = Icons.Outlined.CreateNewFolder,
            onClick = onAddFolder,
            modifier = Modifier.testTag("project_menu_add_folder"),
        )
        SheetRow(
            label =
                stringResource(
                    if (project.isArchived) R.string.projects_action_restore else R.string.projects_action_archive,
                ),
            icon = if (project.isArchived) Icons.Outlined.Restore else Icons.Outlined.Archive,
            onClick = onArchive,
            modifier = Modifier.testTag("project_menu_archive"),
        )
        TonalDivider()
        SheetRow(
            label = stringResource(R.string.action_delete),
            icon = Icons.Outlined.Delete,
            destructive = true,
            onClick = onDelete,
            modifier = Modifier.testTag("project_menu_delete"),
        )
    }
}

@Composable
private fun ProjectColorDot(color: String?) {
    val parsed = remember(color) { parseProjectColor(color) } ?: return
    Box(
        modifier =
            Modifier
                .padding(start = 4.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(parsed),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectEditorSheet(
    draft: ProjectDraft,
    isSaving: Boolean,
    error: String?,
    onSave: (ProjectDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val creating = draft.id == null
    var name by rememberSaveable(draft.id) { mutableStateOf(draft.name) }
    var description by rememberSaveable(draft.id) { mutableStateOf(draft.description) }
    var folder by rememberSaveable(draft.id) { mutableStateOf(draft.folder) }
    var color by rememberSaveable(draft.id) { mutableStateOf(draft.color) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("project_editor_sheet")
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.lg)
                    .padding(bottom = spacing.xl),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            SheetHeader(
                title =
                    stringResource(
                        if (creating) R.string.projects_action_new else R.string.projects_edit_title,
                    ),
                onClose = onDismiss,
                contentPadding = TonalDefaults.InsetSheetHeader,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.projects_field_name)) },
                singleLine = true,
                shape = TonalDefaults.FieldShape,
                modifier = Modifier.fillMaxWidth().testTag("project_name_field"),
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.projects_field_description)) },
                shape = TonalDefaults.FieldShape,
                modifier = Modifier.fillMaxWidth().testTag("project_description_field"),
            )
            if (creating) {
                OutlinedTextField(
                    value = folder,
                    onValueChange = { folder = it },
                    label = { Text(stringResource(R.string.projects_field_folder)) },
                    supportingText = { Text(stringResource(R.string.projects_field_folder_hint)) },
                    singleLine = true,
                    shape = TonalDefaults.FieldShape,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                    modifier = Modifier.fillMaxWidth().testTag("project_folder_field"),
                )
            }
            Text(stringResource(R.string.projects_field_color), style = MaterialTheme.typography.labelLarge)
            ColorSwatches(selected = color, onSelect = { color = it })
            if (error != null) {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("project_editor_error"),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Button(
                    onClick = {
                        onSave(draft.copy(name = name, description = description, folder = folder, color = color))
                    },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("project_save_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                    } else {
                        Text(stringResource(if (creating) R.string.projects_action_create else R.string.action_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatches(
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    val spacing = LocalSpacing.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        // "No color" first: a project without a color shows no accent anywhere.
        SwatchCell(
            selected = selected == null,
            label = stringResource(R.string.projects_color_none),
            onClick = { onSelect(null) },
        ) {
            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        PROJECT_SWATCHES.forEach { swatch ->
            val parsed = remember(swatch) { parseProjectColor(swatch) }
            SwatchCell(
                selected = selected == swatch,
                label = swatch,
                onClick = { onSelect(swatch) },
                fill = parsed,
            )
        }
    }
}

@Composable
private fun SwatchCell(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    fill: androidx.compose.ui.graphics.Color? = null,
    content: @Composable () -> Unit = {},
) {
    val ring = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier =
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .border(if (selected) 2.dp else 1.dp, ring, CircleShape)
                .let { if (fill != null) it.background(fill) else it }
                .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected && fill != null) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(18.dp),
            )
        } else {
            content()
        }
    }
}

@Composable
private fun AddFolderDialog(
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var path by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("add_folder_dialog"),
        title = { Text(stringResource(R.string.projects_action_add_folder)) },
        text = {
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                label = { Text(stringResource(R.string.projects_field_folder)) },
                supportingText = { Text(stringResource(R.string.projects_field_folder_hint)) },
                singleLine = true,
                shape = TonalDefaults.FieldShape,
                textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                modifier = Modifier.testTag("add_folder_path_field"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(path) },
                enabled = path.isNotBlank(),
                modifier = Modifier.testTag("add_folder_confirm"),
            ) {
                Text(stringResource(R.string.projects_action_add))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun ProjectInfo.displayName(): String = name.trim().ifEmpty { slug ?: id }
