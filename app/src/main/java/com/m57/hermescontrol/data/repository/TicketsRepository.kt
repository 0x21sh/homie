package com.m57.hermescontrol.data.repository

import com.m57.hermescontrol.data.model.TicketsCheckResponse
import com.m57.hermescontrol.data.model.TicketsCreateResponse
import com.m57.hermescontrol.data.model.TicketsDraftResponse
import com.m57.hermescontrol.data.model.TicketsErrorBody
import com.m57.hermescontrol.data.model.TicketsErrorEnvelope
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsProjectsResponse
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.model.TicketsWriteResponse
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.remote.NetworkError
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.OkHttpProvider
import com.m57.hermescontrol.data.remote.safeApiCall
import com.m57.hermescontrol.data.remote.safeApiRead
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import retrofit2.Response

/** Alias the v1 plugin served before GET /projects existed. */
const val LEGACY_TICKETS_PROJECT = "homie"

interface TicketsRepository {
    suspend fun getProjects(): NetworkResult<TicketsProjectsResponse>

    /** Plugin/helper versions and the helper's prerequisite checks for the setup checklist. */
    suspend fun getCheck(): NetworkResult<TicketsCheckResponse> =
        NetworkResult.Failure(NetworkError.Http(404, "Not Found"))

    suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse>

    suspend fun getTicketDetail(
        project: String,
        number: Int,
    ): NetworkResult<TicketsTicketDetailResponse>

    /** The writes below are sent exactly once. After a failure, reload instead of calling again. */
    suspend fun setAssignee(
        project: String,
        number: Int,
        assigned: Boolean,
    ): NetworkResult<TicketsWriteResponse>

    suspend fun startAgent(
        project: String,
        number: Int,
        model: String,
    ): NetworkResult<TicketsWriteResponse>

    /**
     * Start with the issue state the user saw and, for foreign authors, their explicit confirmation.
     * Defaults to the old call for implementations and callers from before #210.
     */
    suspend fun startAgent(
        project: String,
        number: Int,
        model: String,
        expectedUpdatedAt: String?,
        foreignConfirmed: Boolean,
    ): NetworkResult<TicketsWriteResponse> = startAgent(project, number, model)

    suspend fun mergeTicket(
        project: String,
        number: Int,
    ): NetworkResult<TicketsWriteResponse>

    suspend fun sendMessage(
        project: String,
        number: Int,
        text: String,
    ): NetworkResult<TicketsWriteResponse>

    /** Turns a rough note into an editable draft; nothing is created. */
    suspend fun draftTicket(
        project: String,
        text: String,
    ): NetworkResult<TicketsDraftResponse>

    /** Creates the issue once. Never retried; after a timeout reload instead of sending again. */
    suspend fun createTicket(
        project: String,
        title: String,
        body: String,
        labels: List<String>,
    ): NetworkResult<TicketsCreateResponse>

    /** Replaces title, body and labels once. Never retried; after a timeout reload the ticket. */
    suspend fun editTicket(
        project: String,
        number: Int,
        title: String,
        body: String,
        labels: List<String>,
    ): NetworkResult<TicketsWriteResponse> = NetworkResult.Failure(NetworkError.Http(404, "Not Found"))
}

/** The plugin's v1 contract uses camelCase field names, unlike the rest of the gateway. */
private val ticketsJson = Json { ignoreUnknownKeys = true }

