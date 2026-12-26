package com.m57.hermescontrol.ui.skills

import android.app.Application
import com.m57.hermescontrol.data.model.Skill
import com.m57.hermescontrol.data.model.ToggleSkillRequest
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class SkillsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val mockApi = mockk<HermesApiService>(relaxed = true)
    private val app = mockk<Application>(relaxed = true)

    private fun createViewModel(): SkillsViewModel = SkillsViewModel(app).also { it.ioDispatcher = testDispatcher }

    private fun settle() {
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockkObject(ApiClient)
        every { ApiClient.hermesApi } returns mockApi
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    // ── Installed skills and Hub operations ─────────────────────────────

    @Test
    fun `toggleSkill failure reverts optimistic update and surfaces toast error`() {
        val errorResponse = Response.error<Unit>(500, "".toResponseBody(null))
        val skill = Skill("Skill 1", "Description 1", "Category 1", false)
        coEvery { mockApi.getSkills() } returns Response.success(listOf(skill))
        coEvery { mockApi.toggleSkill(ToggleSkillRequest("Skill 1", true)) } returns errorResponse

        val vm = createViewModel()
        vm.loadSkills()
        settle()

        assertFalse(
            vm.uiState.value.skills[0]
                .enabled,
        )

        vm.toggleSkill(vm.uiState.value.skills[0])
        // Verify optimistic update
        assertTrue(
            vm.uiState.value.skills[0]
                .enabled,
        )

        settle()
        // Verify reverted state and toast error message
        assertFalse(
            vm.uiState.value.skills[0]
                .enabled,
        )
        assertNotNull(vm.uiState.value.toastMessage)
        assertTrue(
            vm.uiState.value.toastMessage!!
                .contains("HTTP 500"),
        )
    }
}
