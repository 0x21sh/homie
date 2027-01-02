package com.m57.hermescontrol.ui.chat

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.NavigationController
import com.m57.hermescontrol.R
import com.m57.hermescontrol.applock.DropdownMenu
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.GatewayFileClient
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactPreviewDialog
import com.m57.hermescontrol.ui.chat.components.MediaViewerDialog
import com.m57.hermescontrol.ui.chat.components.rememberMediaExportActions
import com.m57.hermescontrol.ui.common.EmptyState
import com.m57.hermescontrol.ui.common.ErrorState
import com.m57.hermescontrol.ui.common.HermesScaffold
import com.m57.hermescontrol.ui.common.LoadingState
import com.m57.hermescontrol.ui.common.NavIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

@Composable
internal fun ChatLibrary(onBack: () -> Unit) {
    val scope by AuthManager.dataScopeFlow.collectAsStateWithLifecycle()
    HermesScaffold(title = { Text(stringResource(R.string.chat_library)) }, navigationIcon = NavIcon.Back(onBack)) {
        val owner = scope
        if (owner == null) EmptyState("Connect to view this library") else key(owner) { LibraryList(owner) }
    }
}

@Composable
private fun LibraryList(owner: DataScope) {
    var rows by remember { mutableStateOf<List<LibraryRef>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<LibraryRef?>(null) }
    var query by remember { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf("All") }
    var botError by remember { mutableStateOf(false) }
    var bots by remember { mutableStateOf(listOf(owner.activeProfileId)) }
    var menu by remember { mutableStateOf(false) }
    val jobs = rememberCoroutineScope()
    LaunchedEffect(retry) {
        failed = false
        rows = runCatching { withContext(Dispatchers.IO) { LibraryIndex.read(owner) } }.getOrNull()
        failed = rows == null
        botError = false
        runCatching {
            ApiClient.hermesApi
                .getProfiles(owner)
                .body()
                ?.profiles
                ?.let { bots = it.map { bot -> bot.name } } ?: error("No profiles")
        }.onFailure { botError = true }
    }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(
            "On this device · Latest 10,000 files from confirmed messages seen since indexing began. Preview requires a connection.",
        )
        TextButton(onClick = { menu = true }) { Text("Switch bot · ${owner.activeProfileId} ▾") }
        if (botError) TextButton({ retry++ }) { Text("Bots unavailable · Retry") }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            bots.forEach { bot ->
                DropdownMenuItem(text = { Text(bot) }, onClick = {
                    menu = false
                    jobs.launch {
                        ProfileSwitchCoordinator.switchProfile(
                            bot,
                            owner.copy(activeProfileId = AuthManager.DEFAULT_PROFILE_ID),
                        )
                    }
                })
            }
        }
        OutlinedTextField(query, {
            query = it
        }, Modifier.fillMaxWidth(), label = { Text("Search filenames") }, singleLine = true)
        Row {
            listOf("All", "PDF", "Other").forEach { label ->
                FilterChip(type == label, { type = label }, { Text(label) }, Modifier.padding(end = 8.dp))
            }
        }
        val visible =
            remember(rows, query, type) {
                rows.orEmpty().filter {
                    it.name.contains(
                        query.trim(),
                        true,
                    ) && (type == "All" || it.pdf == (type == "PDF"))
                }
            }
        when {
            failed -> {
                ErrorState("Could not read library", { retry++ })
            }

            rows == null -> {
                LoadingState()
            }

            rows.isNullOrEmpty() -> {
                EmptyState("No files seen yet", "Open a chat containing files or artifacts.")
            }

            visible.isEmpty() -> {
                EmptyState("No matches", actionLabel = "Clear filters", onAction = {
                    query = ""
                    type = "All"
                })
            }

            else -> {
                LazyColumn {
                    items(visible) { ref ->
                        ListItem(headlineContent = { Text(ref.name) }, supportingContent = {
                            Text(
                                "${if (ref.pdf) "PDF" else "Other"} · ${java.text.DateFormat.getDateInstance().format(
                                    java.util.Date(ref.time),
                                )}",
                            )
                        }, modifier = Modifier.clickable { selected = ref })
                    }
                }
            }
        }
    }
    selected?.let { ref -> LibrarySheet(owner, ref) { selected = null } }
}

