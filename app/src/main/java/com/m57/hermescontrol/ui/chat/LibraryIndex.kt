package com.m57.hermescontrol.ui.chat

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.Attachment
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactModel
import com.m57.hermescontrol.ui.chat.artifacts.detectArtifact
import com.m57.hermescontrol.ui.chat.markdown.MdBlock
import com.m57.hermescontrol.ui.chat.markdown.parseBlocks
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// #174: never persist an authenticated attachment URL or artifact body.
@Serializable
internal data class LibraryRef(
    val session: String,
    val row: Int,
    val slot: Int,
    val name: String,
    val pdf: Boolean,
    val time: Long,
)

internal data class LibraryItem(
    val ref: LibraryRef,
    val file: Attachment? = null,
    val artifact: ArtifactModel? = null,
)

internal fun ChatMessage.libraryItems(session: String): List<LibraryItem> {
    val row = serverRowId?.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt() ?: return emptyList()
    if (isStreaming || role !in listOf(MessageRole.USER, MessageRole.ASSISTANT)) return emptyList()
    return buildList {
        attachments.orEmpty().forEachIndexed { index, file ->
            val pdf = file.mimeType == "application/pdf" || file.name.endsWith(".pdf", true)
            add(LibraryItem(LibraryRef(session, row, index, file.name, pdf, timestamp), file = file))
        }
        if (content.contains("```") || content.contains("~~~")) {
            parseBlocks(content).filterIsInstance<MdBlock.Code>().forEachIndexed { index, block ->
                val model = detectArtifact(block.language, block.code) ?: return@forEachIndexed
                add(
                    LibraryItem(
                        LibraryRef(session, row, -1 - index, model.fileName, false, timestamp),
                        artifact = model,
                    ),
                )
            }
        }
    }
}

internal fun mergeLibrary(
    old: List<LibraryRef>,
    fresh: List<LibraryRef>,
): List<LibraryRef> =
    (fresh + old)
        .distinctBy { Triple(it.session, it.row, it.slot) }
        .sortedByDescending { it.time }
        .take(10000)

internal object LibraryIndex {
    private var prefs: SharedPreferences? = null

    @Suppress("DEPRECATION")
    fun init(context: Context) {
        prefs =
            EncryptedSharedPreferences.create(
                "chat_library",
                MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC),
                context.applicationContext,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
    }

    @Synchronized
    fun read(owner: DataScope): List<LibraryRef> =
        prefs?.getString(owner.persistentKey("library"), null)?.let { Json.decodeFromString(it) } ?: emptyList()

    @Synchronized
    fun update(
        owner: DataScope,
        fresh: List<LibraryRef>,
    ) {
        if (fresh.isEmpty() || owner != AuthManager.currentDataScope()) return
        val old = read(owner)
        val next = mergeLibrary(old, fresh)
        if (old != next) prefs?.edit()?.putString(owner.persistentKey("library"), Json.encodeToString(next))?.apply()
    }

    @Synchronized
    fun clearConnection(id: String) {
        val store = prefs ?: return
        val edit = store.edit()
        store.all.keys
            .filter { it.startsWith("c${id.length}:$id:") }
            .forEach { edit.remove(it) }
        edit.apply()
    }

    @Synchronized
    fun clearAll() = prefs?.edit()?.clear()?.apply()
}
