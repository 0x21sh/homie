package com.m57.hermescontrol.ui.memory

import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.remote.OkHttpProvider
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import io.mockk.every
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.CopyOnWriteArrayList

/** The review of pending memory writes, over real HTTP with the gateway's answer shapes. */
@OptIn(ExperimentalCoroutinesApi::class)
class MemoryPendingReviewTest {
    private val server = MockWebServer()
    private val posts = CopyOnWriteArrayList<Pair<String, String>>()

    @Volatile
    private var pendingList = response(200, list(item("aaaaaaaa", stale = false), item("bbbbbbbb", stale = true)))

    @Volatile
    private var review = response(200, """{"ok":true,"applied":1,"failed":[],"warnings":[],"remaining":1}""")

    @Before
    fun setUp() {
        AuthManager.resetAuthStateForTest()
        Dispatchers.setMain(Dispatchers.Unconfined)
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.path.orEmpty()
                    return when {
                        path.startsWith("/api/learning/graph") -> {
                            response(200, """{"nodes":[],"memory":[]}""")
                        }

                        request.method == "GET" -> {
                            pendingList
                        }

                        else -> {
                            posts += path to request.body.readUtf8()
                            review
                        }
                    }
                }
            }
        server.start()
        val api =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(OkHttpProvider.json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(HermesApiService::class.java)
        mockkObject(ApiClient)
        mockkObject(ProfileSwitchCoordinator)
        every { ProfileSwitchCoordinator.switched } returns MutableSharedFlow()
        every { ProfileSwitchCoordinator.connectionSwitched } returns MutableSharedFlow()
        every { ApiClient.hermesApi } returns api
        AuthManager.setActiveProfileId("work")
    }

    @After
    fun tearDown() {
        AuthManager.resetAuthStateForTest()
        unmockkAll()
        Dispatchers.resetMain()
        server.shutdown()
    }

    @Test
    fun `list carries target, summary, stale mark and the changed entries`() {
        val items = loaded().uiState.value.pending!!

        assertEquals(listOf("aaaaaaaa", "bbbbbbbb"), items.map { it.id })
        assertEquals(listOf(false, true), items.map { it.stale })
        assertEquals("user", items.first().target)
        assertEquals("add to user: aaaaaaaa", items.first().summary)
        assertEquals(1_700_000_000.5, items.first().createdAt, 0.0)
        assertEquals(
            "new aaaaaaaa",
            items
                .first()
                .operations
                .single()
                .after,
        )
    }

    @Test
    fun `approve and discard of one entry name it in the path for the active bot and reload`() {
        val vm = loaded()
        pendingList = response(200, list(item("bbbbbbbb", stale = true)))

        vm.review(MemoryReview.APPROVE, "aaaaaaaa")
        vm.await { !it.reviewing && it.pending?.size == 1 }
        review = response(200, """{"ok":true,"discarded":1,"failed":[],"remaining":0}""")
        pendingList = response(200, list())
        vm.review(MemoryReview.DISCARD, "bbbbbbbb")
        vm.await { !it.reviewing && it.pending?.isEmpty() == true }

        assertEquals(
            listOf(
                "/api/memory/pending/aaaaaaaa/approve?profile=work" to "{}",
                "/api/memory/pending/bbbbbbbb/discard?profile=work" to "{}",
            ),
            posts.toList(),
        )
        assertNull(vm.uiState.value.pendingError)
        assertEquals(0, vm.uiState.value.pendingGone)
    }

    @Test
    fun `reviewing all sends the shown ids and reports those the server no longer had`() {
        val vm = loaded()

        vm.reviewAll(MemoryReview.APPROVE, listOf("aaaaaaaa", "bbbbbbbb"))
        vm.await { !it.reviewing && it.pendingGone == 1 }

        assertEquals(
            listOf("/api/memory/pending/all/approve?profile=work" to """{"ids":["aaaaaaaa","bbbbbbbb"]}"""),
            posts.toList(),
        )
    }

    @Test
    fun `a refused stale record shows the server reason and stays listed`() {
        val vm = loaded()
        review = response(200, """{"ok":false,"applied":0,"failed":[{"id":"bbbbbbbb","error":"entry changed"}]}""")

        vm.review(MemoryReview.APPROVE, "bbbbbbbb")
        vm.await { !it.reviewing && it.pendingError != null }

        assertEquals("bbbbbbbb: entry changed", vm.uiState.value.pendingError)
        assertEquals(1, vm.uiState.value.reviewCount)
        assertEquals(
            2,
            vm.uiState.value.pending!!
                .size,
        )
        assertEquals(0, vm.uiState.value.pendingGone)

        // The same refusal again must still count as a new answer, or it is not scrolled to.
        vm.review(MemoryReview.APPROVE, "bbbbbbbb")
        vm.await { !it.reviewing && it.reviewCount == 2 }
        assertEquals("bbbbbbbb: entry changed", vm.uiState.value.pendingError)
    }

    @Test
    fun `404 for a deleted entry and 400 for a bad id stay visible after the reload`() {
        val vm = loaded()
        review = response(404, """{"detail":"No pending memory write with id 'aaaaaaaa'."}""")
        pendingList = response(200, list())

        vm.review(MemoryReview.APPROVE, "aaaaaaaa")
        vm.await { !it.reviewing && it.pending?.isEmpty() == true }
        assertEquals("No pending memory write with id 'aaaaaaaa'.", vm.uiState.value.pendingError)

        review = response(400, """{"detail":"Invalid pending memory write id"}""")
        vm.review(MemoryReview.DISCARD, "nonsense")
        vm.await { !it.reviewing && it.pendingError?.startsWith("Invalid") == true }
        assertEquals("Invalid pending memory write id", vm.uiState.value.pendingError)

        // A manual refresh starts clean.
        vm.load()
        vm.await { !it.isLoading && it.pendingError == null }
    }

    @Test
    fun `a gateway without the route hides the section without an error`() {
        pendingList = response(404, """{"detail":"No such API endpoint: /api/memory/pending"}""")
        val vm = MemoryViewModel()
        vm.load()
        vm.await { !it.isLoading && it.entries != null }

        assertNull(vm.uiState.value.pending)
        assertNull(vm.uiState.value.pendingError)
    }

    @Test
    fun `any other failure to list is shown`() {
        pendingList = response(400, """{"detail":"bad profile"}""")
        val vm = MemoryViewModel()
        vm.load()
        vm.await { !it.isLoading && it.pendingError != null }

        assertEquals("bad profile", vm.uiState.value.pendingError)
    }

    private fun loaded(): MemoryViewModel {
        val vm = MemoryViewModel()
        vm.load()
        vm.await { !it.isLoading && it.pending != null }
        return vm
    }

    private fun MemoryViewModel.await(condition: (MemoryUiState) -> Boolean) {
        runBlocking { withTimeout(5_000) { uiState.first(condition) } }
    }

    private fun response(
        code: Int,
        body: String,
    ) = MockResponse().setResponseCode(code).setBody(body)

    private fun list(vararg items: String) = """{"write_approval":true,"items":[${items.joinToString(",")}]}"""

    private fun item(
        id: String,
        stale: Boolean,
    ) = """{"id":"$id","origin":"background_review","target":"user","action":"add","created_at":1700000000.5,
        "summary":"add to user: $id","stale":$stale,"unpinned":false,"operations":[{"action":"add","target":"user",
        "before":null,"after":"new $id","old_text":null,"new_text":"new $id","pinned":true,"stale":$stale}]}"""
}
