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
    fun explicitEffortsStayTheOnlyOfferedLevelsWhenNoneIsDisallowed() {
        val capabilities =
            ModelCapabilities(
                reasoning = true,
                can_disable_reasoning = false,
                reasoning_efforts = listOf("low", "high"),
            )

        assertEquals(listOf("low", "high"), capabilities.profileReasoningChoices())
    }

    @Test
    fun noneIsAlwaysOfferedWhenReasoningCanBeDisabled() {
        val capabilities = ModelCapabilities(reasoning = true, reasoning_efforts = listOf("low", "high"))

        assertEquals(listOf("none", "low", "high"), capabilities.profileReasoningChoices())
    }

    @Test
    fun serverOrderAndReportedLevelsAreKeptVerbatim() {
        val capabilities =
            ModelCapabilities(
                reasoning = true,
                can_disable_reasoning = false,
                reasoning_efforts = listOf("high", " LOW ", "auto", "high"),
            )

        assertEquals(listOf("high", "low", "auto"), capabilities.profileReasoningChoices())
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

    @Test
    fun savedServerReportedLevelIsAccepted() {
        val route = ModelRoute("m", "p")
        val prefs = mapOf(route.reasoningPreferenceKey() to "auto")
        val capabilities = ModelCapabilities(reasoning = true, reasoning_efforts = listOf("low", "auto"))

        assertEquals("auto", prefs.profileReasoningFor(route, capabilities))
        assertNull(
            mapOf(route.reasoningPreferenceKey() to "high").profileReasoningFor(route, capabilities),
        )
        assertEquals("auto", prefs.profileReasoningStored(route))
    }

    @Test
    fun aCarriedLevelStaysWhenTheNewModelOffersIt() {
        val resolution = resolveProfileReasoning("high", listOf("none", "low", "medium", "high"))

        assertEquals("high", resolution.effort)
        assertNull(resolution.fellBackFrom)
    }

    @Test
    fun anUnavailableLevelFallsBackToAValidDefaultAndNamesTheOldOne() {
        val resolution = resolveProfileReasoning("xhigh", listOf("none", "low", "medium", "high"))

        assertEquals("medium", resolution.effort)
        assertEquals("xhigh", resolution.fellBackFrom)
        assertEquals(
            ProfileReasoningResolution("low", "xhigh"),
            resolveProfileReasoning("xhigh", listOf("none", "low")),
        )
        assertEquals(
            ProfileReasoningResolution(null, "high"),
            resolveProfileReasoning("high", emptyList()),
        )
    }

    @Test
    fun missingSelectionGetsAValidDefaultWithoutAFallbackNote() {
        assertEquals(
            ProfileReasoningResolution("medium"),
            resolveProfileReasoning(null, listOf("none", "low", "medium")),
        )
        assertEquals(ProfileReasoningResolution("low"), resolveProfileReasoning(null, listOf("none", "low")))
        assertEquals(ProfileReasoningResolution(null), resolveProfileReasoning(null, emptyList()))
    }
}
