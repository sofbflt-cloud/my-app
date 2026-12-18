package com.paperink.writer

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONArray

/**
 * A quiet desk widget for Android. It mirrors the latest page and opens the
 * current writing screen when tapped. It reads only this app's local notes.
 */
class DeskWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { updateWidget(context, manager, it) }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, DeskWidgetProvider::class.java)
            manager.getAppWidgetIds(component).forEach { updateWidget(context, manager, it) }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val prefs = context.getSharedPreferences("paper_ink_notes", Context.MODE_PRIVATE)
            val notes = runCatching {
                val array = JSONArray(prefs.getString("notes_json", "[]") ?: "[]")
                (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    if (item.optLong("deletedAt", 0L) != 0L) return@mapNotNull null
                    Triple(
                        item.optLong("updatedAt", 0L),
                        item.optString("text", ""),
                        item.optString("divider", "Inbox")
                    )
                }.sortedByDescending { it.first }
            }.getOrDefault(emptyList())

            val latest = notes.firstOrNull()
            val title = latest?.second
                ?.lineSequence()
                ?.firstOrNull { it.isNotBlank() }
                ?.take(34)
                ?.takeIf { it.isNotBlank() }
                ?: "A little room for wonder."
            val preview = latest?.second
                ?.lineSequence()
                ?.filter { it.isNotBlank() }
                ?.drop(1)
                ?.take(3)
                ?.joinToString("\n")
                ?.take(120)
                ?.ifBlank { "Your next sentence is waiting." }
                ?: "Your next sentence is waiting."
            val count = notes.size
            val divider = latest?.third ?: "Inbox"

            val views = RemoteViews(context.packageName, R.layout.widget_desk)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_preview, preview)
            val countLabel = if (count == 1) "letter" else "letters"
            views.setTextViewText(R.id.widget_meta, "$divider  ·  $count $countLabel")

            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pending = PendingIntent.getActivity(
                context,
                widgetId,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
