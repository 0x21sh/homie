package com.m57.hermescontrol.data.ws

import com.m57.hermescontrol.data.model.ProjectsListResponse
import com.m57.hermescontrol.data.remote.OkHttpProvider
import com.m57.hermescontrol.data.ws.contract.HermesRpcCaller
import com.m57.hermescontrol.data.ws.contract.ProjectFolderParams
import com.m57.hermescontrol.data.ws.contract.ProjectIdParams
import com.m57.hermescontrol.data.ws.contract.ProjectsAddFolderParams
import com.m57.hermescontrol.data.ws.contract.ProjectsArchiveParams
import com.m57.hermescontrol.data.ws.contract.ProjectsCreateParams
import com.m57.hermescontrol.data.ws.contract.ProjectsListParams
import com.m57.hermescontrol.data.ws.contract.ProjectsSetActiveParams
import com.m57.hermescontrol.data.ws.contract.ProjectsUpdateParams
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.TypedRpcCaller
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonElement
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

    suspend fun create(
        name: String,
        description: String?,
        folder: String?,
        color: String?,
    ): ProjectsResult<Unit> =
        run {
            caller.call(
                RpcMethods.PROJECTS_CREATE,
                ProjectsCreateParams(
                    name = name,
                    folders = folder?.let(::listOf),
                    description = description,
                    color = color,
                ),
            )
        }.unit()

    /** Patches name / description / color. A null color clears it on the gateway (sent as ""). */
    suspend fun update(
        id: String,
        name: String,
        description: String,
        color: String?,
    ): ProjectsResult<Unit> =
        run {
            caller.call(
                RpcMethods.PROJECTS_UPDATE,
                ProjectsUpdateParams(id = id, name = name, description = description, color = color.orEmpty()),
            )
        }.unit()

    suspend fun setArchived(
        id: String,
        archived: Boolean,
    ): ProjectsResult<Unit> =
        run {
            caller.call(
                RpcMethods.PROJECTS_ARCHIVE,
                ProjectsArchiveParams(id = id, restore = if (archived) null else true),
            )
        }.unit()

    suspend fun delete(id: String): ProjectsResult<Unit> =
        run { caller.call(RpcMethods.PROJECTS_DELETE, ProjectIdParams(id = id)) }.unit()

    suspend fun addFolder(
        id: String,
        path: String,
    ): ProjectsResult<Unit> =
        run { caller.call(RpcMethods.PROJECTS_ADD_FOLDER, ProjectsAddFolderParams(id = id, path = path)) }.unit()

    suspend fun removeFolder(
        id: String,
        path: String,
    ): ProjectsResult<Unit> =
        run { caller.call(RpcMethods.PROJECTS_REMOVE_FOLDER, ProjectFolderParams(id = id, path = path)) }.unit()

    suspend fun setPrimaryFolder(
        id: String,
        path: String,
    ): ProjectsResult<Unit> =
        run { caller.call(RpcMethods.PROJECTS_SET_PRIMARY, ProjectFolderParams(id = id, path = path)) }.unit()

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
            ProjectsResult.Failed(failureMessage(e))
        }

    private fun failureMessage(e: Exception): String {
        val rpc = e as? HermesWsClient.HermesRpcException
        val raw = e.message?.takeIf(String::isNotBlank)
        return when (rpc?.code) {
            // 5062: the id resolved to nothing (deleted in another client/profile).
            CODE_NOT_FOUND -> ERROR_NOT_FOUND

            // 5063: invalid argument. Keep the gateway's specific reason ("folder already belongs to …").
            CODE_INVALID_ARGUMENT -> raw ?: ERROR_GENERIC

            else -> raw ?: ERROR_GENERIC
        }
    }

    private fun ProjectsResult<*>.unit(): ProjectsResult<Unit> =
        when (this) {
            is ProjectsResult.Ok -> ProjectsResult.Ok(Unit)
            is ProjectsResult.Failed -> this
        }

    companion object {
        /** Sentinels the screen maps to localized strings; anything else is shown verbatim. */
        const val ERROR_NOT_FOUND = "projects_error_not_found"
        const val ERROR_GENERIC = "projects_error_generic"

        private const val CODE_NOT_FOUND = 5062
        private const val CODE_INVALID_ARGUMENT = 5063
    }
}
