package com.m57.hermescontrol.ui.cron

import android.app.Application
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.CronCancelResult
import com.m57.hermescontrol.data.model.CronJob
import com.m57.hermescontrol.data.model.DeliveryTarget
import com.m57.hermescontrol.data.model.DeliveryTargetsResponse
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.ws.ConnectionStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class CronJobsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val mockApi = mockk<HermesApiService>(relaxed = true)
    private val mockApp = mockk<Application>(relaxed = true)

    private fun createViewModel(): CronJobsViewModel {
        val vm = CronJobsViewModel(mockApp)
        vm.ioDispatcher = testDispatcher
        testDispatcher.scheduler.advanceUntilIdle()
        return vm
    }

    private fun settle() {
        testDispatcher.scheduler.advanceUntilIdle()
    }

    private fun stubEditorData() {
        coEvery { mockApi.getCronDeliveryTargets() } returns
            Response.success(
                DeliveryTargetsResponse(
                    targets =
                        listOf(
                            DeliveryTarget(id = "local", name = "Local (save only)", home_target_set = true),
                            DeliveryTarget(id = "telegram", name = "Telegram", home_target_set = true),
                        ),
                ),
            )
        coEvery { mockApi.getCronJobs() } returns Response.success(emptyList())
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockkObject(ApiClient)
        every { ApiClient.hermesApi } returns mockApi
        every { mockApp.getString(com.m57.hermescontrol.R.string.cron_stop_requested) } returns
            "Stop requested for running job"
        every { mockApp.getString(com.m57.hermescontrol.R.string.cron_stop_nothing_to_stop) } returns
            "No run of this job is in flight"
        every { mockApp.getString(eq(com.m57.hermescontrol.R.string.cron_stop_failed), any()) } answers {
            val err = secondArg<Array<out Any>>().firstOrNull() ?: ""
            "Failed to stop job: $err"
        }
        every { mockApp.getString(eq(com.m57.hermescontrol.R.string.cron_toast_pause_failed), any()) } returns
            "Could not pause routine: HTTP 500"
        every { mockApp.getString(eq(com.m57.hermescontrol.R.string.cron_toast_delete_failed), any()) } returns
            "Could not delete routine: HTTP 500"
        stubEditorData()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `cron job deletion requires a current confirmed target`() {
        val vm = createViewModel()
        val job = CronJob(id = "j-del", name = "Doomed")
        vm.confirmDeleteJob()
        settle()
        assertNull(vm.uiState.value.deleteTarget)

        vm.requestDeleteJob(job)
        assertEquals(job, vm.uiState.value.deleteTarget)
        coVerify(exactly = 0) { mockApi.deleteCronJob(any()) }

        vm.dismissDeleteDialog()
        vm.confirmDeleteJob()
        settle()
        assertNull(vm.uiState.value.deleteTarget)
        coVerify(exactly = 0) { mockApi.deleteCronJob(any()) }

        vm.requestDeleteJob(job)
        vm.confirmDeleteJob()
        settle()
        assertNull(vm.uiState.value.deleteTarget)
        coVerify(exactly = 1) { mockApi.deleteCronJob("j-del") }
    }

    // ── Cron loading and mutations ──────────────────────────────────────

    @Test
    fun `pauseCronJob HTTP error reverts state and surfaces toast error`() {
        val job = CronJob("id1", "Job 1", null, "active", null, null)
        coEvery { mockApi.getCronJobs() } returns Response.success(listOf(job))
        coEvery { mockApi.pauseCronJob("id1") } returns Response.error<Unit>(500, "".toResponseBody(null))

        val vm = createViewModel()
        vm.loadCronJobs()
        settle()

        vm.pauseCronJob("id1")
        settle()

        assertEquals(
            "active",
            vm.uiState.value.jobs[0]
                .state,
        )
        assertNotNull(vm.uiState.value.toastMessage)
        assertTrue(
            vm.uiState.value.toastMessage!!
                .contains("HTTP 500"),
        )
    }

    @Test
    fun `deleteCronJob HTTP error reverts state and surfaces toast error`() {
        val job = CronJob("id1", "Job 1", null, null, null, null)
        coEvery { mockApi.getCronJobs() } returns Response.success(listOf(job))
        coEvery { mockApi.deleteCronJob("id1") } returns Response.error<Unit>(500, "".toResponseBody(null))

        val vm = createViewModel()
        vm.loadCronJobs()
        settle()

        vm.deleteCronJob("id1")
        settle()

        assertEquals(1, vm.uiState.value.jobs.size)
        assertNotNull(vm.uiState.value.toastMessage)
        assertTrue(
            vm.uiState.value.toastMessage!!
                .contains("HTTP 500"),
        )
    }

    @Test
    fun `stopCronJob guards against duplicate in-flight calls`() {
        val vm = createViewModel()
        coEvery { mockApi.cancelCronJob("job-dup") } returns
            Response.success(
                CronCancelResult(
                    cancelled = true,
                    execution_id = "e-1",
                    job_id = "job-dup",
                ),
            )
        coEvery { mockApi.getCronJobs() } returns Response.success(emptyList())

        vm.stopCronJob("job-dup")
        // Calling again while job-dup is in stoppingJobIds should be a no-op
        vm.stopCronJob("job-dup")
        settle()

        coVerify(exactly = 1) { mockApi.cancelCronJob("job-dup") }
    }

    @Test
    fun `editing a desktop job sends only the changed answer`() {
        val job =
            CronJob(
                id = "desktop",
                name = "Desktop",
                schedule = JsonPrimitive("0 8 15 * *"),
                prompt = "Original",
                script = "desktop.py",
                workdir = "/desktop",
                base_url = "https://example.com",
                context_from = listOf("other-job"),
            )
        coEvery { mockApi.getCronJob(job.id) } returns Response.success(job)
        coEvery { mockApi.updateCronJob(job.id, any()) } returns Response.success(job)
        val vm = createViewModel()
        vm.openEditJobDialog(job.id)
        settle()
        assertTrue(vm.uiState.value.editorState.schedule is RoutineSchedule.Custom)
        vm.updatePrompt("Changed")
        vm.saveEditor()
        settle()
        coVerify(exactly = 1) {
            mockApi.updateCronJob(job.id, match { it.updates == mapOf("prompt" to JsonPrimitive("Changed")) })
        }
    }

    // ── One-sentence routine handoff (#199) ─────────────────────────────

    private fun routineScope() = DataScope("gateway", "https://gateway.example", "default")

    private fun prepareRoutineAsk(
        connection: ConnectionStatus = ConnectionStatus.CONNECTED,
    ): Pair<CronJobsViewModel, DataScope> {
        val scope = routineScope()
        mockkObject(AuthManager)
        every { AuthManager.currentDataScope() } returns scope
        val vm = createViewModel()
        vm.scopeProvider = { scope }
        vm.routineAskConnection = { connection }
        return vm to scope
    }

    @Test
    fun `routine ask keeps text and shows the note while offline`() {
        val (vm, _) = prepareRoutineAsk(connection = ConnectionStatus.DISCONNECTED)
        var lookedUpModel = false
        vm.routineAskModelAvailable = {
            lookedUpModel = true
            true
        }
        vm.updateRoutineAskText("Every weekday at 8, summarize the news")
        vm.submitRoutineAsk { "Set up a routine: $it" }
        settle()

        val state = vm.uiState.value
        assertTrue(state.routineAskBlocked)
        assertEquals("Every weekday at 8, summarize the news", state.routineAskText)
        assertNull(state.routineAskHandoff)
        assertTrue("offline must not probe the model endpoint", !lookedUpModel)
    }

    @Test
    fun `routine ask keeps text when no model is connected`() {
        val (vm, _) = prepareRoutineAsk()
        vm.routineAskModelAvailable = { false }
        vm.updateRoutineAskText("Tomorrow at 9, remind me to call the bank")
        vm.submitRoutineAsk { "Set up a routine: $it" }
        settle()

        val state = vm.uiState.value
        assertTrue(state.routineAskBlocked)
        assertEquals("Tomorrow at 9, remind me to call the bank", state.routineAskText)
        assertNull(state.routineAskHandoff)
        assertTrue(!state.routineAskSubmitting)
    }

    @Test
    fun `routine ask hands off the prefixed sentence and clears only after the chat accepted it`() {
        val (vm, scope) = prepareRoutineAsk()
        var modelProfile: String? = "unset"
        vm.routineAskModelAvailable = { profile ->
            modelProfile = profile
            true
        }
        vm.updateRoutineAskText("Every weekday at 8, summarize the news")
        vm.submitRoutineAsk { "Set up a routine: $it" }
        settle()

        val handoff = vm.uiState.value.routineAskHandoff
        assertNotNull(handoff)
        assertEquals("Set up a routine: Every weekday at 8, summarize the news", handoff?.prompt)
        assertEquals("default", modelProfile)
        assertEquals("Every weekday at 8, summarize the news", vm.uiState.value.routineAskText)

        vm.consumeRoutineAskHandoff()
        assertNull(vm.uiState.value.routineAskHandoff)
        assertEquals("Every weekday at 8, summarize the news", vm.uiState.value.routineAskText)

        vm.clearRoutineAsk()
        assertEquals("", vm.uiState.value.routineAskText)
        assertTrue(!vm.uiState.value.routineAskBlocked)
    }

    @Test
    fun `editing the sentence during the model check drops the stale handoff`() {
        val (vm, _) = prepareRoutineAsk()
        val modelGate = CompletableDeferred<Boolean>()
        vm.routineAskModelAvailable = { modelGate.await() }
        vm.updateRoutineAskText("First sentence")
        vm.submitRoutineAsk { "Set up a routine: $it" }
        settle()
        assertTrue(vm.uiState.value.routineAskSubmitting)

        vm.updateRoutineAskText("Second sentence")
        modelGate.complete(true)
        settle()

        val state = vm.uiState.value
        assertNull(state.routineAskHandoff)
        assertEquals("Second sentence", state.routineAskText)
        assertTrue(!state.routineAskSubmitting)
    }
}
