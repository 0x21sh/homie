package com.m57.hermescontrol.ui.tickets

import com.m57.hermescontrol.data.model.TicketsCreateResponse
import com.m57.hermescontrol.data.model.TicketsDraft
import com.m57.hermescontrol.data.model.TicketsDraftResponse
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProjectsResponse
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.model.TicketsWriteResponse
import com.m57.hermescontrol.data.remote.NetworkError
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** Ticket creation flow (#202): draft, edit, one-shot create and unknown outcome. */
@OptIn(ExperimentalCoroutinesApi::class)
class TicketsCreateViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private class FakeRepository : TicketsRepository {
        var draftResult: NetworkResult<TicketsDraftResponse> =
            NetworkResult.Success(
                TicketsDraftResponse(
                    draft = TicketsDraft(title = " Draf title ", body = "## Goal\n\nBody", labels = listOf("bug")),
                ),
            )
        var createResult: NetworkResult<TicketsCreateResponse> =
            NetworkResult.Success(
                TicketsCreateResponse(number = 205, url = "https://github.com/0x21sh/homie/issues/205"),
            )
        val draftCalls = mutableListOf<String>()
        val createCalls = mutableListOf<List<String>>()

        override suspend fun getProjects(): NetworkResult<TicketsProjectsResponse> =
            NetworkResult.Success(TicketsProjectsResponse())

        override suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse> =
            NetworkResult.Success(TicketsOverviewResponse())

        override suspend fun getTicketDetail(
            project: String,
            number: Int,
        ): NetworkResult<TicketsTicketDetailResponse> = NetworkResult.Success(TicketsTicketDetailResponse())

        override suspend fun setAssignee(
            project: String,
            number: Int,
            assigned: Boolean,
        ): NetworkResult<TicketsWriteResponse> = error("not used")

        override suspend fun startAgent(
            project: String,
            number: Int,
            model: String,
        ): NetworkResult<TicketsWriteResponse> = error("not used")

        override suspend fun sendMessage(
            project: String,
            number: Int,
            text: String,
        ): NetworkResult<TicketsWriteResponse> = error("not used")

        override suspend fun mergeTicket(
            project: String,
            number: Int,
        ): NetworkResult<TicketsWriteResponse> = error("not used")

        override suspend fun draftTicket(
            project: String,
            text: String,
        ): NetworkResult<TicketsDraftResponse> {
            draftCalls += text
            return draftResult
        }

        override suspend fun createTicket(
            project: String,
            title: String,
            body: String,
            labels: List<String>,
        ): NetworkResult<TicketsCreateResponse> {
            createCalls += listOf(title, body, labels.joinToString(","))
            return createResult
        }
    }

    private val repository = FakeRepository()
    private val viewModel by lazy { TicketsCreateViewModel("homie", repository) }
    private val state get() = viewModel.uiState.value

    private fun idle() = dispatcher.scheduler.advanceUntilIdle()

    private fun prepared() {
        viewModel.setNote("  Bitte Ticket anlegen  ")
        viewModel.draft()
        idle()
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `draft populates editable fields and edit note keeps the draft`() {
        viewModel.setNote("Bitte Ticket anlegen")
        viewModel.draft()
        assertEquals(TicketsCreateStage.DRAFTING, state.stage)
        idle()

        assertEquals(TicketsCreateStage.REVIEW, state.stage)
        assertEquals("Draf title", state.title)
        assertEquals("## Goal\n\nBody", state.body)
        assertEquals("bug", state.labelsInput)
        assertEquals(listOf("Bitte Ticket anlegen"), repository.draftCalls)

        viewModel.setTitle("My title")
        viewModel.setBody("My\nbody")
        viewModel.setLabelsInput("bug, enhancement, bug")
        assertEquals(listOf("bug", "enhancement"), state.parsedLabels)
        viewModel.editNote()
        assertEquals(TicketsCreateStage.INPUT, state.stage)
        assertEquals("Bitte Ticket anlegen", state.note)
        assertEquals("My title", state.title)
        assertTrue(repository.createCalls.isEmpty())
    }

    @Test
    fun `draft failure keeps the note and reports the failure`() {
        viewModel.setNote("note")
        repository.draftResult =
            NetworkResult.Failure(
                NetworkError.Http(
                    503,
                    "x",
                    rawBody = """{"version":1,"error":{"code":"dev_unreachable","message":"m"}}""",
                ),
            )
        viewModel.draft()
        idle()
        assertEquals(TicketsCreateStage.INPUT, state.stage)
        assertEquals("note", state.note)
        assertEquals(TicketsFailure.DevUnreachable, state.draftFailure)

        repository.draftResult = NetworkResult.Failure(NetworkError.Http(502, "x"))
        viewModel.draft()
        idle()
        assertEquals("note", state.note)
        assertTrue(repository.createCalls.isEmpty())
    }

    @Test
    fun `append dictation trims and separates words`() {
        viewModel.setNote("  Erster Teil")
        viewModel.appendNote("  zweiter Teil ")
        assertEquals("  Erster Teil zweiter Teil", state.note)
        viewModel.appendNote("   ")
        assertEquals("  Erster Teil zweiter Teil", state.note)
    }

    @Test
    fun `create sends trimmed title body and parsed labels once, then shows the created ticket`() {
        prepared()
        viewModel.setTitle("  Title  ")
        viewModel.setBody("Body")
        viewModel.setLabelsInput("bug, tickets, bug")
        viewModel.create()
        assertEquals(TicketsCreateStage.CREATING, state.stage)
        viewModel.create()
        idle()

        assertEquals(TicketsCreateStage.CREATED, state.stage)
        assertEquals(205, state.created?.number)
        assertEquals(listOf(listOf("Title", "Body", "bug,tickets")), repository.createCalls)
    }

    @Test
    fun `refused create keeps the draft and allows an explicit retry`() {
        prepared()
        repository.createResult =
            NetworkResult.Failure(
                NetworkError.Http(400, "x", rawBody = """{"version":1,"error":{"code":"bad_request","message":"m"}}"""),
            )
        viewModel.create()
        idle()
        assertEquals(TicketsCreateStage.REVIEW, state.stage)
        assertFalse(state.createProblem!!.outcomeUnknown)
        assertEquals("bad_request", state.createProblem?.code)
        assertEquals("Draf title", state.title)

        repository.createResult =
            NetworkResult.Success(
                TicketsCreateResponse(number = 206, url = "https://github.com/0x21sh/homie/issues/206"),
            )
        viewModel.create()
        idle()
        assertEquals(TicketsCreateStage.CREATED, state.stage)
        assertEquals(2, repository.createCalls.size)
    }

    @Test
    fun `timeout or lost connection marks the outcome unknown and never resends automatically`() {
        listOf(
            NetworkResult.Failure(
                NetworkError.Http(504, "x", rawBody = """{"version":1,"error":{"code":"timeout","message":"m"}}"""),
            ),
            NetworkResult.Failure(NetworkError.Connection("timeout", IOException("timeout"))),
            NetworkResult.Failure(NetworkError.Http(502, "Bad Gateway")),
        ).forEach { failure ->
            repository.createCalls.clear()
            repository.createResult = failure
            prepared()
            viewModel.create()
            idle()
            assertEquals(TicketsCreateStage.REVIEW, state.stage)
            assertTrue(state.createProblem!!.outcomeUnknown)
            // Further taps and edits do not resend the write.
            viewModel.create()
            idle()
            assertEquals(1, repository.createCalls.size)
            assertEquals(TicketsCreateStage.REVIEW, state.stage)
            assertNull(state.created)
        }
    }

    @Test
    fun `create without a number is treated as an unknown outcome`() {
        prepared()
        repository.createResult = NetworkResult.Success(TicketsCreateResponse(number = 0, url = ""))
        viewModel.create()
        idle()
        assertEquals(TicketsCreateStage.REVIEW, state.stage)
        assertTrue(state.createProblem?.outcomeUnknown == true)
    }
}
