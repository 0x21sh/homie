package com.m57.hermescontrol.data.repository

import com.m57.hermescontrol.data.model.TICKETS_PROJECT
import com.m57.hermescontrol.data.model.TicketsErrorBody
import com.m57.hermescontrol.data.model.TicketsErrorEnvelope
import com.m57.hermescontrol.data.model.TicketsOverviewResponse
import com.m57.hermescontrol.data.model.TicketsTicketDetailResponse
import com.m57.hermescontrol.data.remote.ApiClient
import com.m57.hermescontrol.data.remote.HermesApiService
import com.m57.hermescontrol.data.remote.NetworkError
import com.m57.hermescontrol.data.remote.NetworkResult
import com.m57.hermescontrol.data.remote.OkHttpProvider
import com.m57.hermescontrol.data.remote.safeApiRead
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import retrofit2.Response

interface TicketsRepository {
    suspend fun getOverview(project: String = TICKETS_PROJECT): NetworkResult<TicketsOverviewResponse>

    suspend fun getTicketDetail(
        project: String,
        number: Int,
    ): NetworkResult<TicketsTicketDetailResponse>
}

/** The plugin's v1 contract uses camelCase field names, unlike the rest of the gateway. */
private val ticketsJson = Json { ignoreUnknownKeys = true }

class TicketsRepositoryImpl(
    private val apiProvider: () -> HermesApiService = { ApiClient.hermesApi },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : TicketsRepository {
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

    private suspend fun <T> readTicketsJson(
        serializer: KSerializer<T>,
        call: suspend () -> Response<JsonElement>,
    ): NetworkResult<T> =
        when (val result = safeApiRead<JsonElement> { call() }) {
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
