package com.m57.hermescontrol

import android.content.pm.ActivityInfo

/**
 * Fork (homie): requestedOrientation for Settings → General → „Bildschirm automatisch drehen".
 * Off (default) locks the activity to portrait; on returns orientation control to the system.
 */
internal fun screenOrientationFor(autoRotate: Boolean): Int =
    if (autoRotate) {
        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    } else {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