private suspend fun resolveItem(
    owner: DataScope,
    ref: LibraryRef,
): LibraryItem? {
    check(AuthManager.currentDataScope() == owner)
    val response = ApiClient.hermesApi.getSessionMessagesAround(ref.session, ref.row, owner.activeProfileId, 1)
    if (response.code() == 404) return null
    val page = checkNotNull(response.body())
    check(page.profile == null || page.profile == owner.activeProfileId)
    check(page.session_id == null || page.session_id == ref.session)
    val row = page.messages.singleOrNull { it.id == ref.row } ?: return null
    check(AuthManager.currentDataScope() == owner)
    val token = AuthManager.getToken().orEmpty()
    val message =
        mapServerMessages(ref.session, listOf(row), 0, true, emptyList(), mediaUrl = {
            GatewayFileClient.buildMediaUrl(owner.baseUrl, token, it, owner.activeProfileId)
        }).singleOrNull() ?: return null
    return message.libraryItems(ref.session).singleOrNull { it.ref.slot == ref.slot && it.ref.name == ref.name }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LibrarySheet(
    owner: DataScope,
    ref: LibraryRef,
    close: () -> Unit,
) {
    var retry by remember { mutableStateOf(0) }
    var item by remember { mutableStateOf<LibraryItem?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf(false) }
    LaunchedEffect(retry) {
        error = null
        item = null
        runCatching { withContext(Dispatchers.IO) { resolveItem(owner, ref) } }
            .onSuccess {
                item = it
                if (it == null) error = "Source message or attachment no longer available"
            }.onFailure { error = "Could not load source. Check your connection." }
    }
    ModalBottomSheet(onDismissRequest = close) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(ref.name)
            val current = item
            when {
                error != null -> {
                    ErrorState(error.orEmpty(), { retry++ }, Modifier.height(240.dp))
                }

                current == null -> {
                    LoadingState(modifier = Modifier.height(160.dp))
                }

                current.artifact != null -> {
                    TextButton({ preview = true }) { Text("Preview and share artifact") }
                    if (preview) ArtifactPreviewDialog(current.artifact, { preview = false })
                }

                current.file != null -> {
                    val file = current.file
                    val uri = file.gatewayUrl ?: file.uri
                    val actions = rememberMediaExportActions(uri, file.mimeType, file.name)
                    if (ref.pdf) {
                        key(retry) { PdfPage(uri) }
                    } else if (file.mediaKind != MediaKind.FILE) {
                        TextButton({ preview = true }) { Text("Preview") }
                        if (preview) MediaViewerDialog(uri, { preview = false }, file.name, file.mimeType)
                    } else {
                        Text("No preview available · ${file.mimeType}")
                    }
                    TextButton({
                        if (AuthManager.currentDataScope() == owner) actions.onShare()
                    }, enabled = !actions.isBusy) { Text("Share") }
                    TextButton({ retry++ }) { Text("Reload file") }
                }
            }
            TextButton({
                if (AuthManager.currentDataScope() == owner) {
                    close()
                    NavigationController.openChatSession(ref.session, scope = owner)
                }
            }) { Text("Open source chat") }
        }
    }
}

@Composable
private fun PdfPage(uri: String) {
    val context = LocalContext.current
    var image by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(uri) { mutableStateOf(false) }
    LaunchedEffect(uri) {
        image =
            runCatching {
                MediaStreamResolver.useStream(context, uri, "application/pdf") { input, _ ->
                    val temp = File.createTempFile("preview", ".pdf", context.cacheDir)
                    try {
                        temp.outputStream().use { out ->
                            val buffer = ByteArray(65536)
                            var total = 0
                            while (true) {
                                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                check(total <= 32 * 1024 * 1024)
                                out.write(buffer, 0, count)
                            }
                        }
                        ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                            PdfRenderer(fd).use { renderer ->
                                renderer.openPage(0).use { page ->
                                    val scale = 1024f / maxOf(page.width, page.height)
                                    Bitmap
                                        .createBitmap(
                                            (page.width * scale).toInt(),
                                            (page.height * scale).toInt(),
                                            Bitmap.Config.ARGB_8888,
                                        ).also {
                                            it.eraseColor(android.graphics.Color.WHITE)
                                            page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        }
                                }
                            }
                        }
                    } finally {
                        temp.delete()
                    }
                }
            }.getOrNull()
        failed = image == null
    }
    val bitmap = image
    when {
        failed -> Text("File unavailable or preview failed (32 MB limit). Reload to retry.")
        bitmap == null -> LoadingState(modifier = Modifier.height(160.dp))
        else -> Image(bitmap.asImageBitmap(), "First page", Modifier.fillMaxWidth().height(220.dp))
    }
}
