package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.UUID

/** The persistent key excludes auth generation, but queued operations retain their original owner. */
internal data class ComposerDraftKey(
    val scope: DataScope,
    val sessionId: String?,
) {
    fun persistentKey(): String =
        scope.persistentKey(
            if (sessionId == null) "draft:new" else "draft:session:${sessionId.length}:$sessionId",
        )
}

@Serializable
private data class DraftAttachmentRecord(
    val id: String,
    val name: String,
    val mimeType: String,
    val size: Long = 0,
    val fileName: String = id,
    val sendOriginal: Boolean = false,
)

@Serializable
private data class ComposerDraftRecord(
    val key: String,
    val connectionId: String,
    val updatedAt: Long,
    val text: String,
    val draftId: String = "",
    val attachments: List<DraftAttachmentRecord> = emptyList(),
)

/** An attachment restored from a saved draft; [unavailable] means its local copy is gone. */
internal data class ComposerDraftAttachment(
    val id: String,
    val name: String,
    val mimeType: String,
    val size: Long,
    val sendOriginal: Boolean,
    val uri: String,
    val unavailable: Boolean,
)

/** The full persisted composer draft, text plus local attachment copies. */
internal data class ComposerDraft(
    val text: String,
    val attachments: List<ComposerDraftAttachment>,
)

/** Result of copying a picked attachment into draft storage. */
internal sealed interface DraftAttachmentImportResult {
    data class Imported(
        val attachment: ComposerDraftAttachment,
    ) : DraftAttachmentImportResult

    data object TooLarge : DraftAttachmentImportResult

    data object Failed : DraftAttachmentImportResult
}

/**
 * #1605: one app-owned FIFO writes encrypted drafts off the UI thread, including navigation flushes.
 * Retain at most 100 drafts per connection for 30 days. Never truncate individual prompts.
 * Attachment bytes live in app-private draft folders; metadata stays in encrypted prefs.
 */
