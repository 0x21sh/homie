package com.m57.hermescontrol.widget

import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusWidgetTest {
    @Test
    fun resizeAndDisconnectClearCountsInReusedLauncherView() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val sample = StatusSample(3, 150, System.currentTimeMillis())
        instrumentation.runOnMainSync {
            val view = StatusWidgets.views(context, 42, 600, 480, sample, true).apply(context, FrameLayout(context))
            val running = view.findViewById<TextView>(R.id.status_running)
            assertTrue(view.hasOnClickListeners())
            assertTrue(running.text.contains("99+"))
            assertEquals(View.VISIBLE, view.findViewById<View>(R.id.status_open).visibility)
            StatusWidgets.views(context, 42, 140, 120, sample, false).reapply(context, view)
            assertFalse(running.text.contains("99+"))
            assertFalse(view.contentDescription.contains("99+"))
            assertEquals(View.GONE, view.findViewById<View>(R.id.status_open).visibility)
            assertEquals(
                context.getString(R.string.widget_status_offline),
                view.findViewById<TextView>(R.id.status_time).text,
            )
        }
    }
}
