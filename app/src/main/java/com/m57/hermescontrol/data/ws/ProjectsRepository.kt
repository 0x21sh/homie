package com.m57.hermescontrol.data.ws

import com.m57.hermescontrol.data.model.ProjectsListResponse
import com.m57.hermescontrol.data.remote.OkHttpProvider
import com.m57.hermescontrol.data.ws.contract.HermesRpcCaller
import com.m57.hermescontrol.data.ws.contract.ProjectsListParams
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.TypedRpcCaller
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonElement
import com.m57.hermescontrol.data.ws.contract.ProjectsSetActiveParams
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Outcome of a projects RPC: the value, or the gateway's message (e.g. "folder already belongs to …"). */
sealed interface ProjectsResult<out T> {
    data class Ok<T>(
        val value: T,
    ) : ProjectsResult<T>

    data class Failed(
        val message: String,
    ) : ProjectsResult<Nothing>
}

/** Create / edit / archive / delete projects and their folders over the gateway's `projects.*` RPCs. */
class ProjectsRepository(
    private val caller: TypedRpcCaller = HermesRpcCaller,
) {
    /** Every project (archived included) and the active one. */
    suspend fun list(): ProjectsResult<ProjectsListResponse> =
        run { decodeProjects(caller.call(RpcMethods.PROJECTS_LIST, ProjectsListParams)) }

    /** Makes [id] the active project, null clears it; returns the new active id. */
    suspend fun setActive(id: String?): ProjectsResult<String?> =
        run {
            val element = caller.call(RpcMethods.PROJECTS_SET_ACTIVE, ProjectsSetActiveParams(id = id))
            (element as? JsonObject)?.get("active_id")?.jsonPrimitive?.contentOrNull
        }

    private fun decodeProjects(element: JsonElement): ProjectsListResponse {
        require(element is JsonObject && element.containsKey("projects")) { "Unexpected projects payload" }
        return OkHttpProvider.json.decodeFromJsonElement(ProjectsListResponse.serializer(), element)
    }

    private inline fun <T> run(block: () -> T): ProjectsResult<T> =
        try {
            ProjectsResult.Ok(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ProjectsResult.Failed(e.message?.takeIf(String::isNotBlank) ?: "Request failed")
        }
}
