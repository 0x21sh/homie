package com.m57.hermescontrol.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** True when the chat setting or a live call's own toggle wants the display kept awake. */
internal fun keepChatScreenOnEnabled(
    keepScreenAwakeSetting: Boolean,
    liveCallActive: Boolean,
    liveCallKeepScreenOn: Boolean,
): Boolean = keepScreenAwakeSetting || (liveCallActive && liveCallKeepScreenOn)

/** Keep the display awake only while this chat owns a resumed screen (issue #1625). */
@Composable
internal fun ChatKeepScreenAwakeEffect(enabled: Boolean) {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (enabled) {
        DisposableEffect(view, lifecycle) {
            val previous = view.keepScreenOn

            fun update() {
                view.keepScreenOn = previous || lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            }
            val observer = LifecycleEventObserver { _, _ -> update() }
            lifecycle.addObserver(observer)
            update()
            onDispose {
                lifecycle.removeObserver(observer)
                view.keepScreenOn = previous
            }
        }
    }
}
