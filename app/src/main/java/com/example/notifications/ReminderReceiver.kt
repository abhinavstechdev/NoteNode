package com.example.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.NoteNodeApplication
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? NoteNodeApplication ?: return
        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
        val noteId = intent.getLongExtra(ReminderScheduler.EXTRA_NOTE_ID, -1L)
        if (reminderId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = app.preferencesRepository.preferences.first()
                when (intent.action) {
                    ReminderScheduler.ACTION_REMINDER_COMPLETE -> {
                        app.repository.completeReminder(reminderId, completed = true)
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.cancel(reminderId.toInt())
                    }
                    ReminderScheduler.ACTION_REMINDER_SNOOZE -> {
                        app.repository.snoozeReminder(reminderId, prefs.defaultSnoozeMinutes)
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.cancel(reminderId.toInt())
                    }
                    else -> {
                        if (!prefs.reminderNotificationsEnabled) return@launch
                        val details = if (noteId > 0) app.repository.getNoteById(noteId) else null
                        val noteLocked = details?.note?.isLocked == true
                        val rawTitle = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE).orEmpty()
                        val displayTitle = when {
                            noteLocked -> "Locked Note Reminder"
                            rawTitle.isNotBlank() -> rawTitle
                            details != null && details.note.title.isNotBlank() -> details.note.title
                            else -> "NoteNode Reminder"
                        }

                        ReminderScheduler.ensureChannel(context)

                        val openIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(MainActivity.EXTRA_OPEN_NOTE_ID, noteId)
                        }
                        val openPi = PendingIntent.getActivity(
                            context,
                            (reminderId * 10 + 1).toInt(),
                            openIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val completeIntent = Intent(context, ReminderReceiver::class.java).apply {
                            action = ReminderScheduler.ACTION_REMINDER_COMPLETE
                            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                            putExtra(ReminderScheduler.EXTRA_NOTE_ID, noteId)
                        }
                        val completePi = PendingIntent.getBroadcast(
                            context,
                            (reminderId * 10 + 2).toInt(),
                            completeIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
                            action = ReminderScheduler.ACTION_REMINDER_SNOOZE
                            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                            putExtra(ReminderScheduler.EXTRA_NOTE_ID, noteId)
                        }
                        val snoozePi = PendingIntent.getBroadcast(
                            context,
                            (reminderId * 10 + 3).toInt(),
                            snoozeIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val builder = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
                            .setSmallIcon(R.drawable.ic_launcher_foreground)
                            .setContentTitle(displayTitle)
                            .setContentText(if (noteLocked) "Authenticate in NoteNode to view contents" else "Tap to open note")
                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                            .setAutoCancel(true)
                            .setContentIntent(openPi)
                            .addAction(0, "Complete", completePi)
                            .addAction(0, "Snooze ${prefs.defaultSnoozeMinutes}m", snoozePi)

                        if (!prefs.reminderSoundEnabled) {
                            builder.setSilent(true)
                        }
                        if (!prefs.reminderVibrationEnabled) {
                            builder.setVibrate(longArrayOf(0L))
                        }

                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.notify(reminderId.toInt(), builder.build())
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
