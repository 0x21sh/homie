package com.m57.hermescontrol.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/**
 * Motion tokens — duration and easing per Material 3 motion guidance.
 *
 * Access via `LocalMotion.current` in composables. Looping decoration (pulses, shimmer,
 * orbit, light streak) must check [rememberAnimationsEnabled] and rest in a static state
 * when the system "Remove animations" setting is on.
 */
object Motion {
    const val DURATION_SHORT_MS = 150
    const val DURATION_MEDIUM_MS = 300
    const val DURATION_LONG_MS = 500

    /** M3 "emphasized" easing for elements entering or changing on screen. */
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** M3 "emphasized decelerate" for incoming elements. */
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** M3 "emphasized accelerate" for outgoing elements. */
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** M3 "standard" easing for small utility transitions. */
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

val MotionDefaults = Motion

val LocalMotion = staticCompositionLocalOf { Motion }

/** True unless the system animator duration scale is 0 ("Remove animations"). */
fun animationsEnabled(durationScale: Float): Boolean = durationScale > 0f

/** Reads the system animator duration scale; missing or unreadable means animations on. */
fun systemAnimationsEnabled(context: Context): Boolean =
    animationsEnabled(
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f),
    )

/**
 * Composable view of [systemAnimationsEnabled]. Re-read on every lifecycle change, so toggling
 * "Remove animations" in system settings takes effect when the user comes back to the app.
 */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return remember(context, lifecycleState) { systemAnimationsEnabled(context) }
}
