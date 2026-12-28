package com.m57.hermescontrol.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileModelReasoningTest {
    @Test
    fun canonicalLadderIsOfferedWhenServerDeclaresNoEfforts() {
        val capabilities = ModelCapabilities(reasoning = true)

        assertEquals(CANONICAL_REASONING_EFFORTS, capabilities.profileReasoningChoices())
    }

    @Test
    fun noneIsOmittedWhenReasoningCannotBeDisabled() {
        val capabilities = ModelCapabilities(reasoning = true, can_disable_reasoning = false)

        assertEquals(CANONICAL_REASONING_EFFORTS.filterNot { it == "none" }, capabilities.profileReasoningChoices())
    }

    @Test
    fun explicitEffortsStayTheOnlyOfferedLevels() {
        val capabilities = ModelCapabilities(reasoning = true, reasoning_efforts = listOf("low", "high"))

        assertEquals(listOf("low", "high"), capabilities.profileReasoningChoices())
    }

    @Test
    fun modelWithoutReasoningSupportHasNoChoices() {
        val capabilities = ModelCapabilities(reasoning = false)

        assertEquals(emptyList<String>(), capabilities.profileReasoningChoices())
    }

    @Test
    fun savedCanonicalLevelSurvivesWithoutDeclaredEfforts() {
        val route = ModelRoute("deepseek-v4-1-flash", "tinfoil-oauth")
        val prefs = mapOf(route.reasoningPreferenceKey() to "high")
        val capabilities = ModelCapabilities(reasoning = true)

        assertEquals("high", prefs.profileReasoningFor(route, capabilities))
        val disabledNone = mapOf(route.reasoningPreferenceKey() to "none")
        assertNull(
            disabledNone.profileReasoningFor(
                route,
                ModelCapabilities(reasoning = true, can_disable_reasoning = false),
            ),
        )
    }
}
