package com.m57.hermescontrol.ui.tickets

import com.m57.hermescontrol.data.model.TicketsCreateResponse
import com.m57.hermescontrol.data.model.TicketsDraftResponse
import com.m57.hermescontrol.data.model.TicketsModelOption
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProject
import com.m57.hermescontrol.data.model.TicketsProjectsResponse
import com.m57.hermescontrol.data.model.TicketsRepositoryInfo
import com.m57.hermescontrol.data.model.TicketsSlots
import com.m57.hermescontrol.data.model.TicketsThread
import com.m57.hermescontrol.data.model.TicketsTicketDetail
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.model.TicketsWriteResponse
import com.m57.hermescontrol.data.model.isForeignAuthor
import com.m57.hermescontrol.data.remote.NetworkError
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.repository.TicketsRepository
import kotlinx.coroutines.CompletableDeferred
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

/** Writing actions of the ticket detail (#189): refusals, full slots, timeouts and no replay. */
@OptIn(ExperimentalCoroutinesApi::class)
class TicketsActionsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private class FakeRepository : TicketsRepository {
        var slots = TicketsSlots(max = 3, used = 1)
        var repositoryInfo: TicketsRepositoryInfo? = null
        var ticket =
            TicketsTicketDetail(
                number = 7,
                title = "t",
                author = "0x21sh",
                authorTrusted = true,
                phase = "open",
            )
        var writeResult: NetworkResult<TicketsWriteResponse> = NetworkResult.Success(TicketsWriteResponse(1))
        var writeGate: CompletableDeferred<Unit>? = null
        var readGate: CompletableDeferred<Unit>? = null
        val writes = mutableListOf<String>()
        val edits = mutableListOf<List<String>>()
        val merges = mutableListOf<Int>()
        val starts = mutableListOf<Triple<String, String?, Boolean>>()
        var detailCalls = 0

        override suspend fun getProjects(): NetworkResult<TicketsProjectsResponse> =
            NetworkResult.Success(TicketsProjectsResponse())

        override suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse> =
            NetworkResult.Success(
                TicketsOverviewResponse(
                    slots = slots,
                    models =
                        listOf(
                            TicketsModelOption("opus", "claude-opus"),
                            TicketsModelOption("deepseek", "deepseek", default = true),
                        ),
                ),
            )

        override suspend fun getTicketDetail(
            project: String,
            number: Int,
        ): NetworkResult<TicketsTicketDetailResponse> {
            detailCalls++
            readGate?.await()
            return NetworkResult.Success(
                TicketsTicketDetailResponse(slots = slots, ticket = ticket, repository = repositoryInfo),
            )
        }

        private suspend fun write(call: String): NetworkResult<TicketsWriteResponse> {
            writes += call
            writeGate?.await()
            return writeResult
        }

        override suspend fun setAssignee(
            project: String,
            number: Int,
            assigned: Boolean,
        ) = write("assignee $assigned")

        override suspend fun startAgent(
            project: String,
            number: Int,
            model: String,
        ) = startAgent(project, number, model, null, false)

        override suspend fun startAgent(
            project: String,
            number: Int,
            model: String,
            expectedUpdatedAt: String?,
            foreignConfirmed: Boolean,
        ): NetworkResult<TicketsWriteResponse> {
            starts += Triple(model, expectedUpdatedAt, foreignConfirmed)
            return write("start $model")
        }

        override suspend fun sendMessage(
            project: String,
            number: Int,
            text: String,
        ) = write("send $text")

        override suspend fun mergeTicket(
            project: String,
            number: Int,
        ): NetworkResult<TicketsWriteResponse> {
            merges += number
            return write("merge $number")
        }

        override suspend fun editTicket(
            project: String,
            number: Int,
            title: String,
            body: String,
            labels: List<String>,
        ): NetworkResult<TicketsWriteResponse> {
            edits += listOf(title, body, labels.joinToString(","))
            return write("edit $title")
        }

        override suspend fun draftTicket(
            project: String,
            text: String,
        ): NetworkResult<TicketsDraftResponse> = error("not used")

