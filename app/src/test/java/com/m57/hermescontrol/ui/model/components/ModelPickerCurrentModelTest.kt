package com.m57.hermescontrol.ui.model.components

import com.m57.hermescontrol.data.model.ModelProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelPickerCurrentModelTest {
    private val providers =
        listOf(
            ModelProvider(slug = "openrouter", name = "OpenRouter", models = listOf("openai/gpt-5", "glm-5.3")),
            ModelProvider(slug = "tinfoil", name = "Tinfoil", models = listOf("glm-5.3", "deepseek-v4.1-flash")),
        )

    @Test
    fun `provider-qualified id marks only that provider's row`() {
        assertTrue(isCurrentModel("tinfoil/glm-5.3", "tinfoil", "glm-5.3"))
        assertFalse(isCurrentModel("tinfoil/glm-5.3", "openrouter", "glm-5.3"))
        assertEquals("tinfoil", currentProviderSlug("tinfoil/glm-5.3", providers))
    }

    @Test
    fun `model id containing a slash is not split into provider and model`() {
        assertTrue(isCurrentModel("openai/gpt-5", "openrouter", "openai/gpt-5"))
        assertFalse(isCurrentModel("openai/gpt-5", "openrouter", "gpt-5"))
        assertEquals("openrouter", currentProviderSlug("openai/gpt-5", providers))
    }

    @Test
    fun `no current model opens no group`() {
        assertNull(currentProviderSlug(null, providers))
        assertNull(currentProviderSlug("unknown/model", providers))
        assertFalse(isCurrentModel("", "tinfoil", "glm-5.3"))
    }
}
