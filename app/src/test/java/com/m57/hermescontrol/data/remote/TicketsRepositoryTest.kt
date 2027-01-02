package com.m57.hermescontrol.data.remote

import com.m57.hermescontrol.data.model.TicketsCheckResponse
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.repository.TicketsRepositoryImpl
import com.m57.hermescontrol.data.repository.parseTicketsErrorBody
import com.m57.hermescontrol.ui.tickets.TicketsFailure
import com.m57.hermescontrol.ui.tickets.classifyTicketsError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class TicketsRepositoryTest {
    private lateinit var mockServer: MockWebServer
    private lateinit var repository: TicketsRepositoryImpl

    @Before
    fun setUp() {
        mockServer = MockWebServer()
        mockServer.start()
        val api =
            Retrofit
                .Builder()
                .baseUrl(mockServer.url("/"))
                .addConverterFactory(OkHttpProvider.json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(HermesApiService::class.java)
        repository =
            TicketsRepositoryImpl(
                apiProvider = { api },
                ioDispatcher = Dispatchers.Unconfined,
                writeApiProvider = { api },
            )
    }

    @After
    fun tearDown() {
        mockServer.shutdown()
    }

    @Test
    fun `overview request uses the v1 route and camelCase plugin fields`() =
        runBlocking {
            mockServer.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "version": 1, "project": "homie", "generatedAt": "2027-01-01T21:08:13Z",
                          "t3Available": true,
                          "slots": {"max": 3, "used": 1, "occupiedBy": [{"ticket": "homie#169", "status": "running"}]},
                          "models": [{"id": "opus", "model": "claude-opus-5-6", "default": false}],
                          "tickets": [{
                            "number": 169, "title": "Resume at first unread", "url": "https://github.com/0x21sh/homie/issues/169",
                            "author": "0x21sh", "assignees": [], "labels": ["ux"],
                            "updatedAt": "2027-01-01T20:39:53Z", "phase": "pr_open", "reason": "ci_running",
                            "pullRequests": [{"number": 182, "url": "https://github.com/0x21sh/homie/pull/182", "draft": false, "ci": "running"}],
                            "thread": {"id": "thr_1", "status": "waiting", "model": "opus", "link": "https://app.t3.codes/t/1", "updatedAt": "2027-01-01T20:30:00Z"}
                          }]
                        }
                        """.trimIndent(),
                    ),
            )
            val result = repository.getOverview("homie")
            assertEquals("/api/plugins/homie-tickets/overview?project=homie", mockServer.takeRequest().path)
            val body = (result as NetworkResult.Success<TicketsOverviewResponse>).data
            assertEquals("2027-01-01T21:08:13Z", body.generatedAt)
            assertTrue(body.t3Available)
            assertEquals(1, body.slots?.used)
            assertEquals(
                "homie#169",
                body.slots
                    ?.occupiedBy
                    ?.single()
                    ?.ticket,
            )
            assertEquals(1, body.models.size)
            val ticket = body.tickets.single()
            assertEquals("2027-01-01T20:39:53Z", ticket.updatedAt)
            assertEquals("running", ticket.pullRequests.single().ci)
            assertEquals("https://app.t3.codes/t/1", ticket.thread?.link)
        }

    @Test
    fun `projects request uses the projects route and parses versions and project state`() =
        runBlocking {
            mockServer.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "version": 1, "generatedAt": "2027-01-01T21:08:13Z", "t3Available": true,
                          "runningVersion": "1.2.0", "installedVersion": "1.3.0", "helperVersion": "0.4.0",
                          "projects": [{
                            "key": "homie", "name": "homie", "repo": "0x21sh/homie",
                            "allowed": true, "usable": true, "canStart": false,
                            "reason": "not_allowed", "reasonText": "Nicht freigegeben"
                          }]
                        }
                        """.trimIndent(),
                    ),
            )
            val result = repository.getProjects()
            assertEquals("/api/plugins/homie-tickets/projects", mockServer.takeRequest().path)
            val body = (result as NetworkResult.Success).data
            assertEquals("1.2.0", body.runningVersion)
            assertEquals("1.3.0", body.installedVersion)
            assertEquals("0.4.0", body.helperVersion)
            val project = body.projects.single()
            assertEquals("homie", project.key)
            assertEquals(false, project.canStart)
            assertEquals("not_allowed", project.reason)
        }

    @Test
    fun `overview parses viewer, repository state and author trust from the server`() =
        runBlocking {
            mockServer.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "version": 1, "project": "webshop", "viewer": "octocat",
                          "repository": {"repo": "0x21sh/webshop", "allowed": false,
                            "canStart": false, "reason": "not_allowed", "reasonText": "Nur ansehen"},
                          "tickets": [{"number": 7, "title": "x", "author": "stranger", "authorTrusted": false}]
                        }
                        """.trimIndent(),
                    ),
            )
            val result = repository.getOverview("webshop")
            assertEquals("/api/plugins/homie-tickets/overview?project=webshop", mockServer.takeRequest().path)
            val body = (result as NetworkResult.Success<TicketsOverviewResponse>).data
            assertEquals("octocat", body.viewer)
            assertEquals(false, body.repository?.canStart)
            assertEquals("not_allowed", body.repository?.reason)
            assertEquals(false, body.tickets.single().authorTrusted)
        }

    @Test
    fun `detail request uses the v1 route and keeps unknown values as strings`() =
        runBlocking {
            mockServer.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "version": 1, "project": "homie", "generatedAt": "2027-01-01T21:08:13Z",
                          "t3Available": false, "slots": {"max": 3, "used": null, "occupiedBy": []},
                          "ticket": {
                            "number": 169, "title": "Resume at first unread", "url": "https://github.com/0x21sh/homie/issues/169",
                            "author": "0x21sh", "assignees": [], "labels": [],
                            "updatedAt": "2027-01-01T20:39:53Z", "phase": "future_phase", "reason": "future_reason",
                            "pullRequests": [], "thread": {"id": "thr_1", "status": null, "model": null, "link": null, "updatedAt": null},
                            "body": "Issue body"
                          },
                          "messages": [{"role": "assistant", "text": "Latest message"}]
                        }
                        """.trimIndent(),
                    ),
            )
            val result = repository.getTicketDetail("homie", 169)
            assertEquals("/api/plugins/homie-tickets/tickets/homie/169", mockServer.takeRequest().path)
            val body = (result as NetworkResult.Success<TicketsTicketDetailResponse>).data
            assertEquals("future_phase", body.ticket?.phase)
            assertEquals("future_reason", body.ticket?.reason)
            assertEquals("Issue body", body.ticket?.body)
            assertEquals("Latest message", body.messages.single().text)
            assertNull(body.ticket?.thread?.model)
            assertTrue(!body.t3Available)
        }

    @Test
    fun `plugin errors keep their envelope and classify 404 without envelope as missing plugin`() =
        runBlocking {
            repeat(3) {
                mockServer.enqueue(
                    MockResponse()
                        .setResponseCode(503)
                        .setBody("""{"version":1,"error":{"code":"dev_unreachable","message":"ssh failed"}}"""),
                )
            }
            val devFailure = repository.getOverview("homie") as NetworkResult.Failure
            val devHttp = devFailure.error as NetworkError.Http
            assertEquals("dev_unreachable", parseTicketsErrorBody(devHttp.rawBody)?.code)
            assertEquals(TicketsFailure.DevUnreachable, classifyTicketsError(devHttp))

            mockServer.enqueue(MockResponse().setResponseCode(404))
            val missing = repository.getOverview("homie") as NetworkResult.Failure
            assertEquals(TicketsFailure.PluginMissing, classifyTicketsError(missing.error))

            mockServer.enqueue(MockResponse().setResponseCode(200).setBody("{not json"))
            val invalid = repository.getOverview("homie") as NetworkResult.Failure
            assertTrue(classifyTicketsError(invalid.error) is TicketsFailure.General)
        }

    @Test
    fun `write routes carry the fixed method, path and JSON body`() =
        runBlocking {
            repeat(4) { mockServer.enqueue(MockResponse().setBody("""{"version":1,"assignees":["0x21sh"]}""")) }
            repository.setAssignee("homie", 7, assigned = true)
            repository.setAssignee("homie", 7, assigned = false)
            repository.startAgent("homie", 7, "opus")
            repository.sendMessage("homie", 7, "a \"quoted\"\nanswer")

            val sent = List(4) { mockServer.takeRequest() }
            val ticket = "/api/plugins/homie-tickets/tickets/homie/7"
            assertEquals(
                listOf(
                    "PUT $ticket/assignee",
                    "DELETE $ticket/assignee",
                    "POST $ticket/start",
                    "POST $ticket/messages",
                ),
                sent.map { "${it.method} ${it.path}" },
            )
            assertEquals("""{"model":"opus"}""", sent[2].body.readUtf8())
            assertEquals(
                "a \"quoted\"\nanswer",
                Json
                    .parseToJsonElement(sent[3].body.readUtf8())
                    .jsonObject
                    .getValue("text")
                    .jsonPrimitive.content,
            )
            assertTrue(sent[2].getHeader("Content-Type")!!.startsWith("application/json"))
        }

    @Test
    fun `start sends the shown updatedAt and foreign confirmation when given`() =
        runBlocking {
            mockServer.enqueue(MockResponse().setBody("""{"version":1}"""))
            repository.startAgent("homie", 7, "opus", "2027-01-01T20:00:00Z", foreignConfirmed = true)
            val body =
                Json
                    .parseToJsonElement(mockServer.takeRequest().body.readUtf8())
                    .jsonObject
            assertEquals("opus", body.getValue("model").jsonPrimitive.content)
            assertEquals("2027-01-01T20:00:00Z", body.getValue("updatedAt").jsonPrimitive.content)
            assertEquals("true", body.getValue("foreignConfirmed").jsonPrimitive.content)
        }

    @Test
    fun `merge route posts once without retry and returns the merged pull request`() =
        runBlocking {
            mockServer.enqueue(
                MockResponse().setBody("""{"version":1,"project":"homie","number":7,"mergedPullRequest":12}"""),
            )
            val result = repository.mergeTicket("homie", 7)
            val request = mockServer.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/api/plugins/homie-tickets/tickets/homie/7/merge", request.path)
            assertTrue(result is NetworkResult.Success)
            val body = (result as NetworkResult.Success).data
            assertEquals(1, body.version)

            mockServer.enqueue(MockResponse().setResponseCode(504))
            assertTrue(repository.mergeTicket("homie", 7) is NetworkResult.Failure)
            assertEquals(2, mockServer.requestCount)
        }

    @Test
    fun `failed writes are sent exactly once`() =
        runBlocking {
            listOf(503, 504, 429).forEach { status ->
                mockServer.enqueue(MockResponse().setResponseCode(status))
                assertTrue(repository.startAgent("homie", 7, "opus") is NetworkResult.Failure)
            }
            assertEquals(3, mockServer.requestCount)
        }

    @Test
    fun `draft and create routes carry the fixed path and JSON body`() =
        runBlocking {
            mockServer.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """
                    {"version":1,"promptVersion":"ticket-draft-v1","draft":{"title":"T","body":"## Goal","labels":["bug"]}}
                    """.trimIndent(),
                ),
            )
            val draft = repository.draftTicket("homie", "Bitte Ticket anlegen")
            val draftRequest = mockServer.takeRequest()
            assertEquals("/api/plugins/homie-tickets/draft", draftRequest.path)
            assertEquals("POST", draftRequest.method)
            val draftBody = Json.parseToJsonElement(draftRequest.body.readUtf8()).jsonObject
            assertEquals("homie", draftBody.getValue("project").jsonPrimitive.content)
            assertEquals("Bitte Ticket anlegen", draftBody.getValue("text").jsonPrimitive.content)
            assertEquals("T", (draft as NetworkResult.Success).data.draft?.title)

            mockServer.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """{"version":1,"project":"homie","number":205,"url":"https://github.com/0x21sh/homie/issues/205"}""",
                ),
            )
            val created = repository.createTicket("homie", "Title", "Body", listOf("bug", "tickets"))
            val createRequest = mockServer.takeRequest()
            assertEquals("/api/plugins/homie-tickets/tickets", createRequest.path)
            assertEquals("POST", createRequest.method)
            val createBody = Json.parseToJsonElement(createRequest.body.readUtf8()).jsonObject
            assertEquals("homie", createBody.getValue("project").jsonPrimitive.content)
            assertEquals("Title", createBody.getValue("title").jsonPrimitive.content)
            assertEquals("Body", createBody.getValue("body").jsonPrimitive.content)
            assertEquals(
                listOf("bug", "tickets"),
                createBody.getValue("labels").jsonArray.map { it.jsonPrimitive.content },
            )
            assertEquals(205, (created as NetworkResult.Success).data.number)
        }

    @Test
    fun `edit route puts the fixed path and JSON body once`() =
        runBlocking {
            mockServer.enqueue(
                MockResponse().setResponseCode(200).setBody("""{"version":1,"project":"homie","number":7}"""),
            )
            val result = repository.editTicket("homie", 7, "New title", "New body", listOf("bug", "tickets"))
            val request = mockServer.takeRequest()
            assertEquals("PUT", request.method)
            assertEquals("/api/plugins/homie-tickets/tickets/homie/7", request.path)
            val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
            assertEquals("New title", body.getValue("title").jsonPrimitive.content)
            assertEquals("New body", body.getValue("body").jsonPrimitive.content)
            assertEquals(
                listOf("bug", "tickets"),
                body.getValue("labels").jsonArray.map { it.jsonPrimitive.content },
            )
            assertTrue(result is NetworkResult.Success)
            assertEquals(1, (result as NetworkResult.Success).data.version)

            mockServer.enqueue(MockResponse().setResponseCode(504))
            assertTrue(repository.editTicket("homie", 7, "New title", "New body", emptyList()) is NetworkResult.Failure)
            assertEquals(2, mockServer.requestCount)
        }

    @Test
    fun `failed draft and create requests are sent once`() =
        runBlocking {
            repeat(2) { mockServer.enqueue(MockResponse().setResponseCode(504)) }
            assertTrue(repository.draftTicket("homie", "note") is NetworkResult.Failure)
            assertTrue(repository.createTicket("homie", "Title", "Body", emptyList()) is NetworkResult.Failure)
            assertEquals(2, mockServer.requestCount)
        }

    @Test
    fun `check request parses versions and prerequisite checks`() =
        runBlocking {
            mockServer.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "version": 1, "ok": false, "runningVersion": "1.3.0", "installedVersion": "1.4.0",
                          "helperVersion": "0.3.0", "requiredHelperVersion": "0.3.0",
                          "checks": [{"name": "gh", "ok": false, "message": "gh ist nicht angemeldet", "nextStep": "gh auth login"}]
                        }
                        """.trimIndent(),
                    ),
            )
            val result = repository.getCheck()
            assertEquals("/api/plugins/homie-tickets/check", mockServer.takeRequest().path)
            val body = (result as NetworkResult.Success<TicketsCheckResponse>).data
            assertTrue(!body.ok)
            assertEquals("1.3.0", body.runningVersion)
            assertEquals("1.4.0", body.installedVersion)
            assertEquals("0.3.0", body.helperVersion)
            val item = body.checks.single()
            assertEquals("gh", item.name)
            assertEquals("gh auth login", item.nextStep)
        }
}
