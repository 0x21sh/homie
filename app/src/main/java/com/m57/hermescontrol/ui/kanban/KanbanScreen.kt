package com.m57.hermescontrol.ui.kanban

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.KanbanTaskDetailKey
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.AlertDialog
import com.m57.hermescontrol.applock.DropdownMenu
import com.m57.hermescontrol.applock.PrivateExposedDropdownMenu
import com.m57.hermescontrol.data.model.KanbanTask
import com.m57.hermescontrol.data.model.ManagedFileDelete
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.GatewayFileClient
import com.m57.hermescontrol.data.remote.GatewayFileResult
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.safeApiCall
import com.m57.hermescontrol.theme.AppDesign
import com.m57.hermescontrol.theme.LocalAppDesign
import com.m57.hermescontrol.theme.Spacing
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HapticBackHandler
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.NavIcon
import com.m57.hermescontrol.ui.common.SearchBar
import com.m57.hermescontrol.ui.common.SkeletonListState
import com.m57.hermescontrol.ui.common.ToastEffect
import com.m57.hermescontrol.ui.common.TonalDefaults
import com.m57.hermescontrol.ui.kanban.components.KanbanBoardPicker
import com.m57.hermescontrol.ui.kanban.components.KanbanBoardSettingsDialog
import com.m57.hermescontrol.ui.kanban.components.KanbanCreateTaskSheet
import com.m57.hermescontrol.ui.kanban.components.KanbanFilterSheet
import com.m57.hermescontrol.ui.kanban.components.KanbanLiveIndicator
import com.m57.hermescontrol.ui.kanban.components.KanbanOrchestrationDialog
import com.m57.hermescontrol.ui.kanban.components.KanbanQuickFilterChips
import com.m57.hermescontrol.ui.kanban.components.KanbanStatusChips
import com.m57.hermescontrol.ui.kanban.components.KanbanTaskCard
import com.m57.hermescontrol.ui.kanban.components.KanbanTaskSheet
import com.m57.hermescontrol.ui.kanban.components.kanbanColumnLabel
import com.m57.hermescontrol.ui.kanban.components.kanbanPairedButtonWidth
import com.m57.hermescontrol.ui.kanban.components.kanbanStatusIcon
import com.m57.hermescontrol.ui.kanban.components.kanbanStatusTabs
import com.m57.hermescontrol.util.StreamingUriRequestBody
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import kotlin.coroutines.coroutineContext
import com.m57.hermescontrol.ui.common.ExpressiveButton as Button
import com.m57.hermescontrol.ui.common.ExpressiveCircularProgressIndicator as CircularProgressIndicator
import com.m57.hermescontrol.ui.common.ExpressiveOutlinedButton as OutlinedButton
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton
import com.m57.hermescontrol.ui.common.HapticDropdownMenuItem as DropdownMenuItem

