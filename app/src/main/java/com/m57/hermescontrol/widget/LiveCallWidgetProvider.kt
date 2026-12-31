package com.m57.hermescontrol.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.m57.hermescontrol.R
import com.m57.hermescontrol.livecall.LiveCallEntryActivity
import com.m57.hermescontrol.livecall.WidgetBot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class LiveCallWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            LiveCallWidgets
                .read(
                    context,
                    id,
                )?.let { manager.updateAppWidget(id, LiveCallWidgets.views(context, id, it)) }
        }
    }

    override fun onDeleted(
        context: Context,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            LiveCallEntryActivity.pendingIntent(context, id).cancel()
            LiveCallWidgets.save(context, id, null)
        }
    }
}

internal object LiveCallWidgets {
    private fun prefs(context: Context) = context.getSharedPreferences("homie_live_call_widgets", Context.MODE_PRIVATE)

    fun read(
        context: Context,
        id: Int,
    ): WidgetBot? {
        val raw = prefs(context).getString(id.toString(), null) ?: return null
        return runCatching { Json.decodeFromString<WidgetBot>(raw) }.getOrNull()
    }

    fun save(
        context: Context,
        id: Int,
        bot: WidgetBot?,
    ) {
        prefs(context).edit().putString(id.toString(), bot?.let { Json.encodeToString(it) }).apply()
    }

    fun views(
        context: Context,
        id: Int,
        bot: WidgetBot,
    ) = RemoteViews(context.packageName, R.layout.widget_live_call).apply {
        setTextViewText(R.id.widget_bot_name, bot.title)
        setTextViewText(R.id.widget_initials, bot.title.take(2).uppercase())
        setContentDescription(
            R.id.widget_root,
            context.getString(R.string.widget_live_call_content_description, bot.title),
        )
        setOnClickPendingIntent(R.id.widget_root, LiveCallEntryActivity.pendingIntent(context, id))
    }
}
