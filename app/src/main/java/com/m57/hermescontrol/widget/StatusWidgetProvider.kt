package com.m57.hermescontrol.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.m57.hermescontrol.MainActivity
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.local.DataScope
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.ui.activity.ActivityFeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Date

class StatusWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray,
    ) {
        ids.forEach { StatusWidgets.render(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        options: Bundle,
    ) {
        StatusWidgets.render(context, manager, id)
    }
}

// #175 Never retain feed rows or put server-provided strings in launcher views.
internal data class StatusSample(
    val pending: Int?,
    val running: Int?,
    val time: Long,
) {
    fun stale(now: Long) = now - time !in 0L until 30 * 60_000L
}

internal fun ActivityFeed.statusSample(now: Long) =
    StatusSample(
        pending = approvals.size.takeIf { activeComplete && approvals.all { !it.requestId.isNullOrBlank() } },
        running = runs.size.takeIf { activeComplete },
        time = now,
    )

internal object StatusWidgets {
    const val ACTION_OPEN = "com.m57.hermescontrol.OPEN_STATUS"
    val open = MutableStateFlow(false)
    private val sample = MutableStateFlow<Pair<DataScope, StatusSample>?>(null)

    fun publish(
        owner: DataScope,
        feed: ActivityFeed,
    ) {
        sample.value = owner to feed.statusSample(System.currentTimeMillis())
    }

    fun start(
        context: Context,
        scope: CoroutineScope,
    ) {
        scope.launch(Dispatchers.Main.immediate) {
            combine(AuthManager.dataScopeFlow, HermesWsClient.connectionStatus, sample) { owner, _, current ->
                if (current?.first != owner) sample.value = null
            }.collect {
                val manager = AppWidgetManager.getInstance(context) ?: return@collect
                manager.getAppWidgetIds(ComponentName(context, StatusWidgetProvider::class.java)).forEach {
                    render(context, manager, it)
                }
            }
        }
    }

    fun render(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
    ) {
        val options = manager.getAppWidgetOptions(id)
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val current = sample.value?.takeIf { it.first == AuthManager.dataScopeFlow.value }?.second
        val connected = HermesWsClient.connectionStatus.value == ConnectionStatus.CONNECTED
        manager.updateAppWidget(id, views(context, id, width, height, current, connected))
    }

    fun views(
        context: Context,
        id: Int,
        width: Int,
        height: Int,
        current: StatusSample?,
        connected: Boolean,
    ): RemoteViews {
        val wide = width >= 240 * context.resources.configuration.fontScale
        val large = wide && height >= 180 * context.resources.configuration.fontScale
        val stamp =
            when {
                current == null -> {
                    context.getString(R.string.widget_status_sync)
                }

                !connected -> {
                    context.getString(R.string.widget_status_offline)
                }

                current.stale(System.currentTimeMillis()) -> {
                    context.getString(R.string.widget_status_stale)
                }

                else -> {
                    null
                }
            }
        val visible = current.takeIf { stamp == null }

        fun count(n: Int?) =
            when {
                n == null -> "—"
                n > 99 -> "99+"
                else -> n.toString()
            }
        val pending = context.getString(R.string.widget_status_pending, count(visible?.pending))
        val running = context.getString(R.string.widget_status_running, count(visible?.running))
        val time = current?.let { DateFormat.getTimeFormat(context).format(Date(it.time)) }
        val status =
            when {
                time == null -> context.getString(R.string.widget_status_sync)
                stamp == null -> context.getString(R.string.widget_status_time, time)
                wide -> "$stamp · $time"
                else -> stamp
            }
        val intent =
            Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        val tap = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_IMMUTABLE)
        return RemoteViews(context.packageName, R.layout.widget_status).apply {
            setViewVisibility(
                R.id.status_title,
                if (height <
                    110 * context.resources.configuration.fontScale
                ) {
                    View.GONE
                } else {
                    View.VISIBLE
                },
            )
            setTextViewText(R.id.status_pending, pending)
            setTextViewText(R.id.status_running, running)
            setTextViewText(R.id.status_time, status)
            setViewVisibility(R.id.status_open, if (large) View.VISIBLE else View.GONE)
            for (metric in listOf(R.id.status_pending, R.id.status_running)) {
                setTextViewTextSize(metric, TypedValue.COMPLEX_UNIT_SP, if (wide) 20f else 15f)
            }
            setContentDescription(
                R.id.status_root,
                listOf(pending, running, status, context.getString(R.string.widget_status_open)).joinToString(", "),
            )
            setOnClickPendingIntent(R.id.status_root, tap)
        }
    }
}
