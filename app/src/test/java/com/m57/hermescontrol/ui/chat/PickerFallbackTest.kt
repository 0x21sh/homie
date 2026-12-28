package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.model.ModelOptionsResponse
import com.m57.hermescontrol.data.remote.OkHttpProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PickerFallbackTest {
    private val fallback =
        OkHttpProvider.json
            .decodeFromString<ModelOptionsResponse>(
                """{"providers":[],"model":"opus","provider":"anthropic",
                    "serving_fallback":{"model":"deepseek-chat","provider":"deepseek"}}""",
            ).pickerFallback()

    @Test
    fun `the picker marks the chosen model while the fallback answers`() {
        assertEquals("anthropic/opus", pickerCurrentModel("deepseek-chat", fallback))
        assertEquals("anthropic/opus", pickerCurrentModel("deepseek/deepseek-chat", fallback))
    }

    @Test
    fun `a newer pick is not overwritten by an older fallback read`() {
        assertEquals("openai/gpt-5", pickerCurrentModel("openai/gpt-5", fallback))
    }

    @Test
    fun `without a serving fallback nothing changes`() {
        val plain = ModelOptionsResponse(providers = emptyList(), model = "opus", provider = "anthropic")
        assertNull(plain.pickerFallback())
        assertEquals("opus", pickerCurrentModel("opus", plain.pickerFallback()))
    }
}
