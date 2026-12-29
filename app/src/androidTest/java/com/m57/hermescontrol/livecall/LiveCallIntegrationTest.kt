package com.m57.hermescontrol.livecall

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import com.m57.hermescontrol.R
import com.m57.hermescontrol.share.ShareTargetActivity
import com.m57.hermescontrol.tile.LiveCallTileService
import com.m57.hermescontrol.widget.LiveCallWidgetConfigureActivity
import com.m57.hermescontrol.widget.LiveCallWidgetProvider
import com.m57.hermescontrol.widget.LiveCallWidgets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveCallIntegrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pm = context.packageManager

    @Test
    fun shareTypesResolveToExistingTarget() {
        for (mime in listOf("text/plain", "image/png", "application/pdf")) {
            val intent = Intent(Intent.ACTION_SEND).setPackage(context.packageName).setType(mime)
            assertTrue(
                pm.queryIntentActivities(intent, 0).any {
                    it.activityInfo.name ==
                        ShareTargetActivity::class.java.name
                },
            )
        }
    }

    @Test
    fun callEntryIsPrivateAndTileIsSystemProtected() {
        val entry = ComponentName(context, LiveCallEntryActivity::class.java)
        assertFalse(pm.getActivityInfo(entry, 0).exported)
        val query = Intent(TileService.ACTION_QS_TILE).setPackage(context.packageName)
        val tile =
            pm
                .queryIntentServices(
                    query,
                    0,
                ).single { it.serviceInfo.name == LiveCallTileService::class.java.name }
        assertEquals(Manifest.permission.BIND_QUICK_SETTINGS_TILE, tile.serviceInfo.permission)
        assertEquals(context.getString(R.string.quick_tile_live_call_label), tile.loadLabel(pm))
        val action = LiveCallEntryActivity.pendingIntent(context)
        if (Build.VERSION.SDK_INT >= 31) assertTrue(action.isImmutable)
        assertNotEquals(action, LiveCallEntryActivity.pendingIntent(context, 31))
        assertNotEquals(
            LiveCallEntryActivity.pendingIntent(context, 32),
            LiveCallEntryActivity.pendingIntent(context, 31),
        )
    }

    @Test
    fun widgetIsConfigurableAndDeletionRetiresOnlyThatBot() {
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, LiveCallWidgetProvider::class.java)
        val info = manager.installedProviders.single { it.provider == provider }
        assertEquals(ComponentName(context, LiveCallWidgetConfigureActivity::class.java), info.configure)
        if (Build.VERSION.SDK_INT >= 31) {
            assertEquals(2, info.targetCellWidth)
            assertEquals(2, info.targetCellHeight)
        }
        val first = WidgetBot("scope", "a", "First")
        val second = WidgetBot("scope", "b", "Second")
        try {
            LiveCallWidgets.save(context, -21, first)
            LiveCallWidgets.save(context, -22, second)
            instrumentation.runOnMainSync {
                val view = LiveCallWidgets.views(context, -21, first).apply(context, FrameLayout(context))
                assertEquals(first.title, view.findViewById<TextView>(R.id.widget_bot_name).text)
                assertTrue(view.hasOnClickListeners())
                LiveCallWidgetProvider().onDeleted(context, intArrayOf(-21))
            }
            assertNull(LiveCallWidgets.read(context, -21))
            assertEquals(second, LiveCallWidgets.read(context, -22))
        } finally {
            LiveCallWidgetProvider().onDeleted(context, intArrayOf(-21, -22))
        }
    }
}
