package com.example.ui.editor

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.backup.ExportFormat
import com.example.data.local.FolderWithCount
import com.example.data.local.NoteVersionEntity
import com.example.data.local.RepeatInterval
import com.example.data.local.TagWithCount
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors
import com.example.ui.theme.NoteTintOptions
import com.example.util.DateTimeUtils
import java.util.Calendar

@Composable
fun AppearanceOptionsDialog(
    currentColorHex: Long,
    isMarkdownMode: Boolean,
    isReadingMode: Boolean,
    isFullScreen: Boolean,
    onSelectColor: (Long) -> Unit,
    onToggleMarkdown: (Boolean) -> Unit,
    onToggleReadingMode: (Boolean) -> Unit,
    onToggleFullScreen: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("APPEARANCE & MODE", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("NOTE BACKGROUND", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = colors.textMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NoteTintOptions.forEach { (hex, label) ->
                        val active = currentColorHex == hex
                        val swatchColor = if (hex == 0L) colors.background else Color(hex)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) colors.accent else colors.border,
                                    shape = CircleShape
                                )
                                .clickable { onSelectColor(hex) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (active) {
                                Icon(Icons.Outlined.Check, contentDescription = label, tint = colors.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Markdown Preview Mode", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isMarkdownMode, onCheckedChange = onToggleMarkdown)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Reading Mode", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isReadingMode, onCheckedChange = onToggleReadingMode)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Full-Screen Writing", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isFullScreen, onCheckedChange = onToggleFullScreen)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("DONE") }
        }
    )
}

@Composable
fun FindReplaceDialog(
    contentText: String,
    onReplaceAll: (find: String, replace: String) -> Unit,
    onDismiss: () -> Unit
) {
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    val matchCount = remember(contentText, findQuery) {
        if (findQuery.isBlank()) 0
        else Regex(Regex.escape(findQuery), RegexOption.IGNORE_CASE).findAll(contentText).count()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("FIND & REPLACE", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    label = { Text("Find") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = replaceQuery,
                    onValueChange = { replaceQuery = it },
                    label = { Text("Replace with") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "$matchCount match(es) found",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (findQuery.isNotBlank()) {
                        onReplaceAll(findQuery, replaceQuery)
                    }
                    onDismiss()
                },
                enabled = matchCount > 0
            ) { Text("REPLACE ALL") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CLOSE") }
        }
    )
}

@Composable
fun VersionHistoryDialog(
    versions: List<NoteVersionEntity>,
    onRestore: (NoteVersionEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.History, contentDescription = null)
                Text("VERSION HISTORY", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp)
            }
        },
        text = {
            if (versions.isEmpty()) {
                Text("No saved snapshots yet. Snapshots are recorded automatically as you edit.", style = MaterialTheme.typography.bodySmall)
            } else {
                LazyColumn(
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(versions, key = { it.id }) { v ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = DateTimeUtils.formatEditorTimestamp(v.savedAt),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = colors.accent
                                )
                                TextButton(onClick = {
                                    onRestore(v)
                                    onDismiss()
                                }) {
                                    Text("RESTORE", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                                }
                            }
                            Text(
                                text = v.title.ifBlank { "Untitled" },
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            if (v.content.isNotBlank()) {
                                Text(
                                    text = v.content.take(120),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("CLOSE") }
        }
    )
}

@Composable
fun TagPickerDialog(
    allTags: List<TagWithCount>,
    assignedTagNames: Set<String>,
    onAddTag: (String) -> Unit,
    onRemoveTag: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var input by remember { mutableStateOf("") }
    val suggestions = remember(allTags, input, assignedTagNames) {
        val q = input.trim().removePrefix("#").lowercase()
        allTags.filter {
            !assignedTagNames.contains(it.tag.name) && (q.isBlank() || it.tag.name.contains(q))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("TAGS", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("Add or search tag") },
                        prefix = { Text("#") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (input.isNotBlank()) {
                                onAddTag(input)
                                input = ""
                            }
                        },
                        enabled = input.isNotBlank()
                    ) { Text("ADD") }
                }
                if (assignedTagNames.isNotEmpty()) {
                    Text("ASSIGNED", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = colors.textMuted)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        allTags.filter { assignedTagNames.contains(it.tag.name) }.forEach { t ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("#${t.tag.name}", style = MaterialTheme.typography.bodyMedium, color = colors.accent)
                                TextButton(onClick = { onRemoveTag(t.tag.id) }) { Text("REMOVE") }
                            }
                        }
                    }
                }
                if (suggestions.isNotEmpty()) {
                    Text("SUGGESTIONS", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = colors.textMuted)
                    LazyColumn(modifier = Modifier.height(140.dp)) {
                        items(suggestions, key = { it.tag.id }) { s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAddTag(s.tag.name) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("#${s.tag.name}", style = MaterialTheme.typography.bodyMedium)
                                Text("${s.noteCount} notes", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = colors.textMuted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("DONE") } }
    )
}

@Composable
fun FolderPickerDialog(
    folders: List<FolderWithCount>,
    currentFolderId: Long?,
    onSelectFolder: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("MOVE TO FOLDER", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
        text = {
            LazyColumn(modifier = Modifier.height(260.dp)) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFolder(null); onDismiss() }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Root (No Folder)")
                        if (currentFolderId == null) Icon(Icons.Outlined.Check, contentDescription = "Selected")
                    }
                }
                items(folders, key = { it.folder.id }) { f ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectFolder(f.folder.id); onDismiss() }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Folder, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(f.folder.name)
                        }
                        if (currentFolderId == f.folder.id) Icon(Icons.Outlined.Check, contentDescription = "Selected")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("CLOSE") } }
    )
}

