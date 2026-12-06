package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeUtils {
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val shortDateFormat = SimpleDateFormat("MMM dd", Locale.getDefault())
    private val fullDateFormat = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault())

    fun formatCardTimestamp(millis: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        return when {
            isSameDay(now, target) -> "TODAY  •  ${timeFormat.format(Date(millis))}"
            isYesterday(now, target) -> "YESTERDAY"
            else -> shortDateFormat.format(Date(millis)).uppercase(Locale.getDefault())
        }
    }

    fun formatEditorTimestamp(millis: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        return when {
            isSameDay(now, target) -> "Today, ${timeFormat.format(Date(millis))}"
            isYesterday(now, target) -> "Yesterday, ${timeFormat.format(Date(millis))}"
            else -> fullDateFormat.format(Date(millis))
        }
    }

    fun formatReminderDateTime(millis: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        return when {
            isSameDay(now, target) -> "Today • ${timeFormat.format(Date(millis))}"
            isSameDay(tomorrow, target) -> "Tomorrow • ${timeFormat.format(Date(millis))}"
            else -> fullDateFormat.format(Date(millis))
        }
    }

    fun formatDurationMs(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return String.format(Locale.getDefault(), "%02d:%02d", min, sec)
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            else -> String.format(Locale.getDefault(), "%.2f MB", bytes / (1024f * 1024f))
        }
    }

    fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    fun isYesterday(now: Calendar, target: Calendar): Boolean {
        val y = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        return isSameDay(y, target)
    }
}
