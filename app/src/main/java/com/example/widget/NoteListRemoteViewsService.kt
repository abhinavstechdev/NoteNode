package com.example.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.MainActivity
import com.example.NoteNodeApplication
import com.example.R
import com.example.data.local.NoteNodeDatabase
import com.example.util.DateTimeUtils
import kotlinx.coroutines.runBlocking

class NoteListRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_RECENT
        return NoteWidgetRemoteViewsFactory(applicationContext, mode)
    }

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val MODE_PINNED = "PINNED"
        const val MODE_RECENT = "RECENT"
        const val MODE_CHECKLIST = "CHECKLIST"
        const val MODE_REMINDERS = "REMINDERS"
    }
}

private data class WidgetRowItem(
    val title: String,
    val subtitle: String,
    val isAccent: Boolean,
    val fillInIntent: Intent
)

private class NoteWidgetRemoteViewsFactory(
    private val context: Context,
    private val mode: String
) : RemoteViewsService.RemoteViewsFactory {

    private val rows = mutableListOf<WidgetRowItem>()

    override fun onCreate() {}

    override fun onDataSetChanged() {
        rows.clear()
        val db = (context.applicationContext as? NoteNodeApplication)?.database ?: NoteNodeDatabase.getInstance(context)
        runBlocking {
            when (mode) {
                NoteListRemoteViewsService.MODE_PINNED -> {
                    val pinned = db.noteDao().getPinnedNotesSnapshot().take(12)
                    pinned.forEach { n ->
                        val title = if (n.isLocked) "Locked Note" else n.title.ifBlank { "Untitled" }
                        val sub = if (n.isLocked) "PROTECTED • AUTHENTICATE IN APP" else {
                            n.content.ifBlank { DateTimeUtils.formatCardTimestamp(n.updatedAt) }
                        }
                        rows.add(
                            WidgetRowItem(
                                title = title,
                                subtitle = sub,
                                isAccent = true,
                                fillInIntent = Intent().putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, n.id)
                            )
                        )
                    }
                }
                NoteListRemoteViewsService.MODE_RECENT -> {
                    val recent = db.noteDao().getRecentNotesSnapshot(12)
                    recent.forEach { n ->
                        val title = if (n.isLocked) "Locked Note" else n.title.ifBlank { "Untitled" }
                        val sub = if (n.isLocked) "PROTECTED" else DateTimeUtils.formatCardTimestamp(n.updatedAt)
                        rows.add(
                            WidgetRowItem(
                                title = title,
                                subtitle = sub,
                                isAccent = n.isPinned,
                                fillInIntent = Intent().putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, n.id)
                            )
                        )
                    }
                }
                NoteListRemoteViewsService.MODE_CHECKLIST -> {
                    val all = db.noteDao().getAllNotesSnapshot()
                        .filter { !it.note.isTrashed && !it.note.isArchived && !it.note.isLocked && it.checklistItems.isNotEmpty() }
                        .sortedByDescending { it.note.updatedAt }
                    val target = all.firstOrNull()
                    if (target != null) {
                        target.checklistItems.sortedBy { it.position }.forEach { item ->
                            val prefix = if (item.isChecked) "[✓] " else "[ ] "
                            rows.add(
                                WidgetRowItem(
                                    title = "$prefix${item.text.ifBlank { "Item" }}",
                                    subtitle = target.note.title.ifBlank { "Checklist" },
                                    isAccent = item.isChecked,
                                    fillInIntent = Intent().apply {
                                        putExtra(ChecklistWidgetProvider.EXTRA_ITEM_ID, item.id)
                                        putExtra(ChecklistWidgetProvider.EXTRA_NEXT_CHECKED, !item.isChecked)
                                    }
                                )
                            )
                        }
                    }
                }
                NoteListRemoteViewsService.MODE_REMINDERS -> {
                    val pending = db.reminderDao().getPendingReminders().sortedBy { it.triggerAtMillis }.take(12)
                    pending.forEach { rem ->
                        val note = db.noteDao().getNoteById(rem.noteId)?.note
                        if (note == null || note.isTrashed) return@forEach
                        val title = if (note.isLocked) "Locked Reminder" else rem.title.ifBlank { note.title.ifBlank { "Reminder" } }
                        rows.add(
                            WidgetRowItem(
                                title = title,
                                subtitle = DateTimeUtils.formatReminderDateTime(rem.triggerAtMillis) + " • TAP TO COMPLETE",
                                isAccent = rem.triggerAtMillis < System.currentTimeMillis(),
                                fillInIntent = Intent().putExtra(ReminderWidgetProvider.EXTRA_REMINDER_ID, rem.id)
                            )
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        rows.clear()
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = rows.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_list_item)
        val rv = RemoteViews(context.packageName, R.layout.widget_list_item)
        rv.setTextViewText(R.id.widget_item_title, item.title)
        rv.setTextViewText(R.id.widget_item_subtitle, item.subtitle)
        rv.setTextColor(R.id.widget_item_title, if (item.isAccent) Color.parseColor("#FFE31B23") else Color.WHITE)
        rv.setOnClickFillInIntent(R.id.widget_item_root, item.fillInIntent)
        return rv
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = false
}
