package com.m57.hermescontrol.ui.model

import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ConfigUpdateRequest
import com.m57.hermescontrol.data.model.ModelCapabilities
import com.m57.hermescontrol.data.model.ModelRoute
import com.m57.hermescontrol.data.remote.NetworkResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackupModelsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private var server: Map<String, JsonElement> = emptyMap()
    private val writes = mutableListOf<ConfigUpdateRequest>()
    private val storedReasoning = mutableMapOf<ModelRoute, String>()
    private var scope = DataScope("c", "http://h", "work")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun config(json: String) = Json.parseToJsonElement(json).jsonObject

    private fun viewModel() =
        BackupModelsViewModel(
            currentScope = { scope },
            ioDispatcher = dispatcher,
            readConfig = { NetworkResult.Success(server) },
            writeConfig = {
                writes += it
                server = server + it.config
                NetworkResult.Success(Unit)
            },
            saveReasoning = { _, route, effort ->
                if (effort == null) storedReasoning.remove(route) else storedReasoning[route] = effort
            },
        ).apply { load() }

    private fun BackupModelsViewModel.names() = uiState.value.models?.map { it.model }

    private fun BackupModelsViewModel.add(
        provider: String,
        model: String,
    ) {
        openPicker()
        choose(provider, model, "main", "big")
    }

    @Test
    fun `adds three, reorders, removes and survives a new instance`() {
        val vm = viewModel()
        assertEquals(emptyList<String>(), vm.names())
        vm.add("p", "a")
        vm.add("p", "b")
        vm.add("q", "c")
        vm.move(vm.uiState.value.models!![2], -1)
        assertEquals(listOf("a", "c", "b"), viewModel().names())
        vm.remove(vm.uiState.value.models!![0])
        assertEquals(listOf("c", "b"), viewModel().names())
        assertEquals("work", writes.last().profile)
        assertEquals(setOf(FALLBACK_KEY), writes.last().config.keys)
    }

    @Test
    fun `duplicates and the main model are rejected without a write`() {
        server = config("""{"fallback_providers":[{"provider":"p","model":"a"}]}""")
        val vm = viewModel()
        vm.add("P", "A")
        vm.add("main", "big")
        vm.add("", "x")
        assertEquals(listOf("a"), vm.names())
        assertEquals(0, writes.size)
    }

    @Test
    fun `a backup that becomes the main model leaves the list`() {
        server =
            config(
                """{"fallback_providers":[{"provider":"p","model":"a"},{"provider":"p","model":"b"},
                {"provider":"p","model":"a","base_url":"http://x"}]}""",
            )
        val vm = viewModel()
        vm.dropMain("P", "A")
        assertEquals(listOf("b", "a"), vm.names())
        assertEquals("A", vm.uiState.value.messageArg)
        vm.dropMain("p", "elsewhere")
        assertEquals(1, writes.size)
    }

    @Test
    fun `keeps unknown fields, folds in the legacy key and empties it`() {
        server =
            config(
                """{"fallback_providers":[{"provider":"p","model":"a","base_url":"http://x","key_env":"K"}],
                "fallback_model":{"provider":"q","model":"old"}}""",
            )
        val vm = viewModel()
        assertEquals(listOf("a", "old"), vm.names())
        vm.move(vm.uiState.value.models!![1], -1)
        val written = writes.single().config
        assertEquals("[]", written[LEGACY_FALLBACK_KEY].toString())
        assertEquals(true, written[FALLBACK_KEY].toString().contains("\"key_env\":\"K\""))
        assertEquals(listOf("old", "a"), viewModel().names())
    }

    @Test
    fun `an edit made elsewhere is not overwritten by the list on screen`() {
        val vm = viewModel()
        server = config("""{"fallback_providers":[{"provider":"p","model":"elsewhere"}]}""")
        vm.add("p", "a")
        assertEquals(listOf("elsewhere", "a"), vm.names())
    }

    @Test
    fun `nothing is written after the bot was switched`() {
        val vm = viewModel()
        scope = scope.copy(activeProfileId = "other")
        vm.add("p", "a")
        assertEquals(0, writes.size)
    }

    @Test
    fun `chosen reasoning is stored per route, changed on re-pick and cleared on remove`() {
        val vm = viewModel()
        vm.openPicker()
        vm.choose("p", "a", "main", "big", reasoning = "high")
        assertEquals(mapOf(ModelRoute("a", "p") to "high"), storedReasoning)

        vm.openPicker(vm.uiState.value.models!![0])
        vm.choose("p", "a", "main", "big", reasoning = "low")
        assertEquals("low", storedReasoning[ModelRoute("a", "p")])

        // A pick without a level stores nothing for the new entry.
        vm.openPicker()
        vm.choose("q", "c", "main", "big")
        assertNull(storedReasoning[ModelRoute("c", "q")])

        // A model that cannot reason resolves to no level and stores nothing.
        vm.openPicker()
        vm.choose(
            "q",
            "d",
            "main",
            "big",
            reasoning = "high",
            capabilities = ModelCapabilities(reasoning = false),
        )
        assertNull(storedReasoning[ModelRoute("d", "q")])

        vm.remove(vm.uiState.value.models!![0], "main", "big")
        assertNull(storedReasoning[ModelRoute("a", "p")])
    }

    @Test
    fun `a backup route shares the stored level with the main model`() {
        val vm = viewModel()
        vm.add("p", "a")
        vm.openPicker(vm.uiState.value.models!![0])
        vm.choose("p", "a", "main", "big", reasoning = "high")

        // Same key the main model reads: ModelRoute(model, provider), independent of the role.
        assertEquals("high", storedReasoning[ModelRoute("a", "p")])

        // While the route is the main model, removing the backup entry keeps its level.
        vm.remove(vm.uiState.value.models!![0], "p", "a")
        assertEquals("high", storedReasoning[ModelRoute("a", "p")])
    }
}