/** The board opens on the running tasks, like the desktop's focus. */
private const val START_STATUS = "running"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KanbanScreen(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    viewModel: KanbanViewModel = viewModel { KanbanViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val nowSeconds = rememberKanbanNowSeconds(state.tasks.any { it.status.equals("running", ignoreCase = true) })
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var query by rememberSaveable { mutableStateOf("") }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var selectedAssignee by remember { mutableStateOf<String?>(null) }
    var selectedTenant by remember { mutableStateOf<String?>(null) }
    var highPriorityOnly by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showWorkersDialog by remember { mutableStateOf(false) }

    val filteredTasks =
        remember(
            query,
            state.tasks,
            selectedAssignee,
            selectedTenant,
            state.selectedWorkflowTemplateId,
            state.selectedCurrentStepKey,
            highPriorityOnly,
        ) {
            filterKanbanBoardTasks(
                tasks = state.tasks,
                query = query,
                selectedAssignee = selectedAssignee,
                selectedTenant = selectedTenant,
                workflowTemplateId = state.selectedWorkflowTemplateId,
                currentStepKey = state.selectedCurrentStepKey,
                highPriorityOnly = highPriorityOnly,
            )
        }
    val tasksByStatus = remember(filteredTasks) { filteredTasks.groupBy { it.status.lowercase() } }
    val archiveLoaded = state.columns.any { it.name.equals("archived", ignoreCase = true) }
    // Chips follow the unfiltered board, so a search never removes the page under the user's finger.
    val tabs =
        remember(state.tasks, tasksByStatus, archiveLoaded) {
            val present = state.tasks.groupingBy { it.status.lowercase() }.eachCount()
            kanbanStatusTabs(present, archiveLoaded).map { tab ->
                if (tab.count == null) tab else tab.copy(count = tasksByStatus[tab.status]?.size ?: 0)
            }
        }
    val pagerState = rememberPagerState(tabs.indexOfFirst { it.status == START_STATUS }) { tabs.size }
    val currentTabs by rememberUpdatedState(tabs)

    fun showStatus(status: String) {
        val index = currentTabs.indexOfFirst { it.status == status }
        if (index >= 0) coroutineScope.launch { pagerState.animateScrollToPage(index) }
    }

    var showAddTaskSheet by remember { mutableStateOf(false) }
    var confirmTarget by remember { mutableStateOf<Pair<KanbanTask, KanbanTaskAction>?>(null) }
    var summaryTarget by remember { mutableStateOf<KanbanTask?>(null) }

    // Multi-select & Bulk operations state
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedTaskIds by remember { mutableStateOf(setOf<String>()) }
    var showBulkMoveDialog by remember { mutableStateOf(false) }
    var showBulkCompleteDialog by remember { mutableStateOf(false) }
    var showBulkAssignDialog by remember { mutableStateOf(false) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }
    var showBulkArchiveDialog by remember { mutableStateOf(false) }

    // Board management dialogs
    var showBoardMenu by remember { mutableStateOf(false) }
    var showCreateBoardDialog by remember { mutableStateOf(false) }
    var showBoardSettingsDialog by remember { mutableStateOf(false) }
    var showDeleteBoardDialog by remember { mutableStateOf(false) }
    var showOrchestrationDialog by remember { mutableStateOf(false) }

    fun endSelection() {
        isMultiSelectMode = false
        selectedTaskIds = emptySet()
    }

    fun afterBulk(failed: Set<String>) {
        selectedTaskIds = failed
        if (failed.isEmpty()) isMultiSelectMode = false
    }

    fun toggleSelection(taskId: String) {
        selectedTaskIds = if (taskId in selectedTaskIds) selectedTaskIds - taskId else selectedTaskIds + taskId
        isMultiSelectMode = selectedTaskIds.isNotEmpty()
    }

    fun closeSearch() {
        showSearch = false
        query = ""
    }

    fun requestAction(
        task: KanbanTask,
        action: KanbanTaskAction,
    ) {
        when {
            action.needsSummary -> {
                summaryTarget = task
            }

            action.needsConfirm -> {
                confirmTarget = task to action
            }

            else -> {
                // The sheet covers the snackbar with the undo action, so it closes with the move.
                viewModel.closeTaskSheet()
                viewModel.moveTask(task, action)
            }
        }
    }

    // Board Transfer (Export / Import)
    var pendingExportPath by rememberPendingKanbanExportPath()

    val exportLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/gzip"),
        ) { uri ->
            if (uri != null) {
                coroutineScope.launch {
                    try {
                        val cachedFile = File(checkNotNull(pendingExportPath) { "No pending board export" })
                        withContext(Dispatchers.IO) {
                            check(cachedFile.isFile) { "Cached board export is missing; export the board again" }
                            context.contentResolver.openOutputStream(uri)?.use { output ->
                                cachedFile.inputStream().use { input ->
                                    input.copyTo(output)
                                }
                            } ?: error("Unable to open selected destination")
                        }
                        viewModel.showToast("Board exported successfully")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        viewModel.showToast("Failed to save export: ${e.message}")
                    } finally {
                        pendingExportPath = null
                    }
                }
            }
        }

    val importLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri: Uri? ->
            if (uri != null) {
                coroutineScope.launch {
                    try {
                        var fileName = "board.tar.gz"
                        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIndex != -1 && cursor.moveToFirst()) {
                                fileName = cursor.getString(nameIndex) ?: "board.tar.gz"
                            }
                        }

                        val contentLength =
                            context.contentResolver
                                .query(
                                    uri,
                                    arrayOf(OpenableColumns.SIZE),
                                    null,
                                    null,
                                    null,
                                )?.use { cursor ->
                                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                                    if (sizeIndex != -1 && cursor.moveToFirst() && !cursor.isNull(sizeIndex)) {
                                        cursor.getLong(sizeIndex).takeIf { it >= 0L } ?: -1L
                                    } else {
                                        -1L
                                    }
                                } ?: -1L
                        val targetPath = "kanban-imports/$fileName"
                        val pathBody = targetPath.toRequestBody("text/plain".toMediaTypeOrNull())
                        val overwriteBody = "true".toRequestBody("text/plain".toMediaTypeOrNull())
                        val requestBody =
                            StreamingUriRequestBody(
                                contentResolver = context.contentResolver,
                                uri = uri,
                                contentType = "application/gzip".toMediaTypeOrNull(),
                                contentLength = contentLength,
                            )
                        val filePart = MultipartBody.Part.createFormData("file", fileName, requestBody)
                        // Retrofit streams the body on OkHttp's worker; avoid losing a confirmed
                        // response to withContext's prompt cancellation on the return hop (#1137).
                        val uploadResult =
                            safeApiCall {
                                ApiClient.hermesApi.uploadManagedFileStream(pathBody, overwriteBody, filePart)
                            }
                        when (uploadResult) {
                            is NetworkResult.Success -> {
                                val serverPath =
                                    uploadResult.data.entry?.path ?: uploadResult.data.path ?: targetPath
                                withKanbanImportCleanup(
                                    cleanup = {
                                        val response =
                                            ApiClient.hermesApi.deleteManagedFile(
                                                ManagedFileDelete(serverPath),
                                            )
                                        check(
                                            response.isSuccessful,
                                        ) { "Archive cleanup failed (HTTP ${response.code()})" }
                                    },
                                    onCleanupFailure = {
                                        viewModel.showToast("Temporary import archive cleanup failed: ${it.message}")
                                    },
                                ) {
                                    val importResult = viewModel.importBoard(serverPath)
                                    coroutineContext.ensureActive()
                                    when (importResult) {
                                        is NetworkResult.Success -> {
                                            val res = importResult.data
                                            var msg = "Board '${res.name}' imported"
                                            if (res.renamed) msg += " (as ${res.board})"
                                            viewModel.showToast(msg)
                                            viewModel.loadBoards()
                                        }

                                        is NetworkResult.Failure -> {
                                            viewModel.showToast("Import failed: ${importResult.error.message}")
                                        }
                                    }
                                }
                            }

                            is NetworkResult.Failure -> {
                                coroutineContext.ensureActive()
                                viewModel.showToast("Failed to upload archive: ${uploadResult.error.message}")
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        viewModel.showToast("Import failed: ${e.message}")
                    }
                }
            }
        }

    LaunchedEffect(state.tasks) {
        val existingIds = state.tasks.map { it.id }.toSet()
        selectedTaskIds = selectedTaskIds.intersect(existingIds)
    }

    LaunchedEffect(Unit) {
        viewModel.loadBoards()
    }

    // The server only sends archived tasks on request; opening the page asks for them.
    val settledStatus = tabs.getOrNull(pagerState.settledPage)?.status
    LaunchedEffect(settledStatus, state.selectedBoard?.id) {
        if (settledStatus == "archived" && !state.includeArchived) viewModel.setIncludeArchived(true)
    }

    ToastEffect(toastMessage = state.toastMessage, onClearToast = viewModel::clearToast)

    state.notice?.let { notice ->
        val message = kanbanNoticeText(notice)
        val undoLabel = stringResource(R.string.kanban_undo)
        LaunchedEffect(notice.id) {
            if (notice.kind == KanbanNoticeKind.CREATED) showStatus(notice.status)
            val canUndo = notice.undo.isNotEmpty()
            val result =
                snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = undoLabel.takeIf { canUndo },
                    duration = if (canUndo) SnackbarDuration.Long else SnackbarDuration.Short,
                )
            viewModel.clearNotice(notice.id)
            if (result == SnackbarResult.ActionPerformed) viewModel.undoMove(notice)
        }
    }

    HapticBackHandler(enabled = showSearch && !isMultiSelectMode) { closeSearch() }
    HapticBackHandler(enabled = isMultiSelectMode) { endSelection() }

    HermesScaffold(
        modifier = modifier,
        title = {
            Text(
                stringResource(R.string.kanban_screen_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = onBack?.let { NavIcon.Back(it) },
        // Horizontal swipes belong to the status pager.
        pinTopBar = true,
        actions = {
            val scheme = MaterialTheme.colorScheme
            HermesIconButton(
                imageVector = Icons.Default.Search,
                label =
                    stringResource(if (showSearch) R.string.content_desc_clear_search else R.string.kanban_search),
                onClick = { if (showSearch) closeSearch() else showSearch = true },
                tint = if (showSearch) scheme.onPrimaryContainer else scheme.onSurface,
                modifier =
                    Modifier
                        .testTag("kanban_search_toggle")
                        .then(if (showSearch) Modifier.background(scheme.primaryContainer, CircleShape) else Modifier),
            )
            if (LocalAppDesign.current == com.m57.hermescontrol.theme.AppDesign.CLASSIC) {
                HermesIconButton(
                    imageVector = Icons.Default.Add,
                    label = stringResource(R.string.kanban_new_task),
                    onClick = { showAddTaskSheet = true },
                    enabled = state.selectedBoard != null,
                    modifier = Modifier.testTag("kanban_add_task"),
                )
            } else {
                val toggleBackground =
                    if (isMultiSelectMode) {
                        Modifier.background(scheme.primaryContainer, CircleShape)
                    } else {
                        Modifier
                    }
                HermesIconButton(
                    imageVector = Icons.Default.Checklist,
                    label = stringResource(R.string.kanban_select_multiple),
                    onClick = { if (isMultiSelectMode) endSelection() else isMultiSelectMode = true },
                    enabled = state.selectedBoard != null && state.tasks.isNotEmpty(),
                    tint = if (isMultiSelectMode) scheme.onPrimaryContainer else scheme.onSurface,
                    modifier = Modifier.testTag("kanban_multi_select_toggle").then(toggleBackground),
                )
            }
        },
    ) { _ ->
        when {
            state.isLoading && state.boards.isEmpty() -> {
                SkeletonListState()
            }

            state.errorMessage != null && state.boards.isEmpty() -> {
                ErrorState(
                    message = state.errorMessage ?: "",
                    onRetry = { viewModel.loadBoards() },
                )
            }

            else -> {
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            modifier = Modifier.fillMaxWidth().padding(start = Spacing.lg, end = 4.dp),
                        ) {
                            Box(Modifier.weight(1f)) {
                                if (state.boards.isNotEmpty()) {
                                    KanbanBoardPicker(
                                        boards = state.boards,
                                        selected = state.selectedBoard,
                                        onSelect = { board ->
                                            endSelection()
                                            selectedAssignee = null
                                            selectedTenant = null
                                            viewModel.selectBoard(board)
                                        },
                                    )
                                }
                            }
                            if (state.selectedBoard != null) KanbanLiveIndicator(state.streamState)
                            Box {
                                HermesIconButton(
                                    imageVector = Icons.Default.MoreVert,
                                    label = stringResource(R.string.kanban_board_options),
                                    onClick = { showBoardMenu = true },
                                    modifier = Modifier.testTag("kanban_board_menu"),
                                )
                                DropdownMenu(
                                    expanded = showBoardMenu,
                                    onDismissRequest = { showBoardMenu = false },
                                ) {
                                    val item: @Composable (Int, () -> Unit) -> Unit = { label, action ->
                                        DropdownMenuItem(
                                            text = { Text(stringResource(label)) },
                                            onClick = {
                                                showBoardMenu = false
                                                action()
                                            },
                                        )
                                    }
                                    if (state.selectedBoard != null) {
                                        item(R.string.kanban_filters) { showFilterSheet = true }
                                        item(R.string.kanban_select_multiple) { isMultiSelectMode = true }
                                    }
                                    item(R.string.kanban_refresh) { viewModel.loadBoards(isRefresh = true) }
                                    HorizontalDivider()
                                    item(R.string.kanban_new_board) { showCreateBoardDialog = true }
                                    if (state.selectedBoard != null) {
                                        item(R.string.kanban_active_workers) {
                                            showWorkersDialog = true
                                            viewModel.loadActiveWorkers()
                                        }
                                        item(R.string.kanban_board_settings) { showBoardSettingsDialog = true }
                                        if (state.boards.size > 1 &&
                                            !state.selectedBoard?.id.equals("default", ignoreCase = true)
                                        ) {
                                            item(R.string.kanban_archive_board) { showDeleteBoardDialog = true }
                                        }
                                        item(R.string.kanban_export_board) {
                                            state.selectedBoard?.let { b ->
                                                coroutineScope.launch {
                                                    when (val res = viewModel.exportBoard(b.id)) {
                                                        is NetworkResult.Success -> {
                                                            val download =
                                                                GatewayFileClient.fetch(
                                                                    res.data.archive,
                                                                    context.cacheDir,
                                                                )
                                                            if (download is GatewayFileResult.Success) {
                                                                pendingExportPath = download.file.cacheFile.absolutePath
                                                                exportLauncher.launch("${b.slug}.tar.gz")
                                                            } else {
                                                                viewModel.showToast("Failed to download board export")
                                                            }
                                                        }

                                                        is NetworkResult.Failure -> {
                                                            viewModel.showToast("Export failed: ${res.error.message}")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    item(R.string.kanban_import_board) {
                                        importLauncher.launch(
                                            arrayOf(
                                                "application/gzip",
                                                "application/x-gzip",
                                                "application/octet-stream",
                                                "*/*",
                                            ),
                                        )
                                    }
                                    item(R.string.kanban_orchestration_settings) { showOrchestrationDialog = true }
                                }
                            }
                        }

                        if (showSearch) {
                            val focusRequester = remember { FocusRequester() }
                            LaunchedEffect(Unit) { focusRequester.requestFocus() }
                            SearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = stringResource(R.string.kanban_search_tasks),
                                modifier =
                                    Modifier
                                        .padding(horizontal = Spacing.lg)
                                        .padding(bottom = Spacing.sm)
                                        .focusRequester(focusRequester)
                                        .testTag("kanban_search_field"),
                            )
                        }

                        when {
                            state.selectedBoard == null -> {
                                EmptyState(title = stringResource(R.string.kanban_no_boards))
                            }

                            state.errorMessage != null -> {
                                ErrorState(
                                    message = state.errorMessage ?: "",
                                    onRetry = { viewModel.loadBoards() },
                                )
                            }

                            state.columns.isEmpty() && state.isLoading -> {
                                SkeletonListState()
                            }

                            state.columns.isEmpty() -> {
                                EmptyState(title = stringResource(R.string.kanban_no_columns))
                            }

                            else -> {
                                val sheetFiltersActive =
                                    selectedAssignee != null ||
                                        selectedTenant != null ||
                                        state.selectedWorkflowTemplateId != null ||
                                        state.selectedCurrentStepKey != null
                                val anyFilterActive = sheetFiltersActive || highPriorityOnly || query.isNotBlank()
                                val classic = LocalAppDesign.current == com.m57.hermescontrol.theme.AppDesign.CLASSIC
                                if (!classic) {
                                    KanbanQuickFilterChips(
                                        totalCount = state.tasks.size,
                                        highPriorityOnly = highPriorityOnly,
                                        sheetFiltersActive = sheetFiltersActive,
                                        anyFilterActive = anyFilterActive,
                                        canCreate = state.selectedBoard != null,
                                        onShowAll = {
                                            selectedAssignee = null
                                            selectedTenant = null
                                            highPriorityOnly = false
                                            viewModel.setWorkflowFilters(null, null)
                                            if (showSearch) closeSearch()
                                        },
                                        onToggleHighPriority = { highPriorityOnly = !highPriorityOnly },
                                        onOpenFilters = { showFilterSheet = true },
                                        onNewTask = { showAddTaskSheet = true },
                                    )
                                }
                                KanbanStatusChips(
                                    tabs = tabs,
                                    selectedIndex = pagerState.targetPage.coerceIn(tabs.indices),
                                    onSelect = { showStatus(tabs[it].status) },
                                )
                                if (classic && sheetFiltersActive) {
                                    TextButton(
                                        onClick = {
                                            selectedAssignee = null
                                            selectedTenant = null
                                            viewModel.setWorkflowFilters(null, null)
                                        },
                                        modifier = Modifier.padding(horizontal = Spacing.sm).heightIn(min = 48.dp),
                                    ) { Text(stringResource(R.string.kanban_reset_filters)) }
                                }
                                PullToRefreshBox(
                                    isRefreshing = state.isLoading,
                                    onRefresh = { viewModel.loadBoards(isRefresh = true) },
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                ) {
                                    HorizontalPager(
                                        state = pagerState,
                                        key = { tabs.getOrNull(it)?.status ?: it },
                                        modifier = Modifier.fillMaxSize().testTag("kanban_pager"),
                                    ) { page ->
                                        val status = tabs.getOrNull(page)?.status ?: return@HorizontalPager
                                        KanbanStatusPage(
                                            status = status,
                                            tasks = tasksByStatus[status].orEmpty(),
                                            isLoading = status == "archived" && !archiveLoaded && state.includeArchived,
                                            isFiltered = anyFilterActive,
                                            groupByAssignee = status == "running" && state.groupRunning,
                                        ) { task ->
                                            KanbanTaskCard(
                                                task = task,
                                                nowSeconds = nowSeconds,
                                                defaultAssignee = state.orchestration?.resolvedDefaultAssignee,
                                                isSelected = isMultiSelectMode && task.id in selectedTaskIds,
                                                selectionMode = isMultiSelectMode,
                                                isBusy = task.id in state.operatingTaskIds,
                                                onClick = {
                                                    if (isMultiSelectMode) {
                                                        toggleSelection(task.id)
                                                    } else {
                                                        viewModel.loadTaskSheet(task.id)
                                                    }
                                                },
                                                onLongClick = { toggleSelection(task.id) },
                                                onAction = { requestAction(task, it) },
                                            )
                                        }
                                    }
                                    // Inside the page, so it never covers the selection bar.
                                    SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
                                }
                                if (isMultiSelectMode) {
                                    val pageIds =
                                        tasksByStatus[settledStatus].orEmpty().map { it.id }.toSet()
                                    KanbanSelectionBar(
                                        count = selectedTaskIds.size,
                                        onReady = {
                                            viewModel.bulkMove(
                                                selectedTaskIds.toList(),
                                                "ready",
                                                onComplete = ::afterBulk,
                                            )
                                        },
                                        onArchive = { showBulkArchiveDialog = true },
                                        onClose = ::endSelection,
                                        onSelectAll = { selectedTaskIds = selectedTaskIds + pageIds },
                                        onMove = { showBulkMoveDialog = true },
                                        onAssign = { showBulkAssignDialog = true },
                                        onUnassign = {
                                            viewModel.bulkAssign(selectedTaskIds.toList(), null, ::afterBulk)
                                        },
                                        onDelete = { showBulkDeleteDialog = true },
                                    )
                                }
                            }
                        }
                    }

                    if (showAddTaskSheet) {
                        KanbanCreateTaskSheet(
                            defaultColumn = settledStatus.orEmpty(),
                            profiles = state.profiles,
                            existingTasks = state.tasks,
                            isCreating = state.isCreatingTask,
                            defaultAssignee = state.orchestration?.resolvedDefaultAssignee,
                            boardDefaultWorkspaceKind = state.selectedBoard?.defaultWorkspaceKind,
                            boardDefaultWorkdir = state.selectedBoard?.defaultWorkdir,
                            modelProviders = state.modelProviders,
                            pinnedModels = state.pinnedModels,
                            onEstimate = viewModel::estimateNewTask,
                            onDismiss = { showAddTaskSheet = false },
                            onConfirm = { body, targetStatus ->
                                viewModel.createTask(body, targetStatus)
                                showAddTaskSheet = false
                            },
                        )
                    }

                    state.taskSheet?.let { sheet ->
                        val task = state.tasks.firstOrNull { it.id == sheet.taskId }
                        if (task != null) {
                            // Live updates and reassignments add history entries.
                            var seen by remember(task.id) { mutableStateOf(task.status to task.assignee) }
                            LaunchedEffect(task.status, task.assignee) {
                                val now = task.status to task.assignee
                                if (seen != now) {
                                    seen = now
                                    viewModel.loadTaskSheet(task.id)
                                }
                            }
                            KanbanTaskSheet(
                                task = task,
                                sheet = sheet,
                                profiles = state.profiles.map { it.name },
                                isBusy = task.id in state.operatingTaskIds,
                                nowSeconds = nowSeconds,
                                onAction = { requestAction(task, it) },
                                onAssign = { viewModel.assignTask(task.id, it) },
                                onOpenDetails = {
                                    viewModel.closeTaskSheet()
                                    state.selectedBoard?.let { board ->
                                        NavigationController.navigateTo(
                                            KanbanTaskDetailKey(boardSlug = board.id, taskId = task.id),
                                        )
                                    }
                                },
                                onDismiss = viewModel::closeTaskSheet,
                            )
                        }
                    }

                    confirmTarget?.let { (task, action) ->
                        val run: (String?) -> Unit = { reason ->
                            confirmTarget = null
                            viewModel.closeTaskSheet()
                            viewModel.moveTask(task, action, blockReason = reason)
                        }
                        if (action == KanbanTaskAction.BLOCK) {
                            BlockTaskDialog(onConfirm = run, onDismiss = { confirmTarget = null })
                        } else {
                            ArchiveDialog(
                                message = stringResource(R.string.kanban_confirm_archive),
                                onConfirm = { run(null) },
                                onDismiss = { confirmTarget = null },
                            )
                        }
                    }

                    summaryTarget?.let { task ->
                        CompleteTaskDialog(
                            onConfirm = { summary ->
                                summaryTarget = null
                                viewModel.closeTaskSheet()
                                viewModel.moveTask(task, KanbanTaskAction.COMPLETE, summary)
                            },
                            onDismiss = { summaryTarget = null },
                        )
                    }

                    if (showBulkArchiveDialog) {
                        val count = selectedTaskIds.size
                        ArchiveDialog(
                            message = pluralStringResource(R.plurals.kanban_bulk_archive_message, count, count),
                            onConfirm = {
                                showBulkArchiveDialog = false
                                viewModel.bulkArchive(selectedTaskIds.toList(), ::afterBulk)
                            },
                            onDismiss = { showBulkArchiveDialog = false },
                        )
                    }

                    if (showFilterSheet) {
                        val assignees =
                            remember(state.tasks) {
                                state.tasks
                                    .mapNotNull { it.assignee }
                                    .distinct()
                                    .sorted()
                            }
                        val tenants =
                            remember(state.tasks) {
                                state.tasks
                                    .mapNotNull { it.tenant }
                                    .distinct()
                                    .sorted()
                            }
                        KanbanFilterSheet(
                            assignees = assignees,
                            tenants = tenants,
                            selectedAssignee = selectedAssignee,
                            selectedTenant = selectedTenant,
                            workflowTemplateIds =
                                state.tasks
                                    .mapNotNull { it.workflowTemplateId }
                                    .distinct()
                                    .sorted(),
                            currentStepKeys =
                                state.tasks
                                    .mapNotNull { it.currentStepKey }
                                    .distinct()
                                    .sorted(),
                            selectedWorkflowTemplateId = state.selectedWorkflowTemplateId,
                            selectedCurrentStepKey = state.selectedCurrentStepKey,
                            includeArchived = state.includeArchived,
                            groupRunning = state.groupRunning,
                            onSelectAssignee = { selectedAssignee = it },
                            onSelectTenant = { selectedTenant = it },
                            onSelectWorkflowFilters = viewModel::setWorkflowFilters,
                            onToggleIncludeArchived = viewModel::setIncludeArchived,
                            onToggleGroupRunning = viewModel::setGroupRunning,
                            onClearFilters = {
                                selectedAssignee = null
                                selectedTenant = null
                                viewModel.setIncludeArchived(false)
                                viewModel.setGroupRunning(false)
                                viewModel.setWorkflowFilters(null, null)
                            },
                            onDismiss = { showFilterSheet = false },
                        )
                    }

                    if (showBulkMoveDialog) {
                        val writableMoveColumns =
                            remember(state.columns) {
                                state.columns.filter { KanbanStatusConstraints.isUserWritableTarget(it.name) }
                            }
                        AlertDialog(
                            onDismissRequest = { showBulkMoveDialog = false },
                            title = { Text(stringResource(R.string.kanban_move_tasks, selectedTaskIds.size)) },
                            text = {
                                Column {
                                    writableMoveColumns.forEach { col ->
                                        TextButton(
                                            onClick = {
                                                if (col.name.equals("done", ignoreCase = true)) {
                                                    showBulkCompleteDialog = true
                                                } else {
                                                    viewModel.bulkMove(selectedTaskIds.toList(), col.name) { failed ->
                                                        selectedTaskIds = failed
                                                        if (failed.isEmpty()) isMultiSelectMode = false
                                                    }
                                                }
                                                showBulkMoveDialog = false
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(kanbanColumnLabel(col.name), modifier = Modifier.fillMaxWidth())
                                        }
                                    }
                                }
                            },
                            confirmButton = {},
                            dismissButton = {
                                TextButton(onClick = { showBulkMoveDialog = false }) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    }

                    if (showBulkCompleteDialog) {
                        BulkCompleteTasksDialog(
                            taskCount = selectedTaskIds.size,
                            onConfirm = { summary ->
                                viewModel.bulkMove(
                                    taskIds = selectedTaskIds.toList(),
                                    targetStatus = "done",
                                    summary = summary,
                                ) { failed ->
                                    selectedTaskIds = failed
                                    if (failed.isEmpty()) isMultiSelectMode = false
                                }
                                showBulkCompleteDialog = false
                            },
                            onDismiss = { showBulkCompleteDialog = false },
                        )
                    }

                    if (showBulkAssignDialog) {
                        AlertDialog(
                            onDismissRequest = { showBulkAssignDialog = false },
                            title = { Text(stringResource(R.string.kanban_bulk_assign)) },
                            text = {
                                Column {
                                    state.profiles.forEach { profile ->
                                        TextButton(
                                            onClick = {
                                                viewModel.bulkAssign(selectedTaskIds.toList(), profile.name) { failed ->
                                                    selectedTaskIds = failed
                                                    if (failed.isEmpty()) isMultiSelectMode = false
                                                }
                                                showBulkAssignDialog = false
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(profile.name, modifier = Modifier.fillMaxWidth())
                                        }
                                    }
                                }
                            },
                            confirmButton = {},
                            dismissButton = {
                                TextButton(onClick = { showBulkAssignDialog = false }) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    }

                    if (showBulkDeleteDialog) {
                        AlertDialog(
                            onDismissRequest = { showBulkDeleteDialog = false },
                            title = { Text(stringResource(R.string.kanban_bulk_delete)) },
                            text = {
                                Text(stringResource(R.string.kanban_bulk_delete_confirm, selectedTaskIds.size))
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        viewModel.bulkDelete(selectedTaskIds.toList()) { failed ->
                                            selectedTaskIds = failed
                                            if (failed.isEmpty()) isMultiSelectMode = false
                                        }
                                        showBulkDeleteDialog = false
                                    },
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                        ),
                                ) {
                                    Text(stringResource(R.string.kanban_bulk_delete))
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showBulkDeleteDialog = false }) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    }

                    if (showCreateBoardDialog) {
                        var boardSlug by remember { mutableStateOf("") }
                        var boardName by remember { mutableStateOf("") }
                        var boardDesc by remember { mutableStateOf("") }
                        var selectedProjId by remember { mutableStateOf<String?>(null) }
                        var projectDropdownExpanded by remember { mutableStateOf(false) }

                        AlertDialog(
                            onDismissRequest = { showCreateBoardDialog = false },
                            title = { Text(stringResource(R.string.kanban_create_new_board)) },
                            text = {
                                Column {
                                    OutlinedTextField(
                                        value = boardSlug,
                                        onValueChange = { boardSlug = it },
                                        label = { Text(stringResource(R.string.kanban_slug)) },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = boardName,
                                        onValueChange = { boardName = it },
                                        label = { Text(stringResource(R.string.kanban_display_name)) },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = boardDesc,
                                        onValueChange = { boardDesc = it },
                                        label = { Text(stringResource(R.string.kanban_description)) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    ExposedDropdownMenuBox(
                                        expanded = projectDropdownExpanded,
                                        onExpandedChange = { projectDropdownExpanded = it },
                                    ) {
                                        val displayProj =
                                            state.projects.find { it.id == selectedProjId }?.name
                                                ?: stringResource(R.string.kanban_no_project)
                                        OutlinedTextField(
                                            value = displayProj,
                                            onValueChange = {},
                                            readOnly = true,
                                            label = { Text(stringResource(R.string.kanban_project)) },
                                            trailingIcon = {
                                                ExposedDropdownMenuDefaults.TrailingIcon(
                                                    expanded = projectDropdownExpanded,
                                                )
                                            },
                                            modifier =
                                                Modifier
                                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                                    .fillMaxWidth(),
                                        )
                                        PrivateExposedDropdownMenu(
                                            expanded = projectDropdownExpanded,
                                            onDismissRequest = { projectDropdownExpanded = false },
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.kanban_no_project)) },
                                                onClick = {
                                                    selectedProjId = null
                                                    projectDropdownExpanded = false
                                                },
                                            )
                                            state.projects.forEach { proj ->
                                                DropdownMenuItem(
                                                    text = { Text(proj.name) },
                                                    onClick = {
                                                        selectedProjId = proj.id
                                                        projectDropdownExpanded = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        if (boardSlug.isNotBlank()) {
                                            viewModel.createBoard(
                                                slug = boardSlug.trim(),
                                                name = boardName.trim().ifBlank { null },
                                                description = boardDesc.trim().ifBlank { null },
                                                projectId = selectedProjId,
                                            )
                                            showCreateBoardDialog = false
                                        }
                                    },
                                    enabled = boardSlug.isNotBlank(),
                                ) {
                                    Text(stringResource(R.string.action_add))
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showCreateBoardDialog = false }) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    }

                    if (showBoardSettingsDialog && state.selectedBoard != null) {
                        KanbanBoardSettingsDialog(
                            board = state.selectedBoard!!,
                            projects = state.projects,
                            onSave = { body ->
                                state.selectedBoard?.let { b ->
                                    viewModel.updateBoard(b.id, body)
                                }
                            },
                            onDismiss = { showBoardSettingsDialog = false },
                        )
                    }

                    if (showOrchestrationDialog) {
                        KanbanOrchestrationDialog(
                            settings = state.orchestration,
                            profiles = state.profiles,
                            onSaveSettings = viewModel::updateOrchestration,
                            onSaveProfileDescription = viewModel::updateProfileDescription,
                            onAutoDescribe = viewModel::autoDescribeProfile,
                            onDismiss = { showOrchestrationDialog = false },
                        )
                    }

                    if (showWorkersDialog) {
                        AlertDialog(
                            onDismissRequest = { showWorkersDialog = false },
                            title = { Text(stringResource(R.string.kanban_active_workers)) },
                            text = {
                                if (state.isLoadingWorkers) {
                                    CircularProgressIndicator()
                                } else if (state.activeWorkers.isEmpty()) {
                                    Text(stringResource(R.string.kanban_no_active_workers))
                                } else {
                                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                                        items(state.activeWorkers, key = { it.runId }) { worker ->
                                            Text(
                                                "${worker.taskTitle} · ${worker.profile ?: worker.taskAssignee.orEmpty()}",
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            val board = state.selectedBoard ?: return@clickable
                                                            showWorkersDialog = false
                                                            NavigationController.navigateTo(
                                                                KanbanTaskDetailKey(
                                                                    boardSlug = board.id,
                                                                    taskId = worker.taskId,
                                                                ),
                                                            )
                                                        }.padding(vertical = 8.dp),
                                            )
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showWorkersDialog = false }) {
                                    Text(stringResource(R.string.action_close))
                                }
                            },
                        )
                    }

                    if (showDeleteBoardDialog && state.selectedBoard != null) {
                        AlertDialog(
                            onDismissRequest = { showDeleteBoardDialog = false },
                            title = { Text(stringResource(R.string.kanban_archive_board)) },
                            text = {
                                Text(
                                    stringResource(
                                        R.string.kanban_archive_board_confirm,
                                        state.selectedBoard?.displayName.orEmpty(),
                                    ),
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        state.selectedBoard?.let { board ->
                                            viewModel.deleteBoard(board.id)
                                        }
                                        showDeleteBoardDialog = false
                                    },
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                        ),
                                ) {
                                    Text(stringResource(R.string.kanban_action_archive))
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDeleteBoardDialog = false }) {
                                    Text(stringResource(R.string.action_cancel))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/** One full-width status column. */
@Composable
private fun KanbanStatusPage(
    status: String,
    tasks: List<KanbanTask>,
    isLoading: Boolean,
    isFiltered: Boolean,
    groupByAssignee: Boolean,
    card: @Composable (KanbanTask) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xl),
        modifier = Modifier.fillMaxSize().testTag("kanban_page_$status"),
    ) {
        when {
            isLoading -> {
                item {
                    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            tasks.isEmpty() -> {
                item {
                    EmptyState(
                        title =
                            stringResource(
                                if (isFiltered) R.string.kanban_empty_search else R.string.kanban_empty_column,
                            ),
                        subtitle = kanbanColumnLabel(status),
                        icon = kanbanStatusIcon(status),
                        modifier = Modifier.fillParentMaxHeight(),
                    )
                }
            }

            groupByAssignee -> {
                KanbanLaneGrouping.groupRunningTasks(tasks).forEach { group ->
                    item(key = "group_${group.assignee.orEmpty()}") {
                        val name = group.assignee ?: stringResource(R.string.kanban_unassigned_group)
                        Text(
                            text = "$name (${group.tasks.size})",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(top = Spacing.sm).semantics { heading() },
                        )
                    }
                    items(group.tasks, key = { it.id }) { card(it) }
                }
            }

            else -> {
                items(tasks, key = { it.id }) { card(it) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KanbanSelectionBar(
    count: Int,
    onReady: () -> Unit,
    onArchive: () -> Unit,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onMove: () -> Unit,
    onAssign: () -> Unit,
    onUnassign: () -> Unit,
    onDelete: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    val enabled = count > 0
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = TonalDefaults.SheetShape,
        modifier = Modifier.fillMaxWidth().testTag("kanban_selection_bar"),
    ) {
        Column(Modifier.padding(start = Spacing.lg, end = Spacing.sm, bottom = Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = pluralStringResource(R.plurals.kanban_selected_count, count, count),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                )
                Box {
                    HermesIconButton(
                        imageVector = Icons.Default.MoreVert,
                        label = stringResource(R.string.kanban_more_actions),
                        onClick = { showMenu = true },
                    )
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        val item: @Composable (Int, Boolean, () -> Unit) -> Unit = { label, active, action ->
                            DropdownMenuItem(
                                text = { Text(stringResource(label)) },
                                enabled = active,
                                onClick = {
                                    showMenu = false
                                    action()
                                },
                            )
                        }
                        item(R.string.kanban_select_all, true, onSelectAll)
                        item(R.string.kanban_move, enabled, onMove)
                        item(R.string.kanban_bulk_assign, enabled, onAssign)
                        item(R.string.kanban_bulk_unassign, enabled, onUnassign)
                        item(R.string.kanban_bulk_delete, enabled, onDelete)
                    }
                }
                HermesIconButton(
                    imageVector = Icons.Default.Close,
                    label = stringResource(R.string.kanban_close_multi_select),
                    onClick = onClose,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier.fillMaxWidth().padding(end = Spacing.sm),
            ) {
                Button(
                    onClick = onReady,
                    enabled = enabled,
                    modifier = kanbanPairedButtonWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.kanban_action_ready), maxLines = 1) }
                OutlinedButton(
                    onClick = onArchive,
                    enabled = enabled,
                    modifier = kanbanPairedButtonWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.kanban_action_archive), maxLines = 1) }
            }
        }
    }
}

@Composable
private fun kanbanNoticeText(notice: KanbanNotice): String {
    val status = kanbanColumnLabel(notice.status)
    return when {
        notice.kind == KanbanNoticeKind.CREATED -> {
            stringResource(R.string.kanban_notice_created)
        }

        notice.kind == KanbanNoticeKind.REVERTED -> {
            pluralStringResource(R.plurals.kanban_notice_reverted, notice.count, notice.count, status)
        }

        notice.status.equals("archived", ignoreCase = true) -> {
            pluralStringResource(R.plurals.kanban_notice_archived, notice.count, notice.count)
        }

        else -> {
            pluralStringResource(R.plurals.kanban_notice_moved, notice.count, notice.count, status)
        }
    }
}

@Composable
private fun ArchiveDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.kanban_archive_title)) },
        text = { Text(message) },
        confirmButton = {
            Button(onClick = onConfirm) { Text(stringResource(R.string.kanban_action_archive)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun BlockTaskDialog(
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.kanban_block_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(stringResource(R.string.kanban_confirm_blocked))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.kanban_block_reason_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(reason.trim().ifBlank { null }) }) {
                Text(stringResource(R.string.kanban_action_block))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun CompleteTaskDialog(
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var summary by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.kanban_complete_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text(stringResource(R.string.kanban_complete_summary_label)) },
                    placeholder = { Text(stringResource(R.string.kanban_complete_summary_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(summary.trim().ifBlank { null }) }) {
                Text(stringResource(R.string.kanban_action_complete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun BulkCompleteTasksDialog(
    taskCount: Int,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var summary by remember { mutableStateOf("") }
    val trimmedSummary = summary.trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.kanban_bulk_complete_title, taskCount)) },
        text = {
            OutlinedTextField(
                value = summary,
                onValueChange = { summary = it },
                label = { Text(stringResource(R.string.kanban_complete_summary_label)) },
                placeholder = { Text(stringResource(R.string.kanban_complete_summary_hint)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(trimmedSummary) },
                enabled = trimmedSummary.isNotEmpty(),
            ) {
                Text(stringResource(R.string.kanban_action_complete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
