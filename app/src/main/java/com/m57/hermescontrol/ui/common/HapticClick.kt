package com.m57.hermescontrol.ui.common

import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m57.hermescontrol.data.local.AuthManager
import kotlinx.coroutines.launch

/**
 * Central haptic entry point for the whole app (Settings → General).
 *
 * Installed once by [com.m57.hermescontrol.theme.HermesControlTheme], so every screen, dialog and
 * sheet inherits it:
 *  - [LocalHapticFeedback] is replaced with a gate that drops every call while the setting is off.
 *    No call site — not the back gesture, not Compose's own long-press feedback, not an upstream
 *    screen — can vibrate when the switch is off.
 *  - [LocalIndication] is wrapped so every foundation `clickable`/`toggleable`/`selectable` plays a
 *    short click when the setting is on: one place instead of a haptic call in every row.
 *
 * Material 3 components that pass their own ripple (`Button`, `Surface(onClick)`, `ListItem`,
 * `FilterChip`, …) bypass [LocalIndication], so the app's own wrappers in this package
 * (`Expressive*Button`, `ExpressiveSwitch`, `TonalCard`, `HapticMaterial.kt`, …) call
 * [rememberHapticClick] directly.
 */
@Composable
fun ProvideAppHaptics(content: @Composable () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val gatedHaptic = remember(haptic) { GatedHapticFeedback(haptic) }
    val currentIndication = LocalIndication.current
    val indication =
        remember(currentIndication, gatedHaptic) {
            (currentIndication as? IndicationNodeFactory)?.let { HapticIndication(it, gatedHaptic) }
        }
    CompositionLocalProvider(
        LocalHapticFeedback provides gatedHaptic,
        LocalIndication provides (indication ?: currentIndication),
    ) {
        content()
    }
}

/**
 * Returns a function that plays a short, crisp click via Compose's [LocalHapticFeedback],
 * honoring both the system touch-feedback setting and the in-app toggle in Settings → General.
 */
@Composable
fun rememberHapticClick(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    val enabled by AuthManager.hapticFeedbackEnabledFlow.collectAsStateWithLifecycle()
    return remember(haptic, enabled) {
        {
            if (enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            }
        }
    }
}

/**
 * Back handler that plays the click haptic before navigating back. Use it instead of
 * `BackHandler` so screen-local back handling obeys Settings → General like the back gesture.
 */
@Composable
fun HapticBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit,
) {
    val haptic = rememberHapticClick()
    androidx.activity.compose.BackHandler(enabled = enabled) {
        haptic()
        onBack()
    }
}

/** Drops every haptic request while the in-app setting is off; reads the live value on each call. */
private class GatedHapticFeedback(
    private val delegate: HapticFeedback,
) : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        if (AuthManager.hapticFeedbackEnabledFlow.value) {
            delegate.performHapticFeedback(hapticFeedbackType)
        }
    }
}

private class HapticIndication(
    private val delegate: IndicationNodeFactory,
    private val haptic: HapticFeedback,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        HapticIndicationNode(delegate, interactionSource, haptic)

    override fun equals(other: Any?): Boolean =
        other is HapticIndication && other.delegate == delegate && other.haptic == haptic

    override fun hashCode(): Int = 31 * delegate.hashCode() + haptic.hashCode()
}

/** Delegates drawing to the Material ripple and clicks once when a press starts. */
private class HapticIndicationNode(
    delegate: IndicationNodeFactory,
    private val interactionSource: InteractionSource,
    private val haptic: HapticFeedback,
) : DelegatingNode() {
    init {
        delegate(delegate.create(interactionSource))
    }

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                if (interaction is PressInteraction.Press) {
                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                }
            }
        }
    }
}
