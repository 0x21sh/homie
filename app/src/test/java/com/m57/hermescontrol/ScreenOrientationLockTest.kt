package com.m57.hermescontrol

import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** Settings → General → „Bildschirm automatisch drehen": default lock, opt-in system rotation. */
class ScreenOrientationLockTest {
    @Test
    fun offLocksTheActivityToPortrait() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, screenOrientationFor(false))
    }

    @Test
    fun onHandsOrientationToTheSystem() {
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screenOrientationFor(true))
    }
}
