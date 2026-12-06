package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.AttachmentType
import com.example.data.local.FolderWithCount
import com.example.data.local.NoteType
import com.example.data.local.NoteWithDetails
import com.example.data.local.ReminderWithNote
import com.example.data.local.RepeatInterval
import com.example.data.local.TagWithCount
import com.example.data.preferences.UserPreferences
import com.example.ui.SearchFilters
import com.example.ui.components.DotMatrixHeading
import com.example.ui.components.DottedEmptyState
import com.example.ui.components.EmptyStateType
import com.example.ui.components.NothingCard
import com.example.ui.components.NothingCheckbox
import com.example.ui.editor.ReminderSetupDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors
import com.example.util.DateTimeUtils
import java.util.Calendar

@Composable
fun RemindersScreen(
    reminders: List<ReminderWithNote>,
    availableNotes: List<NoteWithDetails>,
    preferences: UserPreferences,
    onCompleteReminder: (Long, Boolean) -> Unit,
    onSnoozeReminder: (Long, Int) -> Unit,
    onRescheduleReminder: (noteId: Long, title: String, triggerAt: Long, repeat: RepeatInterval, customDays: Int, existingId: Long) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onOpenNote: (Long) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalNoteNodeColors.current
    var showPickNoteForReminder by remember { mutableStateOf(false) }
    var reminderTargetNoteId by remember { mutableStateOf<Long?>(null) }
    var editingReminder by remember { mutableStateOf<ReminderWithNote?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> showPickNoteForReminder = true }

    val now = System.currentTimeMillis()
    val todayCal = Calendar.getInstance().apply { timeInMillis = now }
    val tomorrowCal = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, 1) }

    val overdue = reminders.filter { !it.reminder.isCompleted && it.reminder.triggerAtMillis < now }
    val today = reminders.filter {
        val c = Calendar.getInstance().apply { timeInMillis = it.reminder.triggerAtMillis }
        !it.reminder.isCompleted && it.reminder.triggerAtMillis >= now && DateTimeUtils.isSameDay(todayCal, c)
    }
    val tomorrow = reminders.filter {
        val c = Calendar.getInstance().apply { timeInMillis = it.reminder.triggerAtMillis }
        !it.reminder.isCompleted && DateTimeUtils.isSameDay(tomorrowCal, c)
    }
    val upcoming = reminders.filter {
        val c = Calendar.getInstance().apply { timeInMillis = it.reminder.triggerAtMillis }
        !it.reminder.isCompleted && it.reminder.triggerAtMillis >= now &&
            !DateTimeUtils.isSameDay(todayCal, c) && !DateTimeUtils.isSameDay(tomorrowCal, c)
    }
    val completed = reminders.filter { it.reminder.isCompleted }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 8.dp)
            ) {
                DotMatrixHeading(text = "REMINDERS", fontSize = 32.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "SCHEDULE  •  REPEAT  •  ACT",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    letterSpacing = 1.6.sp,
                    color = colors.textSecondary
                )
            }

            if (reminders.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DottedEmptyState(
                        type = EmptyStateType.REMINDERS,
                        title = "NO REMINDERS",
                        subtitle = "Link date, time, and recurring alerts directly to any note.",
                        actionLabel = "ADD REMINDER",
                        onAction = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                showPickNoteForReminder = true
                            }
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val sections = listOf(
                        "OVERDUE" to overdue,
                        "TODAY" to today,
                        "TOMORROW" to tomorrow,
                        "UPCOMING" to upcoming,
                        "COMPLETED" to completed
                    )
                    sections.forEach { (sectionTitle, list) ->
                        if (list.isNotEmpty()) {
                            item {
                                Text(
                                    text = "$sectionTitle (${list.size})",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.5.sp,
                                    color = if (sectionTitle == "OVERDUE") colors.accent else colors.textSecondary,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                )
                            }
                            items(list, key = { "rem_${it.reminder.id}" }) { item ->
                                ReminderRowCard(
                                    item = item,
                                    isOverdue = sectionTitle == "OVERDUE",
                                    defaultSnoozeMin = preferences.defaultSnoozeMinutes,
                                    onToggleComplete = { onCompleteReminder(item.reminder.id, !item.reminder.isCompleted) },
                                    onSnooze = { onSnoozeReminder(item.reminder.id, preferences.defaultSnoozeMinutes) },
                                    onReschedule = { editingReminder = item },
                                    onDelete = { onDeleteReminder(item.reminder.id) },
                                    onOpenNote = { onOpenNote(item.reminder.noteId) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    showPickNoteForReminder = true
                }
            },
            shape = CircleShape,
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .size(58.dp)
                .testTag("reminders_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add reminder", modifier = Modifier.size(28.dp))
        }
    }

    if (showPickNoteForReminder) {
        val activeNonTrashed = availableNotes.filter { !it.note.isTrashed }
        AlertDialog(
            onDismissRequest = { showPickNoteForReminder = false },
            title = { Text("LINK REMINDER TO NOTE", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = {
                if (activeNonTrashed.isEmpty()) {
                    Text("Create a note first to attach a reminder to it.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(activeNonTrashed, key = { it.note.id }) { n ->
                            TextButton(
                                onClick = {
                                    reminderTargetNoteId = n.note.id
                                    showPickNoteForReminder = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (n.note.isLocked) "Locked Note" else n.note.title.ifBlank { "Untitled Note" },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPickNoteForReminder = false }) { Text("CLOSE") } }
        )
    }

    if (reminderTargetNoteId != null) {
        val nId = reminderTargetNoteId!!
        val noteTitle = availableNotes.firstOrNull { it.note.id == nId }?.let {
            if (it.note.isLocked) "Locked Note" else it.note.title.ifBlank { "Note Reminder" }
        } ?: "Note Reminder"
        ReminderSetupDialog(
            initialTitle = noteTitle,
            onConfirm = { t, trig, rep, days ->
                onRescheduleReminder(nId, t, trig, rep, days, 0L)
                reminderTargetNoteId = null
            },
            onDismiss = { reminderTargetNoteId = null }
        )
    }

    if (editingReminder != null) {
        val r = editingReminder!!
        ReminderSetupDialog(
            initialTitle = r.reminder.title,
            initialTriggerMillis = r.reminder.triggerAtMillis,
            onConfirm = { t, trig, rep, days ->
                onRescheduleReminder(r.reminder.noteId, t, trig, rep, days, r.reminder.id)
                editingReminder = null
            },
            onDismiss = { editingReminder = null }
        )
    }
}

@Composable
private fun ReminderRowCard(
    item: ReminderWithNote,
    isOverdue: Boolean,
    defaultSnoozeMin: Int,
    onToggleComplete: () -> Unit,
    onSnooze: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: () -> Unit,
    onOpenNote: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    val repeat = runCatching { RepeatInterval.valueOf(item.reminder.repeatInterval) }.getOrDefault(RepeatInterval.NONE)

    NothingCard(onClick = onOpenNote, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NothingCheckbox(
                checked = item.reminder.isCompleted,
                onCheckedChange = onToggleComplete
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.noteIsLocked) "Locked Note Reminder" else item.reminder.title.ifBlank { item.noteTitle.ifBlank { "Reminder" } },
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (item.reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (item.reminder.isCompleted) colors.textMuted else colors.textPrimary
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = if (isOverdue) colors.accent else colors.textSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = DateTimeUtils.formatReminderDateTime(item.reminder.triggerAtMillis),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = if (isOverdue) colors.accent else colors.textSecondary
                    )
                    if (repeat != RepeatInterval.NONE) {
                        Icon(Icons.Outlined.Repeat, contentDescription = repeat.label, tint = colors.textMuted, modifier = Modifier.size(13.dp))
                        Text(
                            text = repeat.label.uppercase(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.5.sp,
                            color = colors.textMuted
                        )
                    }
                }
            }
            if (!item.reminder.isCompleted) {
                IconButton(onClick = onSnooze, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.Snooze, contentDescription = "Snooze $defaultSnoozeMin minutes", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onReschedule, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Outlined.Schedule, contentDescription = "Reschedule", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete reminder", tint = colors.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ---- ADVANCED SEARCH SCREEN ----

@Composable
fun SearchScreen(
    filters: SearchFilters,
    results: List<NoteWithDetails>,
    folders: List<FolderWithCount>,
    tags: List<TagWithCount>,
    onUpdateFilters: ((SearchFilters) -> SearchFilters) -> Unit,
    onClearFilters: () -> Unit,
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var showFilterPanel by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                DotMatrixHeading(text = "SEARCH", fontSize = 28.sp)
            }
            IconButton(onClick = { showFilterPanel = !showFilterPanel }) {
                Icon(
                    Icons.Outlined.FilterList,
                    contentDescription = "Toggle filters",
                    tint = if (showFilterPanel) colors.accent else colors.textPrimary
                )
            }
        }

        OutlinedTextField(
            value = filters.query,
            onValueChange = { q -> onUpdateFilters { it.copy(query = q) } },
            placeholder = { Text("Search titles, checklists, tags, OCR, transcripts...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (filters.query.isNotBlank()) {
                    IconButton(onClick = { onUpdateFilters { it.copy(query = "") } }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear query")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("search_input")
        )

        if (showFilterPanel) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SearchChip("PINNED", filters.pinnedOnly) {
                        onUpdateFilters { it.copy(pinnedOnly = !it.pinnedOnly) }
                    }
                    SearchChip("ARCHIVE", filters.includeArchived) {
                        onUpdateFilters { it.copy(includeArchived = !it.includeArchived) }
                    }
                    SearchChip("7 DAYS", filters.dateRangeDays == 7) {
                        onUpdateFilters { it.copy(dateRangeDays = if (it.dateRangeDays == 7) null else 7) }
                    }
                    SearchChip("30 DAYS", filters.dateRangeDays == 30) {
                        onUpdateFilters { it.copy(dateRangeDays = if (it.dateRangeDays == 30) null else 30) }
                    }
                    NoteType.entries.forEach { t ->
                        SearchChip(t.name, filters.noteType == t) {
                            onUpdateFilters { it.copy(noteType = if (it.noteType == t) null else t) }
                        }
                    }
                    AttachmentType.entries.forEach { at ->
                        SearchChip("HAS:${at.name}", filters.attachmentType == at.name) {
                            onUpdateFilters { it.copy(attachmentType = if (it.attachmentType == at.name) null else at.name) }
                        }
                    }
                }

                if (folders.isNotEmpty() || tags.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        folders.forEach { f ->
                            SearchChip("📁 ${f.folder.name}", filters.folderId == f.folder.id) {
                                onUpdateFilters { it.copy(folderId = if (it.folderId == f.folder.id) null else f.folder.id) }
                            }
                        }
                        tags.forEach { t ->
                            SearchChip("#${t.tag.name}", filters.tagId == t.tag.id) {
                                onUpdateFilters { it.copy(tagId = if (it.tagId == t.tag.id) null else t.tag.id) }
                            }
                        }
                    }
                }
            }
        }

        if (results.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                DottedEmptyState(
                    type = EmptyStateType.SEARCH,
                    title = "NO MATCHES",
                    subtitle = "Try another keyword or clear active filters. Locked notes stay hidden until unlocked.",
                    actionLabel = "RESET FILTERS",
                    onAction = onClearFilters
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(results, key = { "sr_${it.note.id}" }) { note ->
                    SearchResultCard(
                        note = note,
                        query = filters.query,
                        onClick = { onOpenNote(note.note.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalNoteNodeColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.accent else colors.cardSurface)
            .border(1.dp, if (selected) colors.accent else colors.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = if (selected) colors.onAccent else colors.textSecondary
        )
    }
}

@Composable
private fun SearchResultCard(
    note: NoteWithDetails,
    query: String,
    onClick: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    NothingCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = highlightMatch(note.note.title.ifBlank { "Untitled" }, query, colors.accent),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary
        )
        val preview = buildString {
            if (note.note.content.isNotBlank()) append(note.note.content)
            if (note.checklistItems.isNotEmpty()) {
                if (isNotEmpty()) append(" • ")
                append(note.checklistItems.joinToString(", ") { it.text })
            }
        }
        if (preview.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = highlightMatch(preview, query, colors.accent),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = DateTimeUtils.formatCardTimestamp(note.note.updatedAt),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = colors.textMuted
        )
    }
}

private fun highlightMatch(
    text: String,
    query: String,
    accent: androidx.compose.ui.graphics.Color
) = buildAnnotatedString {
    val q = query.trim()
    if (q.isBlank()) {
        append(text)
        return@buildAnnotatedString
    }
    var startIndex = 0
    val lowerText = text.lowercase()
    val lowerQuery = q.lowercase()
    while (startIndex < text.length) {
        val found = lowerText.indexOf(lowerQuery, startIndex)
        if (found == -1) {
            append(text.substring(startIndex))
            break
        }
        append(text.substring(startIndex, found))
        withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold, background = accent.copy(alpha = 0.16f))) {
            append(text.substring(found, found + q.length))
        }
        startIndex = found + q.length
    }
}