        override suspend fun createTicket(
            project: String,
            title: String,
            body: String,
            labels: List<String>,
        ): NetworkResult<TicketsCreateResponse> = error("not used")
    }

    private val repository = FakeRepository()
    private val viewModel by lazy { TicketDetailViewModel("homie", 7, repository) }

    private fun idle() = dispatcher.scheduler.advanceUntilIdle()

    private val state get() = viewModel.uiState.value

    private fun refusal(
        status: Int,
        code: String,
    ) = NetworkResult.Failure(
        NetworkError.Http(status, "x", rawBody = """{"version":1,"error":{"code":"$code","message":"m"}}"""),
    )

    private fun start() {
        viewModel.openStartDialog()
        idle()
        viewModel.confirmStart()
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
    fun `start needs the dialog, preselects the helper default and sends the chosen model once`() {
        viewModel.confirmStart()
        idle()
        assertTrue(repository.writes.isEmpty())

        viewModel.openStartDialog()
        assertFalse(state.startDialog!!.canConfirm)
        idle()
        assertEquals("deepseek", state.startDialog?.model)
        viewModel.selectModel("opus")
        viewModel.confirmStart()
        viewModel.confirmStart()
        idle()

        assertEquals(listOf("start opus"), repository.writes)
        assertNull(state.startDialog)
        assertEquals(TicketsAction.START, state.notice?.action)
    }

    @Test
    fun `full slots lock the start`() {
        repository.slots = TicketsSlots(max = 3, used = 4)
        start()

        assertEquals(TicketsStartBlock.SLOTS_FULL, state.startDialog?.block)
        assertTrue(repository.writes.isEmpty())
    }

    @Test
    fun `refused start shows the reason and reloads the ticket`() {
        listOf(
            "slots_full" to 409,
            "already_started" to 409,
            "bad_request" to 400,
            "issue_changed" to 409,
            "foreign_author" to 409,
            "no_write_permission" to 403,
        ).forEach { (code, status) ->
            repository.writeResult = refusal(status, code)
            val reads = repository.detailCalls
            start()

            assertEquals(code, state.problem?.code)
            assertFalse(state.problem!!.outcomeUnknown)
            // Once for the dialog, once after the refusal.
            assertEquals(reads + 2, repository.detailCalls)
            viewModel.dismissProblem()
        }
        assertEquals(6, repository.writes.size)
    }

    @Test
    fun `foreign author needs the second confirmation before start`() {
        repository.ticket =
            repository.ticket.copy(
                author = "outsider",
                authorTrusted = false,
                updatedAt = "2027-01-01T20:00:00Z",
            )
        viewModel.openStartDialog()
        idle()
        assertTrue(state.startDialog!!.foreignAuthor)
        assertFalse(state.startDialog!!.canConfirm)
        viewModel.confirmStart()
        idle()
        assertTrue(repository.writes.isEmpty())
        assertEquals(repository.starts, emptyList<Triple<String, String?, Boolean>>())

        viewModel.setForeignConfirmed(true)
        idle()
        assertTrue(state.startDialog!!.canConfirm)
        viewModel.confirmStart()
        idle()

        assertEquals(listOf("start deepseek"), repository.writes)
        assertEquals(
            listOf(Triple("deepseek", "2027-01-01T20:00:00Z", true)),
            repository.starts,
        )
    }

    @Test
    fun `trusted author starts without second confirmation and sends the shown updatedAt`() {
        repository.ticket =
            repository.ticket.copy(
                author = "someone",
                authorTrusted = true,
                updatedAt = "2027-01-01T20:00:00Z",
            )
        viewModel.openStartDialog()
        idle()
        assertFalse(state.startDialog!!.foreignAuthor)
        assertTrue(state.startDialog!!.canConfirm)
        viewModel.confirmStart()
        idle()

        assertEquals(
            listOf(Triple("deepseek", "2027-01-01T20:00:00Z", false)),
            repository.starts,
        )
    }

    @Test
    fun `read only repository locks the start dialog`() {
        repository.repositoryInfo = TicketsRepositoryInfo(repo = "0x21sh/homie", permission = "READ")
        start()

        assertEquals(TicketsStartBlock.NO_WRITE_PERMISSION, state.startDialog?.block)
        assertFalse(state.startDialog!!.canConfirm)
        assertTrue(repository.writes.isEmpty())
    }

    @Test
    fun `timed out start is never sent again, not even by later polls`() {
        listOf(
            refusal(504, "timeout"),
            refusal(503, "dev_unreachable"),
            NetworkResult.Failure(NetworkError.Connection("timeout", IOException("timeout"))),
            NetworkResult.Failure(NetworkError.Http(502, "Bad Gateway")),
        ).forEach { failure ->
            repository.writes.clear()
            repository.writeResult = failure
            val reads = repository.detailCalls
            start()
            viewModel.refresh()
            idle()
            viewModel.refresh(isPull = true)
            idle()

            assertEquals(listOf("start deepseek"), repository.writes)
            assertTrue(state.problem!!.outcomeUnknown)
            assertTrue(repository.detailCalls > reads)
        }
    }

    @Test
    fun `a write in flight blocks further writes`() {
        repository.writeGate = CompletableDeferred()
        viewModel.setDraft("answer")
        viewModel.sendMessage()
        idle()
        viewModel.sendMessage()
        viewModel.setAssignee(true)
        viewModel.openStartDialog()
        idle()

        assertEquals(listOf("send answer"), repository.writes)
        assertNull(state.startDialog)
        repository.writeGate?.complete(Unit)
        idle()
        assertNull(state.writing)
        assertEquals("", state.draft)
    }

    @Test
    fun `start stays locked until the ticket has been reloaded`() {
        viewModel.openStartDialog()
        idle()
        repository.readGate = CompletableDeferred()
        viewModel.confirmStart()
        idle()

        assertEquals(TicketsAction.START, state.writing)
        viewModel.openStartDialog()
        assertNull(state.startDialog)

        repository.readGate?.complete(Unit)
        idle()
        assertNull(state.writing)
    }

    @Test
    fun `failed message keeps the draft`() {
        repository.writeResult = refusal(504, "timeout")
        viewModel.setDraft("answer")
        viewModel.sendMessage()
        idle()

        assertEquals("answer", state.draft)
        assertTrue(state.problem!!.outcomeUnknown)
    }

    @Test
    fun `merge needs confirmation, writes once and reloads the ticket`() {
        viewModel.openMergeDialog(12)
        idle()
        assertEquals(12, state.mergeDialog)
        assertTrue(repository.writes.isEmpty())

        viewModel.dismissMergeDialog()
        idle()
        assertNull(state.mergeDialog)
        assertTrue(repository.writes.isEmpty())

        viewModel.openMergeDialog(12)
        viewModel.confirmMerge()
        viewModel.confirmMerge()
        idle()

        assertEquals(listOf("merge 7"), repository.writes)
        assertEquals(listOf(7), repository.merges)
        assertNull(state.mergeDialog)
        assertEquals(TicketsAction.MERGE, state.notice?.action)
        assertTrue(repository.detailCalls > 0)
    }

    @Test
    fun `refused merge shows not_mergeable and reloads without marking the outcome unknown`() {
        repository.writeResult = refusal(409, "not_mergeable")
        val reads = repository.detailCalls
        viewModel.openMergeDialog(12)
        viewModel.confirmMerge()
        idle()

        assertEquals(listOf("merge 7"), repository.writes)
        assertEquals("not_mergeable", state.problem?.code)
        assertFalse(state.problem!!.outcomeUnknown)
        assertEquals(reads + 1, repository.detailCalls)
        assertNull(state.writing)
    }

    @Test
    fun `timed out merge is reloaded and never sent again`() {
        repository.writeResult = refusal(504, "timeout")
        val reads = repository.detailCalls
        viewModel.openMergeDialog(12)
        viewModel.confirmMerge()
        idle()
        viewModel.refresh()
        idle()
        viewModel.refresh(isPull = true)
        idle()

        assertEquals(listOf("merge 7"), repository.writes)
        assertTrue(state.problem!!.outcomeUnknown)
        assertTrue(repository.detailCalls > reads)
    }

    @Test
    fun `merge stays locked while another write is in flight`() {
        repository.writeGate = CompletableDeferred()
        viewModel.openMergeDialog(12)
        viewModel.confirmMerge()
        idle()
        assertEquals(TicketsAction.MERGE, state.writing)
        viewModel.openMergeDialog(13)
        assertNull(state.mergeDialog)
        assertTrue(repository.writes.size == 1)

        repository.writeGate?.complete(Unit)
        idle()
        assertNull(state.writing)
    }

    @Test
    fun `assignment can be undone once`() {
        repository.ticket = repository.ticket.copy(thread = TicketsThread(id = "t"))
        repository.writeResult = NetworkResult.Success(TicketsWriteResponse(1, listOf("0x21sh")))
        viewModel.setAssignee(true)
        idle()
        assertTrue(state.notice!!.canUndo)

        viewModel.setAssignee(!state.notice!!.assigned, canUndo = false)
        idle()

        assertEquals(listOf("assignee true", "assignee false"), repository.writes)
        assertFalse(state.notice!!.canUndo)
    }

    @Test
    fun `lost GitHub answer is unclear for an assignment but refuses a start`() {
        val error = refusal(502, "github_unavailable").error

        assertTrue(classifyTicketsWrite(TicketsAction.ASSIGN, error).outcomeUnknown)
        assertTrue(classifyTicketsWrite(TicketsAction.EDIT, error).outcomeUnknown)
        assertFalse(classifyTicketsWrite(TicketsAction.START, error).outcomeUnknown)
        assertFalse(classifyTicketsWrite(TicketsAction.EDIT, refusal(403, "not_allowed").error).outcomeUnknown)
    }

    @Test
    fun `a plugin without write routes is reported as such`() {
        val problem = classifyTicketsWrite(TicketsAction.START, NetworkError.Http(405, "Method Not Allowed"))
        assertEquals(TICKETS_CODE_NOT_SUPPORTED, problem.code)
        assertFalse(problem.outcomeUnknown)
    }

    @Test
    fun `edit prefills from detail saves trimmed title and parsed labels once`() {
        repository.ticket =
            repository.ticket.copy(
                title = "Old title",
                body = "Old body",
                labels = listOf("bug", "tickets"),
            )
        viewModel.refresh()
        idle()
        viewModel.openEditor()
        assertEquals("Old title", state.edit?.title)
        assertEquals("Old body", state.edit?.body)
        assertEquals("bug, tickets", state.edit?.labelsInput)
        assertTrue(state.edit!!.canSave)

        viewModel.setEditTitle("New title\nline")
        assertEquals("New title line", state.edit?.title)
        viewModel.setEditTitle("  New title  ")
        viewModel.setEditBody("New body")
        viewModel.setEditLabels(" bug, enhancement ,bug ")
        viewModel.saveEdit()
        viewModel.saveEdit()
        idle()

        assertEquals(listOf(listOf("New title", "New body", "bug,enhancement")), repository.edits)
        assertEquals(listOf("edit New title"), repository.writes)
        assertNull(state.edit)
        assertEquals(TicketsAction.EDIT, state.notice?.action)
        assertTrue(repository.detailCalls >= 2)
    }

    @Test
    fun `edit saves without messaging an active thread and hints about it`() {
        repository.ticket =
            repository.ticket.copy(
                title = "T",
                body = "B",
                thread = TicketsThread(id = "thr_1", status = "running"),
            )
        viewModel.refresh()
        idle()
        viewModel.openEditor()
        assertTrue(ticketsThreadActive(state.detail?.ticket?.thread))
        viewModel.setEditBody("New body")
        viewModel.saveEdit()
        idle()

        assertEquals(listOf("edit T"), repository.writes)
        assertFalse(repository.writes.any { it.startsWith("send") })
        assertFalse(ticketsThreadActive(TicketsThread(id = "thr_1", status = "done")))
    }

    @Test
    fun `edit blocks blank title and body before calling the repository`() {
        viewModel.refresh()
        idle()
        viewModel.openEditor()
        viewModel.setEditTitle("   ")
        viewModel.setEditBody("Body")
        assertFalse(state.edit!!.canSave)
        viewModel.saveEdit()
        idle()
        viewModel.setEditTitle("Title")
        viewModel.setEditBody("   ")
        assertFalse(state.edit!!.canSave)
        viewModel.saveEdit()
        idle()

        assertTrue(repository.edits.isEmpty())
        assertNull(repository.writes.find { it.startsWith("edit") })
    }

    @Test
    fun `edit refusal stays retryable and an unclear save is never sent again`() {
        viewModel.refresh()
        idle()
        viewModel.openEditor()
        viewModel.setEditTitle("Title")
        viewModel.setEditBody("Body")
        repository.writeResult = refusal(400, "bad_request")
        viewModel.saveEdit()
        idle()
        assertEquals(1, repository.edits.size)
        assertFalse(state.edit!!.problem!!.outcomeUnknown)
        assertTrue(state.edit!!.canSave)

        repository.writeResult = refusal(504, "timeout")
        val reads = repository.detailCalls
        viewModel.saveEdit()
        idle()
        assertEquals(2, repository.edits.size)
        assertTrue(state.edit!!.problem!!.outcomeUnknown)
        assertFalse(state.edit!!.canSave)
        assertTrue(repository.detailCalls > reads)

        viewModel.saveEdit()
        idle()
        assertEquals(2, repository.edits.size)
    }

    @Test
    fun `author trust comes from the server instead of a pinned owner`() {
        assertFalse(isForeignAuthor(true))
        assertTrue(isForeignAuthor(false))
        assertTrue(isForeignAuthor(null))
    }

    @Test
    fun `helper authorTrusted decides without a pinned owner fallback`() {
        assertFalse(isForeignAuthor(TicketsTicketDetail(author = "someone", authorTrusted = true)))
        assertTrue(isForeignAuthor(TicketsTicketDetail(author = "0x21sh", authorTrusted = false)))
        assertTrue(isForeignAuthor(TicketsTicketDetail(author = "0x21sh")))
    }
}
