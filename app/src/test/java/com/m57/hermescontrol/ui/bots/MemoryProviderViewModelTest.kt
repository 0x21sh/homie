package com.m57.hermescontrol.ui.bots

import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ConfigUpdateRequest
import com.m57.hermescontrol.data.remote.NetworkError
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MemoryProviderViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private var server: Map<String, JsonElement> = emptyMap()
    private var schema: Map<String, JsonElement> = emptyMap()
    private var failWrite = false
    private val writes = mutableListOf<ConfigUpdateRequest>()
    private val scope = DataScope("c", "http://h", "work")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun json(raw: String) = Json.parseToJsonElement(raw).jsonObject

    private fun memorySchema() =
        json("""{"fields":{"memory.provider":{"type":"select","options":["","memory-wiki","honcho"]}}}""")

    private fun viewModel() =
        MemoryProviderViewModel(
            currentScope = { scope },
            ioDispatcher = dispatcher,
            readConfig = { NetworkResult.Success(server) },
            readSchema = { NetworkResult.Success(schema) },
            writeConfig = {
                writes += it
                if (failWrite) {
                    NetworkResult.Failure(NetworkError.Http(500, "boom"))
                } else {
                    NetworkResult.Success(Unit)
                }
            },
        ).apply { load() }

    @Test
    fun `loads options including empty and an unset config counts as built-in`() {
        schema = memorySchema()
        val state = viewModel().uiState.value
        assertFalse(state.loadFailed)
        assertEquals(listOf("", "memory-wiki", "honcho"), state.options)
        assertNull(state.provider)
        assertTrue(state.isBuiltin)
    }

    @Test
    fun `loads a saved plugin name`() {
        server = json("""{"memory":{"provider":"honcho"}}""")
        schema = memorySchema()
        val state = viewModel().uiState.value
        assertEquals("honcho", state.provider)
        assertFalse(state.isBuiltin)
    }

    @Test
    fun `missing memory provider options fail the load`() {
        schema = json("""{"fields":{"tts.provider":{"options":["edge"]}}}""")
        val state = viewModel().uiState.value
        assertTrue(state.loadFailed)
        assertTrue(state.options.isEmpty())
    }

    @Test
    fun `saving a plugin writes only memory provider for the active profile and survives reload`() {
        server = json("""{"memory":{"provider":"","other":true},"tts":{"provider":"edge"}}""")
        schema = memorySchema()
        val vm = viewModel()
        vm.openPicker()
        vm.choose("honcho")

        assertEquals("work", writes.single().profile)
        assertEquals(setOf("memory"), writes.single().config.keys)
        assertEquals("""{"provider":"honcho"}""", writes.single().config["memory"].toString())
        assertEquals("honcho", vm.uiState.value.provider)
        assertFalse(vm.uiState.value.picker)

        server = writes.single().config
        vm.load()
        assertEquals("honcho", vm.uiState.value.provider)
    }

    @Test
    fun `selecting built-in writes the empty string`() {
        server = json("""{"memory":{"provider":"memory-wiki"}}""")
        schema = memorySchema()
        val vm = viewModel()
        vm.openPicker()
        vm.choose("")

        assertEquals("work", writes.single().profile)
        assertEquals(json("""{"memory":{"provider":""}}"""), writes.single().config)
        assertEquals("", vm.uiState.value.provider)
        assertTrue(vm.uiState.value.isBuiltin)
    }

    @Test
    fun `picking the current value writes nothing`() {
        server = json("""{"memory":{"provider":""}}""")
        schema = memorySchema()
        val vm = viewModel()
        vm.openPicker()
        vm.choose("")
        assertTrue(writes.isEmpty())
    }

    @Test
    fun `a failed write keeps the old value and reports the error`() {
        server = json("""{"memory":{"provider":"honcho"}}""")
        schema = memorySchema()
        failWrite = true
        val vm = viewModel()
        vm.openPicker()
        vm.choose("memory-wiki")
        val state = vm.uiState.value
        assertEquals("honcho", state.provider)
        assertEquals(R.string.homie_memory_save_failed, state.message)
        assertFalse(state.busy)
    }
}
