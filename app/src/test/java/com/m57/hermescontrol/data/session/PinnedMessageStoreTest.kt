package com.m57.hermescontrol.data.session

import android.content.SharedPreferences
import com.m57.hermescontrol.data.local.DataScope
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Issue #170: per-message pins stay encrypted-keyed, scoped, capped, and survive restarts. */
class PinnedMessageStoreTest {
    private val storage = mutableMapOf<String, Any?>()
    private lateinit var prefs: SharedPreferences

    private val scopeA =
        DataScope(
            connectionProfileId = "conn-a",
            baseUrl = "http://a.local",
            activeProfileId = "profile-1",
        )
    private val scopeB = scopeA.copy(connectionProfileId = "conn-b")
    private val profileB = scopeA.copy(activeProfileId = "profile-2")

    @Before
    fun setUp() {
        storage.clear()
        prefs = fakePrefs(storage)
        PinnedMessageStore.resetForTesting(prefs)
    }

    @After
    fun tearDown() {
        PinnedMessageStore.resetForTesting(null)
    }

    private fun pin(
        id: String,
        restId: String? = null,
        rowId: Long? = null,
        pinnedAt: Long = 1L,
        preview: String = "secret $id",
    ) = PinnedMessage(
        messageId = id,
        restId = restId,
        rowId = rowId,
        preview = preview,
        role = "USER",
        pinnedAt = pinnedAt,
    )

    @Test
    fun `toggle pins then unpins and reports the new state`() {
        assertTrue(PinnedMessageStore.toggle(scopeA, "s1", pin("m1")))
        assertEquals(listOf("m1"), PinnedMessageStore.pins(scopeA, "s1").map { it.messageId })
        assertFalse(PinnedMessageStore.toggle(scopeA, "s1", pin("m1")))
        assertTrue(PinnedMessageStore.pins(scopeA, "s1").isEmpty())
    }

    @Test
    fun `toggle matches a confirmed message by rest id or row id`() {
        PinnedMessageStore.toggle(scopeA, "s1", pin("local-live", restId = "rest-s1-7", rowId = 7))
        assertFalse(PinnedMessageStore.toggle(scopeA, "s1", pin("rest-s1-7", restId = "rest-s1-7", rowId = 7)))
        assertTrue(PinnedMessageStore.pins(scopeA, "s1").isEmpty())

        PinnedMessageStore.toggle(scopeA, "s1", pin("local-live", rowId = 9))
        assertFalse(PinnedMessageStore.toggle(scopeA, "s1", pin("different", rowId = 9)))
        assertTrue(PinnedMessageStore.pins(scopeA, "s1").isEmpty())
    }

    @Test
    fun `pins never leak across servers profiles or sessions`() {
        PinnedMessageStore.toggle(scopeA, "s1", pin("m1"))
        PinnedMessageStore.toggle(scopeA, "s2", pin("m2"))

        assertEquals(listOf("m1"), PinnedMessageStore.pins(scopeA, "s1").map { it.messageId })
        assertEquals(listOf("m2"), PinnedMessageStore.pins(scopeA, "s2").map { it.messageId })
        assertTrue(PinnedMessageStore.pins(scopeB, "s1").isEmpty())
        assertTrue(PinnedMessageStore.pins(profileB, "s1").isEmpty())
    }

    @Test
    fun `pins survive a restart`() {
        PinnedMessageStore.toggle(scopeA, "s1", pin("m1", preview = "keep private"))
        PinnedMessageStore.resetForTesting(prefs)

        val restored = PinnedMessageStore.pins(scopeA, "s1").single()
        assertEquals("keep private", restored.preview)
        assertTrue(storage.values.single() is String)
    }

    @Test
    fun `markUnavailable flips only the matching scoped pin`() {
        PinnedMessageStore.toggle(scopeA, "s1", pin("m1", rowId = 3))
        PinnedMessageStore.toggle(scopeA, "s2", pin("m1", rowId = 3))

        PinnedMessageStore.markUnavailable(scopeA, "s1", "other", null, 3)

        assertTrue(PinnedMessageStore.pins(scopeA, "s1").single().unavailable)
        assertFalse(PinnedMessageStore.pins(scopeA, "s2").single().unavailable)
    }

    @Test
    fun `remove matches by row id and is scoped`() {
        PinnedMessageStore.toggle(scopeA, "s1", pin("m1", rowId = 4))
        PinnedMessageStore.toggle(scopeA, "s2", pin("m1", rowId = 4))

        PinnedMessageStore.remove(scopeA, "s1", "stale", null, 4)

        assertTrue(PinnedMessageStore.pins(scopeA, "s1").isEmpty())
        assertEquals(1, PinnedMessageStore.pins(scopeA, "s2").size)
    }

    @Test
    fun `many pins are capped per session with the newest first`() {
        repeat(205) { index ->
            PinnedMessageStore.toggle(scopeA, "s1", pin("m$index", pinnedAt = index.toLong()))
        }
        val pins = PinnedMessageStore.pins(scopeA, "s1")
        assertEquals(200, pins.size)
        assertEquals("m204", pins.first().messageId)
        assertEquals("m5", pins.last().messageId)
    }

    @Test
    fun `clearConnection removes only that server and clearAll wipes everything`() {
        PinnedMessageStore.toggle(scopeA, "s1", pin("m1"))
        PinnedMessageStore.toggle(scopeB, "s1", pin("m2"))

        PinnedMessageStore.clearConnection("conn-a")
        assertTrue(PinnedMessageStore.pins(scopeA, "s1").isEmpty())
        assertEquals(1, PinnedMessageStore.pins(scopeB, "s1").size)

        PinnedMessageStore.clearAll()
        assertTrue(PinnedMessageStore.pins(scopeB, "s1").isEmpty())
        assertTrue(storage.isEmpty())
    }

    private fun fakePrefs(map: MutableMap<String, Any?>): SharedPreferences {
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        val p = mockk<SharedPreferences>(relaxed = true)
        every { p.edit() } returns editor
        every { p.all } answers { map.toMap() }
        every { editor.putString(any(), any()) } answers {
            map[firstArg()] = secondArg<String>()
            editor
        }
        every { editor.remove(any()) } answers {
            map.remove(firstArg<String>())
            editor
        }
        every { editor.clear() } answers {
            map.clear()
            editor
        }
        return p
    }
}