internal class ComposerDraftStore(
    prefsProvider: () -> SharedPreferences,
    scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
    private val blobRootProvider: (() -> File?)? = null,
    private val uriForFile: (File) -> String = { file -> "file://${file.absolutePath}" },
    private val maxAttachmentBytes: Long = MAX_ATTACHMENT_BYTES,
    private val maxConnectionBytes: Long = MAX_CONNECTION_ATTACHMENT_BYTES,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val prefs by lazy(prefsProvider)
    private val json = Json { ignoreUnknownKeys = true }
    private val operations = Channel<() -> Unit>(Channel.UNLIMITED)
    private val deletedSessions = mutableSetOf<String>()
    private val revokedGenerations = mutableMapOf<String, Long>()

    init {
        scope.launch {
            for (operation in operations) operation()
        }
    }

    private fun <T> enqueue(block: () -> T): Deferred<T> {
        val result = CompletableDeferred<T>()
        val queued =
            operations.trySend {
                try {
                    result.complete(block())
                } catch (failure: Exception) {
                    result.completeExceptionally(failure)
                }
            }
        if (queued.isFailure) result.completeExceptionally(IllegalStateException("Draft storage is unavailable"))
        return result
    }

    private fun isRevoked(key: ComposerDraftKey): Boolean =
        key.scope.inMemoryAuthGeneration <= (revokedGenerations[key.scope.connectionProfileId] ?: -1L) ||
            key.persistentKey() in deletedSessions

    private fun records(): List<ComposerDraftRecord> =
        prefs.getString(ROWS_KEY, null)?.let { json.decodeFromString<List<ComposerDraftRecord>>(it) } ?: emptyList()

    private fun List<ComposerDraftRecord>.unexpired(): List<ComposerDraftRecord> =
        filter { now() - it.updatedAt < RETENTION_MS }

    /** Drops expired rows and their blobs; returns the live rows. */
    private fun loadLiveRecords(): List<ComposerDraftRecord> {
        val before = records()
        val current = before.unexpired()
        if (current != before) {
            val liveDraftIds = current.mapNotNullTo(mutableSetOf()) { it.draftId.takeIf(String::isNotBlank) }
            before
                .filter { it !in current && it.draftId.isNotBlank() && it.draftId !in liveDraftIds }
                .forEach(::deleteBlobs)
            persist(current)
        }
        return current
    }

    private fun persist(records: List<ComposerDraftRecord>) {
        check(prefs.edit().putString(ROWS_KEY, json.encodeToString(records)).commit()) {
            "Could not save composer drafts"
        }
    }

    private fun blobRoot(): File? = blobRootProvider?.invoke()

    private fun draftDir(record: ComposerDraftRecord): File? {
        val root = blobRoot() ?: return null
        val id = record.draftId.takeIf(String::isNotBlank) ?: return null
        return File(root, id)
    }

    private fun blobFile(
        record: ComposerDraftRecord,
        attachment: DraftAttachmentRecord,
    ): File? = draftDir(record)?.let { File(it, attachment.fileName) }

    private fun deleteBlobs(record: ComposerDraftRecord) {
        draftDir(record)?.deleteRecursively()
    }

    private fun draftFrom(record: ComposerDraftRecord): ComposerDraft =
        ComposerDraft(
            text = record.text,
            attachments =
                record.attachments.map { attachment ->
                    val file = blobFile(record, attachment)
                    ComposerDraftAttachment(
                        id = attachment.id,
                        name = attachment.name,
                        mimeType = attachment.mimeType,
                        size = attachment.size,
                        sendOriginal = attachment.sendOriginal,
                        uri = file?.let(uriForFile).orEmpty(),
                        unavailable = file == null || !file.isFile,
                    )
                },
        )

    private fun makeDraftId(): String = newId()

    fun load(key: ComposerDraftKey): Deferred<String?> =
        enqueue {
            if (isRevoked(key)) return@enqueue null
            loadLiveRecords().firstOrNull { it.key == key.persistentKey() }?.text
        }

    fun loadDraft(key: ComposerDraftKey): Deferred<ComposerDraft?> =
        enqueue {
            if (isRevoked(key)) return@enqueue null
            loadLiveRecords().firstOrNull { it.key == key.persistentKey() }?.let(::draftFrom)
        }

    fun save(
        key: ComposerDraftKey,
        text: String,
    ): Deferred<Unit> =
        enqueue {
            if (isRevoked(key)) return@enqueue
            val current = loadLiveRecords()
            val existing = current.firstOrNull { it.key == key.persistentKey() }
            val attachments = existing?.attachments.orEmpty()
            val updated =
                if (text.isBlank() && attachments.isEmpty()) {
                    existing?.let(::deleteBlobs)
                    null
                } else {
                    val draftId = existing?.draftId?.takeIf(String::isNotBlank) ?: makeDraftId()
                    ComposerDraftRecord(
                        key = key.persistentKey(),
                        connectionId = key.scope.connectionProfileId,
                        updatedAt = now(),
                        text = text,
                        draftId = draftId,
                        attachments = attachments,
                    )
                }
            val next = current.filterNot { it.key == key.persistentKey() } + listOfNotNull(updated)
            val retained =
                next
                    .filter { it.connectionId == key.scope.connectionProfileId }
                    .asReversed()
                    .sortedByDescending { it.updatedAt }
                    .take(MAX_DRAFTS_PER_CONNECTION)
                    .mapTo(mutableSetOf()) { it.key }
            val dropped =
                next.filter { it.connectionId == key.scope.connectionProfileId && it.key !in retained }
            dropped.forEach(::deleteBlobs)
            persist(next.filter { it.connectionId != key.scope.connectionProfileId || it.key in retained })
        }

    fun importAttachment(
        key: ComposerDraftKey,
        attachmentId: String,
        name: String,
        mimeType: String,
        declaredSize: Long,
        sendOriginal: Boolean,
        open: () -> InputStream?,
    ): Deferred<DraftAttachmentImportResult> =
        enqueue {
            if (isRevoked(key)) return@enqueue DraftAttachmentImportResult.Failed
            val current = loadLiveRecords()
            val existing = current.firstOrNull { it.key == key.persistentKey() }
            if (declaredSize > maxAttachmentBytes) return@enqueue DraftAttachmentImportResult.TooLarge
            val root = blobRoot() ?: return@enqueue DraftAttachmentImportResult.Failed
            val draftId = existing?.draftId?.takeIf(String::isNotBlank) ?: makeDraftId()
            val dir = File(root, draftId)
            if (!dir.isDirectory && !dir.mkdirs()) return@enqueue DraftAttachmentImportResult.Failed
            val fileName = attachmentId
            val target = File(dir, fileName)
            val partial = File(dir, "$fileName.part")
            var written = 0L
            try {
                val input = open() ?: return@enqueue DraftAttachmentImportResult.Failed
                input.use { source ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = source.read(buffer)
                            if (read < 0) break
                            written += read
                            if (written > maxAttachmentBytes) {
                                partial.delete()
                                return@enqueue DraftAttachmentImportResult.TooLarge
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                }
                if (target.exists()) target.delete()
                if (!partial.renameTo(target)) {
                    partial.delete()
                    return@enqueue DraftAttachmentImportResult.Failed
                }
            } catch (_: Exception) {
                partial.delete()
                target.delete()
                return@enqueue DraftAttachmentImportResult.Failed
            }
            val record =
                DraftAttachmentRecord(
                    id = attachmentId,
                    name = name,
                    mimeType = mimeType,
                    size = written,
                    fileName = fileName,
                    sendOriginal = sendOriginal,
                )
            val newRecord =
                ComposerDraftRecord(
                    key = key.persistentKey(),
                    connectionId = key.scope.connectionProfileId,
                    updatedAt = now(),
                    text = existing?.text ?: "",
                    draftId = draftId,
                    attachments = existing?.attachments.orEmpty().filterNot { it.id == attachmentId } + record,
                )
            var next =
                current.filterNot { it.key == key.persistentKey() || it.draftId == draftId } + newRecord
            val (trimmed, keptCurrent) = enforceConnectionQuota(next, key.scope.connectionProfileId, newRecord.key)
            next = trimmed
            if (!keptCurrent) {
                target.delete()
                return@enqueue DraftAttachmentImportResult.TooLarge
            }
            persist(next)
            DraftAttachmentImportResult.Imported(
                attachment =
                    ComposerDraftAttachment(
                        id = attachmentId,
                        name = name,
                        mimeType = mimeType,
                        size = written,
                        sendOriginal = sendOriginal,
                        uri = uriForFile(target),
                        unavailable = false,
                    ),
            )
        }

    /** Evicts oldest drafts of one connection (never [protectKey]) until the blob budget fits. */
    private fun enforceConnectionQuota(
        records: List<ComposerDraftRecord>,
        connectionId: String,
        protectKey: String,
    ): Pair<List<ComposerDraftRecord>, Boolean> {
        val mutable = records.toMutableList()

        fun totalBytes(): Long =
            mutable
                .filter { it.connectionId == connectionId }
                .sumOf { record -> record.attachments.sumOf { it.size } }
        while (totalBytes() > maxConnectionBytes) {
            val victim =
                mutable
                    .filter { it.connectionId == connectionId && it.key != protectKey }
                    .minByOrNull { it.updatedAt }
                    ?: break
            mutable.remove(victim)
            deleteBlobs(victim)
        }
        val keptCurrent = totalBytes() <= maxConnectionBytes
        return mutable to keptCurrent
    }

    fun removeAttachment(
        key: ComposerDraftKey,
        attachmentId: String,
    ): Deferred<Unit> =
        enqueue {
            if (isRevoked(key)) return@enqueue
            val current = loadLiveRecords()
            val existing = current.firstOrNull { it.key == key.persistentKey() } ?: return@enqueue
            val removed = existing.attachments.firstOrNull { it.id == attachmentId }
            if (removed != null) {
                blobFile(existing, removed)?.delete()
            }
            val remaining = existing.attachments.filterNot { it.id == attachmentId }
            val updated =
                if (existing.text.isBlank() && remaining.isEmpty()) {
                    deleteBlobs(existing)
                    null
                } else {
                    existing.copy(attachments = remaining)
                }
            persist(current.filterNot { it.key == existing.key } + listOfNotNull(updated))
        }

    fun updateAttachmentSendOriginal(
        key: ComposerDraftKey,
        attachmentId: String,
        sendOriginal: Boolean,
    ): Deferred<Unit> =
        enqueue {
            if (isRevoked(key)) return@enqueue
            val current = loadLiveRecords()
            val existing = current.firstOrNull { it.key == key.persistentKey() } ?: return@enqueue
            if (existing.attachments.none { it.id == attachmentId && it.sendOriginal != sendOriginal }) {
                return@enqueue
            }
            val updated =
                existing.copy(
                    attachments =
                        existing.attachments.map { attachment ->
                            if (attachment.id ==
                                attachmentId
                            ) {
                                attachment.copy(sendOriginal = sendOriginal)
                            } else {
                                attachment
                            }
                        },
                )
            persist(current.map { if (it.key == existing.key) updated else it })
        }

    /** Clears the draft after send/discard without fencing a future draft in the same key. */
    fun clearDraft(
        key: ComposerDraftKey,
        deleteBlobs: Boolean = true,
    ): Deferred<Unit> =
        enqueue {
            val current = loadLiveRecords()
            val existing = current.firstOrNull { it.key == key.persistentKey() } ?: return@enqueue
            if (deleteBlobs) deleteBlobs(existing)
            persist(current.filterNot { it.key == key.persistentKey() })
        }

    /** Deletes draft blobs no live draft record references, except files still owned by a pending send. */
    fun pruneBlobs(protectedUris: Set<String>): Deferred<Unit> =
        enqueue {
            val root = blobRoot() ?: return@enqueue
            if (!root.isDirectory) return@enqueue
            val live = loadLiveRecords()
            val referencedFiles = mutableSetOf<String>()
            live.forEach { record ->
                record.attachments.forEach { attachment ->
                    blobFile(record, attachment)?.let { referencedFiles += it.absolutePath }
                }
            }
            root.listFiles()?.forEach { dir ->
                if (!dir.isDirectory) return@forEach
                dir.listFiles()?.forEach { file ->
                    if (file.isFile &&
                        file.absolutePath !in referencedFiles &&
                        uriForFile(file) !in protectedUris
                    ) {
                        file.delete()
                    }
                }
                if (dir.list()?.isEmpty() == true) dir.delete()
            }
        }

    fun rekey(
        from: ComposerDraftKey,
        to: ComposerDraftKey,
    ): Deferred<Unit> =
        enqueue {
            require(from.scope == to.scope) { "Drafts cannot move between owners" }
            if (isRevoked(from) || isRevoked(to) || from == to) return@enqueue
            val current = loadLiveRecords()
            val source = current.firstOrNull { it.key == from.persistentKey() } ?: return@enqueue
            val destination = current.firstOrNull { it.key == to.persistentKey() }
            if (destination != null && destination.draftId != source.draftId && destination.draftId.isNotBlank()) {
                deleteBlobs(destination)
            }
            persist(
                current.filterNot { it.key == from.persistentKey() || it.key == to.persistentKey() } +
                    source.copy(key = to.persistentKey()),
            )
        }

    /** A deleted session cannot be recreated by a later screen-disposal flush. */
    fun remove(key: ComposerDraftKey): Deferred<Unit> =
        enqueue {
            deletedSessions.add(key.persistentKey())
            val current = loadLiveRecords()
            current.filter { it.key == key.persistentKey() }.forEach(::deleteBlobs)
            persist(current.filterNot { it.key == key.persistentKey() })
        }

    fun clearConnection(connectionProfileId: String): Deferred<Unit> {
        // Capture before setToken(null) advances authentication; execution happens later on IO.
        val generation = AuthManager.authGenerationFlow.value
        return enqueue {
            revokedGenerations[connectionProfileId] =
                maxOf(generation, revokedGenerations[connectionProfileId] ?: -1L)
            val current = loadLiveRecords()
            current.filter { it.connectionId == connectionProfileId }.forEach(::deleteBlobs)
            persist(current.filterNot { it.connectionId == connectionProfileId })
        }
    }

    companion object {
        const val PREFS_NAME = "composer_drafts"
        internal const val MAX_ATTACHMENT_BYTES = 50L * 1024 * 1024
        internal const val MAX_CONNECTION_ATTACHMENT_BYTES = 250L * 1024 * 1024
        private const val ROWS_KEY = "rows"
        private const val RETENTION_MS = 30L * 24 * 60 * 60 * 1000
        private const val MAX_DRAFTS_PER_CONNECTION = 100

        @Volatile
        private var instance: ComposerDraftStore? = null

        fun initialized(): ComposerDraftStore? = instance

        @Suppress("DEPRECATION")
        fun get(context: Context): ComposerDraftStore =
            instance ?: synchronized(this) {
                instance ?: run {
                    val app = context.applicationContext
                    ComposerDraftStore(
                        prefsProvider = {
                            EncryptedSharedPreferences.create(
                                PREFS_NAME,
                                MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC),
                                app,
                                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                            )
                        },
                        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
                        blobRootProvider = { File(app.filesDir, "composer_drafts") },
                    ).also { instance = it }
                }
            }
    }
}
