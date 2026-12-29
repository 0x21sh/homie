package com.m57.hermescontrol.data.ws

import com.m57.hermescontrol.data.remote.OkHttpProvider
import com.m57.hermescontrol.data.ws.contract.ProjectFolderParams
import com.m57.hermescontrol.data.ws.contract.ProjectIdParams
import com.m57.hermescontrol.data.ws.contract.ProjectsAddFolderParams
import com.m57.hermescontrol.data.ws.contract.ProjectsArchiveParams
import com.m57.hermescontrol.data.ws.contract.ProjectsCreateParams
import com.m57.hermescontrol.data.ws.contract.ProjectsUpdateParams
import com.m57.hermescontrol.data.ws.contract.RpcMethod
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.TypedRpcCaller
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectsRepositoryTest {
    private class RecordingCaller(
        private val reply: (String) -> JsonElement = { JsonObject(emptyMap()) },
    ) : TypedRpcCaller {
        val calls = mutableListOf<Pair<String, JsonElement>>()

        override suspend fun <P, R> call(
            method: RpcMethod<P, R>,
            params: P,
        ): R {
            calls += method.name to OkHttpProvider.json.encodeToJsonElement(method.params, params)
            @Suppress("UNCHECKED_CAST")
            return reply(method.name) as R
        }
    }

    @Test
    fun createSendsNameFolderDescriptionAndColor() =
        runTest {
            val caller = RecordingCaller()
            ProjectsRepository(caller).create("App", "My app", "/code/app", "hsl(0 68% 58%)")
            val (method, params) = caller.calls.single()
            assertEquals("projects.create", method)
            assertEquals(
                OkHttpProvider.json.encodeToJsonElement(
                    ProjectsCreateParams.serializer(),
                    ProjectsCreateParams(
                        name = "App",
                        folders = listOf("/code/app"),
                        description = "My app",
                        color = "hsl(0 68% 58%)",
                    ),
                ),
                params,
            )
        }

    @Test
    fun createOmitsUnsetOptionalFields() =
        runTest {
            val caller = RecordingCaller()
            ProjectsRepository(caller).create("App", null, null, null)
            val params = caller.calls.single().second as JsonObject
            assertEquals(setOf("name"), params.keys)
        }

    @Test
    fun updateClearsColorWithEmptyString() =
        runTest {
            val caller = RecordingCaller()
            ProjectsRepository(caller).update("p_1", "App", "", null)
            assertEquals(
                OkHttpProvider.json.encodeToJsonElement(
                    ProjectsUpdateParams.serializer(),
                    ProjectsUpdateParams(id = "p_1", name = "App", description = "", color = ""),
                ),
                caller.calls.single().second,
            )
        }

    @Test
    fun restoreSendsRestoreTrueAndArchiveOmitsIt() =
        runTest {
            val caller = RecordingCaller()
            val repo = ProjectsRepository(caller)
            repo.setArchived("p_1", archived = true)
            repo.setArchived("p_1", archived = false)
            val enc = { p: ProjectsArchiveParams ->
                OkHttpProvider.json.encodeToJsonElement(ProjectsArchiveParams.serializer(), p)
            }
            assertEquals(enc(ProjectsArchiveParams(id = "p_1")), caller.calls[0].second)
            assertEquals(enc(ProjectsArchiveParams(id = "p_1", restore = true)), caller.calls[1].second)
        }

    @Test
    fun folderAndDeleteMutationsSendExactParams() =
        runTest {
            val caller = RecordingCaller()
            val repo = ProjectsRepository(caller)
            repo.addFolder("p_1", "/code/app")
            repo.removeFolder("p_1", "/code/app")
            repo.setPrimaryFolder("p_1", "/code/app")
            repo.delete("p_1")
            val expected =
                listOf(
                    "projects.add_folder" to
                        OkHttpProvider.json.encodeToJsonElement(
                            ProjectsAddFolderParams.serializer(),
                            ProjectsAddFolderParams(id = "p_1", path = "/code/app"),
                        ),
                    "projects.remove_folder" to
                        OkHttpProvider.json.encodeToJsonElement(
                            ProjectFolderParams.serializer(),
                            ProjectFolderParams(id = "p_1", path = "/code/app"),
                        ),
                    "projects.set_primary" to
                        OkHttpProvider.json.encodeToJsonElement(
                            ProjectFolderParams.serializer(),
                            ProjectFolderParams(id = "p_1", path = "/code/app"),
                        ),
                    "projects.delete" to
                        OkHttpProvider.json.encodeToJsonElement(
                            ProjectIdParams.serializer(),
                            ProjectIdParams(id = "p_1"),
                        ),
                )
            assertEquals(expected, caller.calls)
        }

    @Test
    fun gatewayError5063KeepsItsSpecificMessage() =
        runTest {
            val caller =
                object : TypedRpcCaller {
                    override suspend fun <P, R> call(
                        method: RpcMethod<P, R>,
                        params: P,
                    ): R = throw HermesWsClient.HermesRpcException("folder already belongs to project 'app'", 5063)
                }
            val result = ProjectsRepository(caller).create("Dup", null, "/code/app", null)
            assertEquals(ProjectsResult.Failed("folder already belongs to project 'app'"), result)
        }

    @Test
    fun missingProject5062BecomesLocalizedSentinel() =
        runTest {
            val caller =
                object : TypedRpcCaller {
                    override suspend fun <P, R> call(
                        method: RpcMethod<P, R>,
                        params: P,
                    ): R = throw HermesWsClient.HermesRpcException("no such project", 5062)
                }
            val result = ProjectsRepository(caller).delete("p_1")
            assertEquals(ProjectsResult.Failed(ProjectsRepository.ERROR_NOT_FOUND), result)
        }

    @Test
    fun mutationDescriptorsAreRegistered() {
        val names = RpcMethods.all.map { it.name }.toSet()
        listOf(
            "projects.create",
            "projects.update",
            "projects.delete",
            "projects.archive",
            "projects.add_folder",
            "projects.remove_folder",
            "projects.set_primary",
            "projects.set_active",
        ).forEach { assertTrue("$it missing", it in names) }
    }
}