@Composable
fun ReminderSetupDialog(
    initialTitle: String,
    initialTriggerMillis: Long = System.currentTimeMillis() + 3_600_000L,
    onConfirm: (title: String, triggerAtMillis: Long, repeat: RepeatInterval, customDays: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initialTitle) }
    var triggerMillis by remember { mutableLongStateOf(initialTriggerMillis) }
    var repeat by remember { mutableStateOf(RepeatInterval.NONE) }
    var customDays by remember { mutableIntStateOf(2) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SET REMINDER", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Reminder label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = DateTimeUtils.formatReminderDateTime(triggerMillis),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = triggerMillis }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                cal.set(Calendar.YEAR, y)
                                cal.set(Calendar.MONTH, m)
                                cal.set(Calendar.DAY_OF_MONTH, d)
                                triggerMillis = cal.timeInMillis
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    }) { Text("DATE") }

                    OutlinedButton(onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = triggerMillis }
                        TimePickerDialog(
                            context,
                            { _, h, min ->
                                cal.set(Calendar.HOUR_OF_DAY, h)
                                cal.set(Calendar.MINUTE, min)
                                cal.set(Calendar.SECOND, 0)
                                triggerMillis = cal.timeInMillis
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            true
                        ).show()
                    }) { Text("TIME") }
                }

                Text("REPEAT", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                Column {
                    RepeatInterval.entries.forEach { interval ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { repeat = interval }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(interval.label, style = MaterialTheme.typography.bodyMedium)
                            if (repeat == interval) {
                                Icon(Icons.Outlined.Check, contentDescription = null)
                            }
                        }
                    }
                }
                if (repeat == RepeatInterval.CUSTOM_DAYS) {
                    OutlinedTextField(
                        value = customDays.toString(),
                        onValueChange = { customDays = it.toIntOrNull()?.coerceAtLeast(1) ?: 1 },
                        label = { Text("Repeat every N days") },
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(title, triggerMillis, repeat, customDays)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalNoteNodeColors.current.accent,
                    contentColor = LocalNoteNodeColors.current.onAccent
                )
            ) { Text("SAVE") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } }
    )
}

@Composable
fun ExportFormatDialog(
    onSelectFormat: (ExportFormat) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("EXPORT FORMAT", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportFormat.entries.forEach { fmt ->
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSelectFormat(fmt)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(fmt.label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}
