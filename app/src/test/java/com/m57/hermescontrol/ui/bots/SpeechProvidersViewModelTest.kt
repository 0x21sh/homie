package com.m57.hermescontrol.ui.bots

import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.model.ConfigUpdateRequest
import com.m57.hermescontrol.data.model.VoiceLiveMode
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
class SpeechProvidersViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private var server: Map<String, JsonElement> = emptyMap()
    private var schema: Map<String, JsonElement> = emptyMap()
    private var failWrite = false
    private val writes = mutableListOf<ConfigUpdateRequest>()
    private var voiceLiveInvalidations = 0
    private val scope = DataScope("c", "http://h", "work")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun json(raw: String) = Json.parseToJsonElement(raw).jsonObject

    private fun viewModel() =
        SpeechProvidersViewModel(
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
            onVoiceLiveConfigChanged = { voiceLiveInvalidations++ },
        ).apply { load() }

    @Test
    fun `loads saved providers and schema options`() {
        server = json("""{"tts":{"provider":"gemini","gemini":{"model":"m"}},"voice":{"voice_chat_mode":"gpt-live"}}""")
        schema =
            json(
                """{"fields":{"stt.provider":{"options":["local","tinfoil-oauth"]},
                "tts.provider":{"type":"select","options":["edge","gemini"]},
                "voice.voice_chat_mode":{"type":"select","options":["auto","chained","gpt-live"]}}}""",
            )
        val state = viewModel().uiState.value
        assertFalse(state.loadFailed)
        assertEquals("gemini", state.providers.ttsProvider)
        assertEquals("gpt-live", state.providers.voiceLiveMode)
        assertEquals(listOf("edge", "gemini"), state.ttsOptions)
        assertEquals(listOf("auto", "chained", "gpt-live"), state.voiceOptions)
    }

    @Test
    fun `an unset config shows default and voice list falls back to the app engines`() {
        schema =
            json(
                """{"fields":{"stt.provider":{"options":["local","tinfoil-oauth"]},
                "tts.provider":{"type":"select","options":["edge","gemini"]}}}""",
            )
        val state = viewModel().uiState.value
        assertNull(state.providers.ttsProvider)
        assertNull(state.providers.sttProvider)
        assertNull(state.providers.voiceLiveMode)
        assertEquals(VoiceLiveMode.entries.map { it.wire }, state.voiceOptions)
    }

    @Test
    fun `missing tts options fail the load instead of inventing a list`() {
        server = json("""{"tts":{"provider":"gemini"}}""")
        schema = json("""{"fields":{"voice.voice_chat_mode":{"type":"select","options":["auto"]}}}""")
        val state = viewModel().uiState.value
        assertTrue(state.loadFailed)
        assertTrue(state.ttsOptions.isEmpty())
    }

    @Test
    fun `choosing writes only that section for the active profile and updates the state`() {
        server =
            json(
                """{"tts":{"provider":"edge","edge":{"voice":"a"}},"voice":{"voice_chat_mode":"auto","greeting":true}}""",
            )
        schema =
            json(
                """{"fields":{"stt.provider":{"options":["local","tinfoil-oauth"]},
                "tts.provider":{"options":["edge","gemini"]},
                "voice.voice_chat_mode":{"options":["auto","gpt-live"]}}}""",
            )
        val vm = viewModel()
        vm.openPicker(SpeechProviderSetting.TTS)
        vm.choose("gemini")
        vm.openPicker(SpeechProviderSetting.VOICE_LIVE)
        vm.choose("gpt-live")

        assertEquals("work", writes[0].profile)
        assertEquals(setOf("tts"), writes[0].config.keys)
        assertEquals("""{"provider":"gemini"}""", writes[0].config["tts"].toString())
        assertEquals("work", writes[1].profile)
        assertEquals(setOf("voice"), writes[1].config.keys)
        assertEquals("""{"voice_chat_mode":"gpt-live"}""", writes[1].config["voice"].toString())
        val state = vm.uiState.value
        assertEquals("gemini", state.providers.ttsProvider)
        assertEquals("gpt-live", state.providers.voiceLiveMode)
        assertNull(vm.uiState.value.picker)
    }

    @Test
    fun `only a successful voice-live write invalidates the cached voice live status`() {
        server = json("""{"tts":{"provider":"edge"},"voice":{"voice_chat_mode":"auto"}}""")
        schema =
            json(
                """{"fields":{"stt.provider":{"options":["local","tinfoil-oauth"]},
                "tts.provider":{"options":["edge","gemini"]},
                "voice.voice_chat_mode":{"options":["auto","gpt-live"]}}}""",
            )
        val vm = viewModel()
        vm.openPicker(SpeechProviderSetting.TTS)
        vm.choose("gemini")
        assertEquals(0, voiceLiveInvalidations)

        vm.openPicker(SpeechProviderSetting.VOICE_LIVE)
        vm.choose("gpt-live")
        assertEquals(1, voiceLiveInvalidations)

        failWrite = true
        vm.openPicker(SpeechProviderSetting.VOICE_LIVE)
        vm.choose("auto")
        assertEquals(1, voiceLiveInvalidations)
        assertEquals(R.string.homie_speech_save_failed, vm.uiState.value.message)
    }

    @Test
    fun `picking the current value writes nothing`() {
        server = json("""{"tts":{"provider":"gemini"}}""")
        schema =
            json(
                """{"fields":{"stt.provider":{"options":["local","tinfoil-oauth"]},
                "tts.provider":{"options":["edge","gemini"]}}}""",
            )
        val vm = viewModel()
        vm.openPicker(SpeechProviderSetting.TTS)
        vm.choose("gemini")
        assertTrue(writes.isEmpty())
    }

    @Test
    fun `a failed write keeps the old value and reports the error`() {
        server = json("""{"tts":{"provider":"edge"},"voice":{"voice_chat_mode":"auto"}}""")
        schema =
            json(
                """{"fields":{"stt.provider":{"options":["local","tinfoil-oauth"]},
                "tts.provider":{"options":["edge","gemini"]},
                "voice.voice_chat_mode":{"options":["auto","chained"]}}}""",
            )
        failWrite = true
        val vm = viewModel()
        vm.openPicker(SpeechProviderSetting.VOICE_LIVE)
        vm.choose("chained")
        val state = vm.uiState.value
        assertEquals("auto", state.providers.voiceLiveMode)
        assertEquals(R.string.homie_speech_save_failed, state.message)
        assertFalse(state.busy)
    }

    @Test
    fun `loads and saves STT providers in the active profile and keeps the value on failure`() {
        server = json("""{"stt":{"provider":"local"}}""")
        schema =
            json(
                """{"fields":{"tts.provider":{"options":["edge"]},
                "stt.provider":{"options":["local","tinfoil-oauth"]}}}""",
            )

        val vm = viewModel()
        assertEquals("local", vm.uiState.value.providers.sttProvider)
        assertEquals(listOf("local", "tinfoil-oauth"), vm.uiState.value.sttOptions)
        vm.openPicker(SpeechProviderSetting.STT)
        vm.choose("tinfoil-oauth")

        assertEquals(json("""{"stt":{"provider":"tinfoil-oauth"}}"""), writes.single().config)
        assertEquals("work", writes.single().profile)
        assertEquals("tinfoil-oauth", vm.uiState.value.providers.sttProvider)
        assertEquals(0, voiceLiveInvalidations)

        server = writes.single().config
        vm.load()
        assertEquals("tinfoil-oauth", vm.uiState.value.providers.sttProvider)

        failWrite = true
        vm.openPicker(SpeechProviderSetting.STT)
        vm.choose("local")
        assertEquals("tinfoil-oauth", vm.uiState.value.providers.sttProvider)
        assertEquals(R.string.homie_speech_save_failed, vm.uiState.value.message)
    }
}
