package com.m57.hermescontrol.ui.common

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import com.m57.hermescontrol.BotHomeScreen
import com.m57.hermescontrol.ChatScreen

/**
 * Fast, smooth window-switch motion for NavDisplay.
 *
 * Navigation3's stock spec crossfades both screens for 700 ms, which reads as a
 * "thinking second" after the haptic tap when jumping between Startseite and Chat.
 * Home <-> Chat gets a short slide + fade (220 ms); every other push/pop uses a
 * quick fade so the app never sits in a long crossfade.
 */
internal val fastNavTransition:
    AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform =
    {
        val leavingChat = initialState.showsOnTop(ChatScreen)
        val enteringChat = targetState.showsOnTop(ChatScreen)
        val leavingHome = initialState.showsOnTop(BotHomeScreen)
        val enteringHome = targetState.showsOnTop(BotHomeScreen)
        if ((leavingHome && enteringChat) || (leavingChat && enteringHome)) {
            val direction = if (enteringChat) 1 else -1
            (
                slideInHorizontally(tween(TRANSITION_MS, easing = FastOutSlowInEasing)) { direction * it / 12 } +
                    fadeIn(tween(TRANSITION_FADE_MS))
            ) togetherWith
                (
                    slideOutHorizontally(tween(TRANSITION_MS, easing = FastOutSlowInEasing)) { -direction * it / 12 } +
                        fadeOut(tween(TRANSITION_FADE_MS))
                )
        } else {
            fadeIn(tween(TRANSITION_FADE_MS)) togetherWith fadeOut(tween(TRANSITION_OUT_MS))
        }
    }

/**
 * Scene keys are entry content keys, not NavKeys: Navigation3 defaults them to
 * `Pair(key.toString(), key::class.toString())`, so `scene.key == ChatScreen` never matches.
 */
private fun Scene<NavKey>.showsOnTop(key: NavKey): Boolean {
    val contentKey = entries.lastOrNull()?.contentKey ?: return false
    return contentKey == key || (contentKey as? Pair<*, *>)?.first == key.toString()
}

private const val TRANSITION_MS = 220
private const val TRANSITION_FADE_MS = 180
private const val TRANSITION_OUT_MS = 140