class TicketsRepositoryImpl(
    private val apiProvider: () -> HermesApiService = { ApiClient.hermesApi },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val writeApiProvider: () -> HermesApiService = { ApiClient.ticketsWriteApi() },
) : TicketsRepository {
    override suspend fun getProjects(): NetworkResult<TicketsProjectsResponse> =
        withContext(ioDispatcher) {
            readTicketsJson(TicketsProjectsResponse.serializer()) {
                apiProvider().getTicketsProjectsRaw()
            }
        }

    override suspend fun getCheck(): NetworkResult<TicketsCheckResponse> =
        withContext(ioDispatcher) {
            readTicketsJson(TicketsCheckResponse.serializer()) {
                apiProvider().getTicketsCheckRaw()
            }
        }

    override suspend fun getOverview(project: String): NetworkResult<TicketsOverviewResponse> =
        withContext(ioDispatcher) {
            readTicketsJson(TicketsOverviewResponse.serializer()) {
                apiProvider().getTicketsOverviewRaw(project)
            }
        }

    override suspend fun getTicketDetail(
        project: String,
        number: Int,
    ): NetworkResult<TicketsTicketDetailResponse> =
        withContext(ioDispatcher) {
            readTicketsJson(TicketsTicketDetailResponse.serializer()) {
                apiProvider().getTicketDetailRaw(project, number)
            }
        }

    override suspend fun setAssignee(
        project: String,
        number: Int,
        assigned: Boolean,
    ): NetworkResult<TicketsWriteResponse> =
        writeTicketsJson {
            if (assigned) {
                assignTicket(project, number, JsonObject(emptyMap()))
            } else {
                unassignTicket(project, number)
            }
        }

    override suspend fun startAgent(
        project: String,
        number: Int,
        model: String,
    ): NetworkResult<TicketsWriteResponse> = startAgent(project, number, model, null, false)

    override suspend fun startAgent(
        project: String,
        number: Int,
        model: String,
        expectedUpdatedAt: String?,
        foreignConfirmed: Boolean,
    ): NetworkResult<TicketsWriteResponse> =
        writeTicketsJson {
            startTicketAgent(
                project,
                number,
                buildJsonObject {
                    put("model", model)
                    expectedUpdatedAt?.takeIf { it.isNotBlank() }?.let { put("updatedAt", it) }
                    if (foreignConfirmed) put("foreignConfirmed", true)
                },
            )
        }

    override suspend fun mergeTicket(
        project: String,
        number: Int,
    ): NetworkResult<TicketsWriteResponse> = writeTicketsJson { mergeTicket(project, number) }

    override suspend fun sendMessage(
        project: String,
        number: Int,
        text: String,
    ): NetworkResult<TicketsWriteResponse> =
        writeTicketsJson { sendTicketMessage(project, number, buildJsonObject { put("text", text) }) }

    override suspend fun draftTicket(
        project: String,
        text: String,
    ): NetworkResult<TicketsDraftResponse> =
        withContext(ioDispatcher) {
            val result =
                safeApiCall<JsonElement>(retries = 0) {
                    apiProvider().draftTicket(
                        buildJsonObject {
                            put("project", project)
                            put("text", text)
                        },
                    )
                }
            decodeTicketsJson(TicketsDraftResponse.serializer(), result)
        }

    override suspend fun createTicket(
        project: String,
        title: String,
        body: String,
        labels: List<String>,
    ): NetworkResult<TicketsCreateResponse> =
        withContext(ioDispatcher) {
            val result =
                safeApiCall<JsonElement>(retries = 0) {
                    writeApiProvider().createTicket(
                        buildJsonObject {
                            put("project", project)
                            put("title", title)
                            put("body", body)
                            put(
                                "labels",
                                buildJsonArray {
                                    labels.forEach { add(JsonPrimitive(it)) }
                                },
                            )
                        },
                    )
                }
            decodeTicketsJson(TicketsCreateResponse.serializer(), result)
        }

    override suspend fun editTicket(
        project: String,
        number: Int,
        title: String,
        body: String,
        labels: List<String>,
    ): NetworkResult<TicketsWriteResponse> =
        withContext(ioDispatcher) {
            val result =
                safeApiCall<JsonElement>(retries = 0) {
                    writeApiProvider().editTicket(
                        project,
                        number,
                        buildJsonObject {
                            put("title", title)
                            put("body", body)
                            put(
                                "labels",
                                buildJsonArray {
                                    labels.forEach { add(JsonPrimitive(it)) }
                                },
                            )
                        },
                    )
                }
            decodeTicketsJson(TicketsWriteResponse.serializer(), result)
        }

    private suspend fun writeTicketsJson(
        call: suspend HermesApiService.() -> Response<JsonElement>,
    ): NetworkResult<TicketsWriteResponse> =
        withContext(ioDispatcher) {
            val result = safeApiCall<JsonElement>(retries = 0) { writeApiProvider().call() }
            decodeTicketsJson(TicketsWriteResponse.serializer(), result)
        }

    private suspend fun <T> readTicketsJson(
        serializer: KSerializer<T>,
        call: suspend () -> Response<JsonElement>,
    ): NetworkResult<T> = decodeTicketsJson(serializer, safeApiRead<JsonElement> { call() })

    private fun <T> decodeTicketsJson(
        serializer: KSerializer<T>,
        result: NetworkResult<JsonElement>,
    ): NetworkResult<T> =
        when (result) {
            is NetworkResult.Success -> {
                try {
                    NetworkResult.Success(ticketsJson.decodeFromJsonElement(serializer, result.data))
                } catch (e: Exception) {
                    NetworkResult.Failure(
                        NetworkError.Unknown("Invalid homie-tickets response: ${e.message}", e),
                    )
                }
            }

            is NetworkResult.Failure -> {
                result
            }
        }
}

/**
 * Decodes the plugin's version-1 error envelope. Returns null for every other body, including a
 * plain 404 from a gateway without the plugin installed.
 */
internal fun parseTicketsErrorBody(rawBody: String?): TicketsErrorBody? {
    if (rawBody.isNullOrBlank()) return null
    val envelope =
        try {
            OkHttpProvider.json.decodeFromString<TicketsErrorEnvelope>(rawBody)
        } catch (_: Exception) {
            return null
        }
    if (envelope.version != 1) return null
    val error = envelope.error ?: return null
    return error.takeIf { it.code.isNotBlank() }
}
