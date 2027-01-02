package com.m57.hermescontrol.data.local

import android.content.SharedPreferences
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

class ComposerDraftStoreTest {
    private val owner = DataScope("connection", "https://one.local", "main")
    private val key = ComposerDraftKey(owner, "session")
    private val values = mutableMapOf<String, String>()
    private var failCommit = false
    private var clock = 0L
    private val prefs = mockk<SharedPreferences>()

    init {
        every { prefs.getString(any(), any()) } answers { values[firstArg()] ?: secondArg() }
        every { prefs.edit() } answers {
            val pending = mutableMapOf<String, String?>()
            val editor = mockk<SharedPreferences.Editor>()
            every { editor.putString(any(), any()) } answers {
                pending[firstArg()] = secondArg()
                editor
            }
            every { editor.commit() } answers {
                if (failCommit) {
                    false
                } else {
                    pending.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value }
                    true
                }
            }
            editor
        }
    }

    private fun store(scope: CoroutineScope): ComposerDraftStore = ComposerDraftStore({ prefs }, scope, { clock })

    private fun blobStore(
        scope: CoroutineScope,
        root: File,
        maxAttachmentBytes: Long = 1024L,
        maxConnectionBytes: Long = 4096L,
    ): ComposerDraftStore =
        ComposerDraftStore(
            prefsProvider = { prefs },
            scope = scope,
            now = { clock },
            blobRootProvider = { root },
            maxAttachmentBytes = maxAttachmentBytes,
            maxConnectionBytes = maxConnectionBytes,
        )

    @Test
    fun `operations run in invocation order even without awaiting saves`() =
        runTest {
            val store = store(backgroundScope)
            store.save(key, "first")
            val firstRead = store.load(key)
            store.save(key, "second")
            val secondRead = store.load(key)
            assertEquals("first", firstRead.await())
            assertEquals("second", secondRead.await())
        }

    @Test
    fun `same session on different connections urls and profiles stays separate`() =
        runTest {
            val store = store(backgroundScope)
            val keys =
                listOf(
                    key,
                    key.copy(scope = owner.copy(connectionProfileId = "other")),
                    key.copy(scope = owner.copy(baseUrl = "https://two.local")),
                    key.copy(scope = owner.copy(activeProfileId = "work")),
                    key.copy(sessionId = "other"),
                )
            keys.forEachIndexed { index, item -> store.save(item, "draft $index") }
            keys.forEachIndexed { index, item -> assertEquals("draft $index", store.load(item).await()) }
        }

    @Test
    fun `new chat key cannot collide with any special looking session id`() =
        runTest {
            val store = store(backgroundScope)
            val ids = listOf(null, "", "null", "__new_chat__", "\u0000__new_chat__", "draft:new")
            ids.forEachIndexed { index, id -> store.save(key.copy(sessionId = id), "draft $index") }
            ids.forEachIndexed {
                index,
                id,
                ->
                assertEquals("draft $index", store.load(key.copy(sessionId = id)).await())
            }
        }

    @Test
    fun `new store and new auth generation restore complete text from same prefs`() =
        runTest {
            val text = "  مرحبا 🚀\n\t" + "long text ".repeat(20_000)
            store(backgroundScope).save(key, text).await()
            val restarted = store(backgroundScope)
            assertEquals(text, restarted.load(key.copy(scope = owner.copy(inMemoryAuthGeneration = 2))).await())
        }

    @Test
    fun `blank removes only target and does not prevent typing another draft`() =
        runTest {
            val store = store(backgroundScope)
            val other = key.copy(sessionId = "other")
            store.save(key, "first").await()
            store.save(other, "untouched").await()
            store.save(key, " \n\t").await()
            assertNull(store.load(key).await())
            assertEquals("untouched", store.load(other).await())
            store.save(key, "new typing").await()
            assertEquals("new typing", store.load(key).await())
        }

    @Test
    fun `move new chat to stored id without losing destination when source absent`() =
        runTest {
            val store = store(backgroundScope)
            val source = key.copy(sessionId = null)
            store.save(source, "source").await()
            store.save(key, "destination").await()
            store.rekey(source, key).await()
            assertNull(store.load(source).await())
            assertEquals("source", store.load(key).await())
            store.rekey(source, key).await()
            assertEquals("source", store.load(key).await())
            store.rekey(key, key).await()
            assertEquals("source", store.load(key).await())
        }

    @Test
    fun `cross scope rekey fails without moving text`() =
        runTest {
            val store = store(backgroundScope)
            val other = key.copy(scope = owner.copy(activeProfileId = "other"))
            store.save(key, "private").await()
            try {
                store.rekey(key, other).await()
                fail("Cross-owner move must fail")
            } catch (_: IllegalArgumentException) {
                assertEquals("private", store.load(key).await())
                assertNull(store.load(other).await())
            }
        }

    @Test
    fun `expiry prunes old text and a move does not extend its lifetime`() =
        runTest {
            val store = store(backgroundScope)
            store.save(key, "expires").await()
            clock = 29L * 24 * 60 * 60 * 1000
            val moved = key.copy(sessionId = "moved")
            store.rekey(key, moved).await()
            assertEquals("expires", store.load(moved).await())
            clock = 30L * 24 * 60 * 60 * 1000
            assertNull(store.load(moved).await())
            assertTrue(values.values.none { "expires" in it })
        }

    @Test
    fun `retention keeps latest hundred per connection even with equal timestamps`() =
        runTest {
            val store = store(backgroundScope)
            for (index in 0..100) store.save(key.copy(sessionId = "$index"), "text $index")
            assertNull(store.load(key.copy(sessionId = "0")).await())
            assertEquals("text 100", store.load(key.copy(sessionId = "100")).await())
            for (index in 1..100) assertEquals("text $index", store.load(key.copy(sessionId = "$index")).await())
            store.save(key.copy(scope = owner.copy(connectionProfileId = "other")), "independent").await()
            assertEquals("text 1", store.load(key.copy(sessionId = "1")).await())
        }

    @Test
    fun `session deletion fences stale flush and rekey into deleted destination`() =
        runTest {
            val store = store(backgroundScope)
            val source = key.copy(sessionId = null)
            store.save(key, "deleted").await()
            store.remove(key).await()
            store.save(key, "stale flush").await()
            store.save(source, "new draft").await()
            store.rekey(source, key).await()
            assertNull(store.load(key).await())
            assertEquals("new draft", store.load(source).await())
        }

    @Test
    fun `logout fences unobserved old owners but allows next auth generation`() =
        runTest {
            val store = store(backgroundScope)
            val generation = AuthManager.authGenerationFlow.value
            val old = key.copy(scope = owner.copy(inMemoryAuthGeneration = generation))
            val other = old.copy(scope = old.scope.copy(connectionProfileId = "connection:other"))
            store.save(old, "private").await()
            store.save(other, "keep").await()
            store.clearConnection(owner.connectionProfileId).await()
            store.save(old.copy(sessionId = "unobserved"), "stale").await()
            assertNull(store.load(old.copy(sessionId = "unobserved")).await())
            assertEquals("keep", store.load(other).await())
            val fresh = old.copy(scope = old.scope.copy(inMemoryAuthGeneration = generation + 1))
            store.save(fresh, "fresh login").await()
            store.save(old, "late old flush").await()
            assertNull(store.load(old).await())
            assertEquals("fresh login", store.load(fresh).await())
        }

    @Test
    fun `failed commit is reported and later queued commands still work`() =
        runTest {
            val store = store(backgroundScope)
            failCommit = true
            try {
                store.save(key, "not saved").await()
                fail("Failed commit must fail the deferred")
            } catch (failure: IllegalStateException) {
                assertTrue(failure.message!!.contains("Could not save"))
            }
            failCommit = false
            assertNull(store.load(key).await())
            store.save(key, "saved").await()
            assertEquals("saved", store.load(key).await())
        }

    @Test
    fun `attachment bytes and metadata survive a new store instance`() =
        runTest {
            val root = Files.createTempDirectory("draft-store-test").toFile()
            try {
                val first = blobStore(backgroundScope, root)
                first.save(key, "with photo").await()
                val result =
                    first
                        .importAttachment(
                            key = key,
                            attachmentId = "att-1",
                            name = "photo.png",
                            mimeType = "image/png",
                            declaredSize = 4,
                            sendOriginal = true,
                            open = { ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)) },
                        ).await()
                assertTrue(result is DraftAttachmentImportResult.Imported)

                val restarted = blobStore(backgroundScope, root)
                val draft = restarted.loadDraft(key).await()!!
                assertEquals("with photo", draft.text)
                assertEquals(listOf("photo.png"), draft.attachments.map { it.name })
                assertEquals(4, draft.attachments.single().size)
                assertTrue(draft.attachments.single().sendOriginal)
                assertFalse(draft.attachments.single().unavailable)
                assertTrue(
                    File(
                        draft.attachments
                            .single()
                            .uri
                            .removePrefix("file://"),
                    ).isFile,
                )
            } finally {
                root.deleteRecursively()
            }
        }

    @Test
    fun `missing attachment copy restores as unavailable while keeping text`() =
        runTest {
            val root = Files.createTempDirectory("draft-store-test").toFile()
            try {
                val store = blobStore(backgroundScope, root)
                store.save(key, "keep text").await()
                store
                    .importAttachment(
                        key,
                        "att-1",
                        "photo.png",
                        "image/png",
                        4,
                        false,
                    ) { ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)) }
                    .await()
                val draft = store.loadDraft(key).await()!!
                File(
                    draft.attachments
                        .single()
                        .uri
                        .removePrefix("file://"),
                ).delete()

                val restored = store.loadDraft(key).await()!!
                assertEquals("keep text", restored.text)
                assertTrue(restored.attachments.single().unavailable)
            } finally {
                root.deleteRecursively()
            }
        }

    @Test
    fun `oversized attachment is rejected before writing a blob`() =
        runTest {
            val root = Files.createTempDirectory("draft-store-test").toFile()
            try {
                val store = blobStore(backgroundScope, root, maxAttachmentBytes = 3)
                store.save(key, "text").await()
                val result =
                    store
                        .importAttachment(
                            key,
                            "att-1",
                            "photo.png",
                            "image/png",
                            4,
                            false,
                        ) { ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)) }
                        .await()
                assertEquals(DraftAttachmentImportResult.TooLarge, result)
                assertTrue(
                    store
                        .loadDraft(key)
                        .await()!!
                        .attachments
                        .isEmpty(),
                )
                assertEquals(0L, root.walkTopDown().filter { it.isFile }.sumOf { it.length() })
            } finally {
                root.deleteRecursively()
            }
        }

    @Test
    fun `connection quota evicts the oldest draft blobs`() =
        runTest {
            val root = Files.createTempDirectory("draft-store-test").toFile()
            try {
                val store = blobStore(backgroundScope, root, maxAttachmentBytes = 10, maxConnectionBytes = 10)
                val older = key.copy(sessionId = "older")
                store.save(older, "old").await()
                store
                    .importAttachment(older, "old-att", "old.png", "image/png", 6, false) {
                        ByteArrayInputStream(ByteArray(6))
                    }.await()
                clock = 10
                store.save(key, "new").await()
                store
                    .importAttachment(key, "new-att", "new.png", "image/png", 6, false) {
                        ByteArrayInputStream(ByteArray(6))
                    }.await()

                assertNull(store.loadDraft(older).await())
                val latest = store.loadDraft(key).await()!!
                assertEquals(listOf("new.png"), latest.attachments.map { it.name })
                assertFalse(latest.attachments.single().unavailable)
            } finally {
                root.deleteRecursively()
            }
        }

    @Test
    fun `remove and clear delete their blobs without breaking later drafts`() =
        runTest {
            val root = Files.createTempDirectory("draft-store-test").toFile()
            try {
                val store = blobStore(backgroundScope, root)
                store.save(key, "text").await()
                store
                    .importAttachment(key, "att-1", "photo.png", "image/png", 4, false) {
                        ByteArrayInputStream(byteArrayOf(1, 2, 3, 4))
                    }.await()
                val uri =
                    store
                        .loadDraft(key)
                        .await()!!
                        .attachments
                        .single()
                        .uri
                store.removeAttachment(key, "att-1").await()
                assertEquals("text", store.loadDraft(key).await()!!.text)
                assertFalse(File(uri.removePrefix("file://")).exists())

                store
                    .importAttachment(key, "att-2", "file.txt", "text/plain", 4, false) {
                        ByteArrayInputStream(byteArrayOf(1, 2, 3, 4))
                    }.await()
                val secondUri =
                    store
                        .loadDraft(key)
                        .await()!!
                        .attachments
                        .single()
                        .uri
                store.clearDraft(key, deleteBlobs = true).await()
                assertNull(store.loadDraft(key).await())
                assertFalse(File(secondUri.removePrefix("file://")).exists())

                store.save(key, "next").await()
                assertEquals("next", store.load(key).await())
            } finally {
                root.deleteRecursively()
            }
        }

    @Test
    fun `rekey and connection clearing move and delete attachment blobs`() =
        runTest {
            val root = Files.createTempDirectory("draft-store-test").toFile()
            try {
                val store = blobStore(backgroundScope, root)
                val unbound = key.copy(sessionId = null)
                store.save(unbound, "new chat").await()
                store
                    .importAttachment(unbound, "att-1", "photo.png", "image/png", 4, false) {
                        ByteArrayInputStream(byteArrayOf(1, 2, 3, 4))
                    }.await()
                store.rekey(unbound, key).await()
                val moved = store.loadDraft(key).await()!!
                assertEquals("new chat", moved.text)
                val uri = moved.attachments.single().uri
                assertTrue(File(uri.removePrefix("file://")).isFile)

                val otherKey = key.copy(scope = owner.copy(connectionProfileId = "other"))
                store.save(otherKey, "other").await()
                store
                    .importAttachment(otherKey, "att-2", "other.png", "image/png", 4, false) {
                        ByteArrayInputStream(byteArrayOf(1, 2, 3, 4))
                    }.await()
                val otherUri =
                    store
                        .loadDraft(otherKey)
                        .await()!!
                        .attachments
                        .single()
                        .uri
                store.clearConnection(owner.connectionProfileId).await()
                assertNull(store.loadDraft(key).await())
                assertFalse(File(uri.removePrefix("file://")).exists())
                assertTrue(File(otherUri.removePrefix("file://")).isFile)
                assertEquals("other", store.load(otherKey).await())
            } finally {
                root.deleteRecursively()
            }
        }

    @Test
    fun `prune keeps blobs protected by pending sends`() =
        runTest {
            val root = Files.createTempDirectory("draft-store-test").toFile()
            try {
                val store = blobStore(backgroundScope, root)
                store.save(key, "text").await()
                store
                    .importAttachment(key, "keep", "keep.png", "image/png", 4, false) {
                        ByteArrayInputStream(byteArrayOf(1, 2, 3, 4))
                    }.await()
                store
                    .importAttachment(key, "drop", "drop.png", "image/png", 4, false) {
                        ByteArrayInputStream(byteArrayOf(1, 2, 3, 4))
                    }.await()
                val draft = store.loadDraft(key).await()!!
                val keepUri = draft.attachments.first { it.id == "keep" }.uri
                val dropUri = draft.attachments.first { it.id == "drop" }.uri
                store.clearDraft(key, deleteBlobs = false).await()
                store.pruneBlobs(setOf(keepUri)).await()
                assertTrue(File(keepUri.removePrefix("file://")).isFile)
                assertFalse(File(dropUri.removePrefix("file://")).exists())
            } finally {
                root.deleteRecursively()
            }
        }
}
