package com.m57.hermescontrol.ui.memory

import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.model.LearningGraphMemoryCard
import com.m57.hermescontrol.data.model.LearningGraphNode
import com.m57.hermescontrol.data.model.LearningGraphResponse
import com.m57.hermescontrol.data.model.LearningNodeRef
import com.m57.hermescontrol.data.model.LearningNodeResult
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.session.ProfileSwitchCoordinator
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class MemoryGraphScopeTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var mockApi: HermesApiService

    private val graph =
        LearningGraphResponse(
            nodes =
                listOf(
                    LearningGraphNode(id = "memory:profile:1:bb", label = "b", kind = "memory"),
                    LearningGraphNode(id = "some-skill", label = "s", kind = "skill"),
                    LearningGraphNode(id = "memory:memory:0:aa", label = "a", kind = "memory"),
                ),
            memory =
                listOf(
                    LearningGraphMemoryCard(source = "memory", title = "a", body = "Note"),
                    LearningGraphMemoryCard(source = "profile", title = "b", body = "User"),
                ),
        )

    @Before
    fun setUp() {
        AuthManager.resetAuthStateForTest()
        Dispatchers.setMain(testDispatcher)
        mockkObject(ApiClient)
        mockkObject(ProfileSwitchCoordinator)
        every { ProfileSwitchCoordinator.switched } returns MutableSharedFlow()
        every { ProfileSwitchCoordinator.connectionSwitched } returns MutableSharedFlow()
        mockApi = mockk(relaxed = true)
        every { ApiClient.hermesApi } returns mockApi
        AuthManager.setActiveProfileId("work")
    }

    @After
    fun tearDown() {
        AuthManager.resetAuthStateForTest()
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun loaded(): MemoryViewModel {
        coEvery { mockApi.getLearningGraph(profile = "work") } returns Response.success(graph)
        val vm = MemoryViewModel()
        vm.load()
        testDispatcher.scheduler.advanceUntilIdle()
        return vm
    }

    @Test
    fun `entries carry the card text of their position and skills are left out`() {
        val entries =
            loaded()
                .uiState.value.entries
                .orEmpty()

        assertEquals(listOf("Note", "User"), entries.map { it.text })
        assertEquals(listOf(false, true), entries.map { it.aboutUser })
    }

    @Test
    fun `delete removes by node id for the captured profile and reloads`() {
        coEvery { mockApi.deleteLearningNode(any(), any()) } returns Response.success(LearningNodeResult(ok = true))
        val vm = loaded()

        vm.delete(
            vm.uiState.value.entries!!
                .first(),
        )
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 1) { mockApi.deleteLearningNode(LearningNodeRef("memory:memory:0:aa"), "work") }
        coVerify(exactly = 2) { mockApi.getLearningGraph(profile = "work") }
        assertNull(vm.uiState.value.toastMessage)
    }

    @Test
    fun `refused delete shows the server message`() {
        coEvery { mockApi.deleteLearningNode(any(), any()) } returns
            Response.success(LearningNodeResult(ok = false, message = "stale"))
        val vm = loaded()

        vm.delete(
            vm.uiState.value.entries!!
                .first(),
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals("stale", vm.uiState.value.toastMessage)
    }

    @Test
    fun `graph of a profile that is no longer active is not published`() {
        val late = CompletableDeferred<Response<LearningGraphResponse>>()
        coEvery { mockApi.getLearningGraph(profile = any()) } coAnswers { late.await() }
        val vm = MemoryViewModel()
        vm.load()
        testDispatcher.scheduler.runCurrent()

        AuthManager.setActiveProfileId("other")
        late.complete(Response.success(graph))
        testDispatcher.scheduler.advanceUntilIdle()

        assertNull(vm.uiState.value.entries)
    }
}
