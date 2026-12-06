package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.NoteNodeApplication
import com.example.R
import com.example.util.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object WidgetPrefs {
    private const val PREF_NAME = "notenode_widgets"

    fun setSingleNoteConfig(context: Context, appWidgetId: Int, noteId: Long, darkTheme: Boolean, alphaPercent: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putLong("note_$appWidgetId", noteId)
            .putBoolean("dark_$appWidgetId", darkTheme)
            .putInt("alpha_$appWidgetId", alphaPercent)
            .apply()
    }

    fun getNoteId(context: Context, appWidgetId: Int): Long =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getLong("note_$appWidgetId", -1L)

    fun isDark(context: Context, appWidgetId: Int): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getBoolean("dark_$appWidgetId", true)

    fun getAlphaPercent(context: Context, appWidgetId: Int): Int =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).getInt("alpha_$appWidgetId", 100)
}

object WidgetUpdater {
    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val providers = listOf(
            QuickCaptureWidgetProvider::class.java,
            PinnedNotesWidgetProvider::class.java,
            ChecklistWidgetProvider::class.java,
            RecentNotesWidgetProvider::class.java,
            SingleNoteWidgetProvider::class.java,
            ReminderWidgetProvider::class.java,
            MinimalShortcutWidgetProvider::class.java
        )
        providers.forEach { cls ->
            val ids = manager.getAppWidgetIds(ComponentName(context, cls))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, cls).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
                manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list_view)
            }
        }
    }

    fun openAppPendingIntent(context: Context, requestCode: Int, actionType: String? = null, noteId: Long = -1L): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (actionType != null) putExtra(MainActivity.EXTRA_WIDGET_ACTION, actionType)
            if (noteId > 0L) putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, noteId)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class QuickCaptureWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_quick_capture)
            views.setOnClickPendingIntent(R.id.btn_capture_text, WidgetUpdater.openAppPendingIntent(context, 101, "NEW_TEXT"))
            views.setOnClickPendingIntent(R.id.btn_capture_checklist, WidgetUpdater.openAppPendingIntent(context, 102, "NEW_CHECKLIST"))
            views.setOnClickPendingIntent(R.id.btn_capture_voice, WidgetUpdater.openAppPendingIntent(context, 103, "NEW_VOICE"))
            views.setOnClickPendingIntent(R.id.btn_capture_draw, WidgetUpdater.openAppPendingIntent(context, 104, "NEW_DRAWING"))
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}

class MinimalShortcutWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_minimal_shortcut)
            views.setOnClickPendingIntent(R.id.shortcut_notes, WidgetUpdater.openAppPendingIntent(context, 201))
            views.setOnClickPendingIntent(R.id.shortcut_search, WidgetUpdater.openAppPendingIntent(context, 202, "OPEN_SEARCH"))
            views.setOnClickPendingIntent(R.id.shortcut_new, WidgetUpdater.openAppPendingIntent(context, 203, "NEW_TEXT"))
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}

class PinnedNotesWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateCollectionWidget(context, appWidgetManager, appWidgetIds, "PINNED.", NoteListRemoteViewsService.MODE_PINNED, 300)
    }
}

class RecentNotesWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateCollectionWidget(context, appWidgetManager, appWidgetIds, "RECENT.", NoteListRemoteViewsService.MODE_RECENT, 400)
    }
}

class ChecklistWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { appWidgetId ->
            val views = buildCollectionRemoteViews(
                context,
                appWidgetId,
                "CHECKLIST.",
                NoteListRemoteViewsService.MODE_CHECKLIST,
                500,
                "NEW_CHECKLIST"
            )
            val toggleIntent = Intent(context, ChecklistWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_CHECKLIST
            }
            val togglePi = PendingIntent.getBroadcast(
                context,
                555,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_list_view, togglePi)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_CHECKLIST) {
            val itemId = intent.getLongExtra(EXTRA_ITEM_ID, -1L)
            val nextChecked = intent.getBooleanExtra(EXTRA_NEXT_CHECKED, false)
            if (itemId > 0L) {
                val app = context.applicationContext as? NoteNodeApplication ?: return
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        app.repository.toggleChecklistItem(itemId, nextChecked)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_CHECKLIST = "com.example.WIDGET_TOGGLE_CHECKLIST"
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_NEXT_CHECKED = "extra_next_checked"
    }
}

class ReminderWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { appWidgetId ->
            val views = buildCollectionRemoteViews(
                context,
                appWidgetId,
                "REMINDERS.",
                NoteListRemoteViewsService.MODE_REMINDERS,
                600,
                "OPEN_REMINDERS"
            )
            val completeIntent = Intent(context, ReminderWidgetProvider::class.java).apply {
                action = ACTION_COMPLETE_REMINDER
            }
            val completePi = PendingIntent.getBroadcast(
                context,
                655,
                completeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_list_view, completePi)
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_COMPLETE_REMINDER) {
            val remId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
            if (remId > 0L) {
                val app = context.applicationContext as? NoteNodeApplication ?: return
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        app.repository.completeReminder(remId, true)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_COMPLETE_REMINDER = "com.example.WIDGET_COMPLETE_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
    }
}

class SingleNoteWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext as? NoteNodeApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { appWidgetId ->
                    val views = RemoteViews(context.packageName, R.layout.widget_single_note)
                    val noteId = WidgetPrefs.getNoteId(context, appWidgetId)
                    val isDark = WidgetPrefs.isDark(context, appWidgetId)
                    val alphaPct = WidgetPrefs.getAlphaPercent(context, appWidgetId)

                    val bgColor = if (isDark) Color.argb((alphaPct * 255) / 100, 13, 13, 13)
                    else Color.argb((alphaPct * 255) / 100, 255, 255, 255)
                    views.setInt(R.id.widget_root, "setBackgroundColor", bgColor)
                    views.setTextColor(R.id.single_note_title, if (isDark) Color.WHITE else Color.BLACK)
                    views.setTextColor(R.id.single_note_body, if (isDark) Color.parseColor("#FFA0A0A0") else Color.parseColor("#FF444444"))

                    val noteDetails = if (noteId > 0L) app.repository.getNoteById(noteId) else null
                    if (noteDetails == null || noteDetails.note.isTrashed) {
                        views.setTextViewText(R.id.single_note_title, "NoteNode")
                        views.setTextViewText(R.id.single_note_body, "Tap to select or create a note.")
                        views.setTextViewText(R.id.single_note_meta, "SINGLE NOTE WIDGET")
                        views.setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.openAppPendingIntent(context, 700 + appWidgetId))
                    } else if (noteDetails.note.isLocked) {
                        views.setTextViewText(R.id.single_note_title, "Locked Note")
                        views.setTextViewText(R.id.single_note_body, "Protected content hidden. Tap to authenticate in NoteNode.")
                        views.setTextViewText(R.id.single_note_meta, "ENCRYPTED")
                        views.setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.openAppPendingIntent(context, 700 + appWidgetId, noteId = noteId))
                    } else {
                        val checklistPreview = noteDetails.checklistItems.sortedBy { it.position }
                            .joinToString("\n") { "${if (it.isChecked) "[✓]" else "[ ]"} ${it.text}" }
                        val body = listOf(checklistPreview, noteDetails.note.content).filter { it.isNotBlank() }.joinToString("\n\n")
                        views.setTextViewText(R.id.single_note_title, noteDetails.note.title.ifBlank { "Untitled" })
                        views.setTextViewText(R.id.single_note_body, body.ifBlank { "Empty note" })
                        views.setTextViewText(R.id.single_note_meta, DateTimeUtils.formatCardTimestamp(noteDetails.note.updatedAt))
                        views.setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.openAppPendingIntent(context, 700 + appWidgetId, noteId = noteId))
                    }
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

private fun updateCollectionWidget(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
    heading: String,
    mode: String,
    baseReqCode: Int
) {
    appWidgetIds.forEach { appWidgetId ->
        val views = buildCollectionRemoteViews(context, appWidgetId, heading, mode, baseReqCode, "NEW_TEXT")
        val clickIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val templatePi = PendingIntent.getActivity(
            context,
            baseReqCode + 50,
            clickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        views.setPendingIntentTemplate(R.id.widget_list_view, templatePi)
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
}

private fun buildCollectionRemoteViews(
    context: Context,
    appWidgetId: Int,
    heading: String,
    mode: String,
    baseReqCode: Int,
    addAction: String
): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_list_container)
    views.setTextViewText(R.id.widget_heading, heading)
    views.setOnClickPendingIntent(R.id.widget_add_btn, WidgetUpdater.openAppPendingIntent(context, baseReqCode + appWidgetId, addAction))

    val serviceIntent = Intent(context, NoteListRemoteViewsService::class.java).apply {
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        putExtra(NoteListRemoteViewsService.EXTRA_MODE, mode)
        data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
    }
    views.setRemoteAdapter(R.id.widget_list_view, serviceIntent)
    views.setEmptyView(R.id.widget_list_view, R.id.widget_empty_view)
    views.setViewVisibility(R.id.widget_empty_view, View.VISIBLE)
    return views
}
