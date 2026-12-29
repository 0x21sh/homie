package com.m57.hermescontrol.livecall

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.m57.hermescontrol.MainActivity
import com.m57.hermescontrol.widget.LiveCallWidgets

/** Private entry point. The exported launcher activity never interprets call extras. */
class LiveCallEntryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
            val bot =
                when (intent.action) {
                    ACTION -> {
                        null
                    }

                    WIDGET -> {
                        LiveCallWidgets.read(this, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
                            ?: return
                    }

                    else -> {
                        return
                    }
                }
            CallRequest.pending = CallRequest(bot)
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags =
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
            )
        } finally {
            finish()
        }
    }

    companion object {
        internal const val ACTION = "com.m57.hermescontrol.shortcut.LIVE_CALL"
        private const val WIDGET = "com.m57.hermescontrol.widget.LIVE_CALL"

        internal fun intent(
            context: Context,
            widgetId: Int? = null,
        ) = Intent(context, LiveCallEntryActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            action = if (widgetId == null) ACTION else WIDGET
            if (widgetId != null) putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        }

        internal fun pendingIntent(
            context: Context,
            widgetId: Int? = null,
        ): PendingIntent =
            PendingIntent.getActivity(
                context,
                widgetId ?: 0,
                intent(context, widgetId),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}

/** Main-thread only, never persisted or replayed after process death. */
internal class CallRequest(
    val widget: WidgetBot?,
) {
    private val expires = SystemClock.elapsedRealtime() + 30_000L
    val remainingMs get() = expires - SystemClock.elapsedRealtime()
    var target by mutableStateOf<CallTarget?>(null)

    fun consume(): Boolean {
        if (pending !== this) return false
        pending = null
        return true
    }

    companion object {
        var pending by mutableStateOf<CallRequest?>(null)
    }
}
