package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AttachmentEntity
import com.example.data.local.FolderWithCount
import com.example.data.local.NoteType
import com.example.data.local.NoteWithDetails
import com.example.data.preferences.AutoLockTimeout
import com.example.data.preferences.FabTapAction
import com.example.data.preferences.NotesLayoutMode
import com.example.data.preferences.NotesSortOrder
import com.example.data.preferences.TrashRetentionDays
import com.example.data.preferences.UserPreferences
import com.example.data.repository.StorageBreakdown
import com.example.ui.NoteNodeViewModel
import com.example.ui.components.DotMatrixHeading
import com.example.ui.components.DottedEmptyState
import com.example.ui.components.EmptyStateType
import com.example.ui.components.NothingCard
import com.example.ui.theme.AppAccentColor
import com.example.ui.theme.AppFontSizeScale
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CardAppearance
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors
import com.example.util.DateTimeUtils
import com.example.util.FileAttachmentHelper
import java.io.File

// ---- ARCHIVE SCREEN ----

@Composable
fun ArchiveScreen(
    archivedNotes: List<NoteWithDetails>,
    preferences: UserPreferences,
    unlockedNoteIds: Set<Long>,
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit,
    onRestoreNotes: (List<Long>) -> Unit,
    onDeleteNotes: (List<Long>) -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var query by remember { mutableStateOf("") }
    var sortDesc by remember { mutableStateOf(true) }

    val filtered = remember(archivedNotes, query, sortDesc) {
        val q = query.trim().lowercase()
        val list = archivedNotes.filter {
            q.isBlank() || (!it.note.isLocked && (it.note.title.lowercase().contains(q) || it.note.content.lowercase().contains(q)))
        }
        if (sortDesc) list.sortedByDescending { it.note.updatedAt }
        else list.sortedBy { it.note.updatedAt }
    }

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
                DotMatrixHeading(text = "ARCHIVE", fontSize = 28.sp)
            }
            Row {
                if (archivedNotes.isNotEmpty()) {
                    TextButton(onClick = { onRestoreNotes(archivedNotes.map { it.note.id }) }) {
                        Text("RESTORE ALL", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = colors.accent)
                    }
                }
                TextButton(onClick = { sortDesc = !sortDesc }) {
                    Text(if (sortDesc) "NEWEST" else "OLDEST", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp)
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search archive...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = "Clear") }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        )

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                DottedEmptyState(
                    type = EmptyStateType.ARCHIVE,
                    title = "ARCHIVE IS EMPTY",
                    subtitle = "Archive notes to keep them out of your main feed without deleting them."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { "arch_${it.note.id}" }) { n ->
                    val lockedHidden = n.note.isLocked && (preferences.hideLockedPreviews || !unlockedNoteIds.contains(n.note.id))
                    NothingCard(onClick = { onOpenNote(n.note.id) }, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (lockedHidden) "Locked Note" else n.note.title.ifBlank { "Untitled" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                if (!lockedHidden && n.note.content.isNotBlank()) {
                                    Text(
                                        text = n.note.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        maxLines = 2
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = { onRestoreNotes(listOf(n.note.id)) }) {
                                    Icon(Icons.Outlined.Unarchive, contentDescription = "Restore", tint = colors.textPrimary)
                                }
                                IconButton(onClick = { onDeleteNotes(listOf(n.note.id)) }) {
                                    Icon(Icons.Outlined.DeleteForever, contentDescription = "Move to trash", tint = colors.accent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- TRASH SCREEN ----

@Composable
fun TrashScreen(
    trashedNotes: List<NoteWithDetails>,
    retentionDays: TrashRetentionDays,
    onBack: () -> Unit,
    onRestoreNote: (Long) -> Unit,
    onRestoreAll: () -> Unit,
    onDeletePermanently: (Long) -> Unit,
    onEmptyTrash: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmSingleDeleteId by remember { mutableStateOf<Long?>(null) }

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
                DotMatrixHeading(text = "TRASH", fontSize = 28.sp)
            }
            if (trashedNotes.isNotEmpty()) {
                Row {
                    TextButton(onClick = onRestoreAll) {
                        Text("RESTORE ALL", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                    }
                    TextButton(onClick = { confirmEmpty = true }) {
                        Text("EMPTY", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = colors.accent)
                    }
                }
            }
        }

        Text(
            text = if (retentionDays.days > 0) "AUTO-DELETES AFTER ${retentionDays.days} DAYS" else "MANUAL PERMANENT DELETION",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            color = colors.textMuted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )

        if (trashedNotes.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                DottedEmptyState(
                    type = EmptyStateType.TRASH,
                    title = "TRASH IS EMPTY",
                    subtitle = "Deleted notes remain recoverable here before permanent removal."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(trashedNotes, key = { "tr_${it.note.id}" }) { n ->
                    NothingCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (n.note.isLocked) "Locked Note" else n.note.title.ifBlank { "Untitled" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = DateTimeUtils.formatCardTimestamp(n.note.trashedAt ?: n.note.updatedAt),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = colors.textMuted
                                )
                            }
                            Row {
                                IconButton(onClick = { onRestoreNote(n.note.id) }) {
                                    Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = colors.textPrimary)
                                }
                                IconButton(onClick = { confirmSingleDeleteId = n.note.id }) {
                                    Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete permanently", tint = colors.accent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("EMPTY TRASH", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = { Text("Permanently delete all ${trashedNotes.size} note(s)? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { onEmptyTrash(); confirmEmpty = false },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("DELETE ALL") }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("CANCEL") } }
        )
    }

    if (confirmSingleDeleteId != null) {
        val targetId = confirmSingleDeleteId!!
        AlertDialog(
            onDismissRequest = { confirmSingleDeleteId = null },
            title = { Text("PERMANENT DELETE", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = { Text("Delete this note permanently? Attachments will also be removed.") },
            confirmButton = {
                Button(
                    onClick = { onDeletePermanently(targetId); confirmSingleDeleteId = null },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("DELETE") }
            },
            dismissButton = { TextButton(onClick = { confirmSingleDeleteId = null }) { Text("CANCEL") } }
        )
    }
}

// ---- ATTACHMENTS MANAGER SCREEN ----

@Composable
fun AttachmentsManagerScreen(
    attachments: List<AttachmentEntity>,
    onBack: () -> Unit,
    onDeleteAttachment: (AttachmentEntity) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalNoteNodeColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            DotMatrixHeading(text = "FILES", fontSize = 28.sp)
        }

        if (attachments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                DottedEmptyState(
                    type = EmptyStateType.NOTES,
                    title = "NO ATTACHMENTS",
                    subtitle = "Images, voice recordings, drawings, and documents stored offline appear here."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(attachments, key = { "attm_${it.id}" }) { att ->
                    NothingCard(
                        onClick = {
                            if (!att.isEncrypted) {
                                FileAttachmentHelper.openFileExternal(context, File(att.filePath), att.mimeType)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = colors.accent)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(att.displayName, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                    Text(
                                        text = "${att.type} • ${DateTimeUtils.formatBytes(att.sizeBytes)}${if (att.isEncrypted) " • ENCRYPTED" else ""}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        color = colors.textMuted
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteAttachment(att) }) {
                                Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete attachment", tint = colors.accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- SETTINGS SCREEN ----

@Composable
fun SettingsScreen(
    viewModel: NoteNodeViewModel,
    preferences: UserPreferences,
    folders: List<FolderWithCount>,
    storageBreakdown: StorageBreakdown,
    onOpenAttachmentsManager: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    onRequestBackupUri: (password: String?) -> Unit,
    onRequestRestoreUri: (password: String?) -> Unit,
    onRequestImportKeepOrText: () -> Unit,
    onRequestExportAllUri: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var showPinSetup by remember { mutableStateOf(false) }
    var showBackupPasswordDialog by remember { mutableStateOf(false) }
    var showRestorePasswordDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 8.dp)
        ) {
            DotMatrixHeading(text = "SETTINGS", fontSize = 32.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "APPEARANCE  •  PRIVACY  •  STORAGE",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.5.sp,
                letterSpacing = 1.5.sp,
                color = colors.textSecondary
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. APPEARANCE
            SettingsSectionHeader("01 // APPEARANCE")
            NothingCard(modifier = Modifier.fillMaxWidth()) {
                SettingsChoiceRow("Theme", preferences.themeMode.label) {
                    val entries = AppThemeMode.entries
                    viewModel.setThemeMode(entries[(entries.indexOf(preferences.themeMode) + 1) % entries.size])
                }
                SettingsDivider()
                SettingsChoiceRow("Accent Color", preferences.accentColor.label) {
                    val entries = AppAccentColor.entries
                    viewModel.setAccentColor(entries[(entries.indexOf(preferences.accentColor) + 1) % entries.size])
                }
                SettingsDivider()
                SettingsChoiceRow("Card Style", preferences.cardAppearance.label) {
                    val entries = CardAppearance.entries
                    viewModel.setCardAppearance(entries[(entries.indexOf(preferences.cardAppearance) + 1) % entries.size])
                }
                SettingsDivider()
                SettingsChoiceRow("Notes Layout", preferences.layoutMode.label) {
                    val entries = NotesLayoutMode.entries
                    viewModel.setLayoutMode(entries[(entries.indexOf(preferences.layoutMode) + 1) % entries.size])
                }
                SettingsDivider()
                SettingsChoiceRow("Font Size", preferences.fontSizeScale.label) {
                    val entries = AppFontSizeScale.entries
                    viewModel.setFontSizeScale(entries[(entries.indexOf(preferences.fontSizeScale) + 1) % entries.size])
                }
                SettingsDivider()
                SettingsChoiceRow("Font Style", preferences.fontStyle.label) {
                    val entries = AppFontStyle.entries
                    viewModel.setFontStyle(entries[(entries.indexOf(preferences.fontStyle) + 1) % entries.size])
                }
                SettingsDivider()
                SettingsToggleRow("Compact Spacing", "Tighter card padding", preferences.compactSpacing) {
                    viewModel.setCompactSpacing(it)
                }
            }

            // 2. NOTE PREFERENCES
            SettingsSectionHeader("02 // NOTE PREFERENCES")
            NothingCard(modifier = Modifier.fillMaxWidth()) {
                SettingsChoiceRow("Default Note Type", preferences.defaultNoteType.name) {
                    val entries = NoteType.entries
                    viewModel.setDefaultNoteType(entries[(entries.indexOf(preferences.defaultNoteType) + 1) % entries.size])
                }
                SettingsDivider()
                val defaultFolderName = folders.firstOrNull { it.folder.id == preferences.defaultFolderId }?.folder?.name ?: "None (Root)"
                SettingsChoiceRow("Default Folder", defaultFolderName) {
                    val opts = listOf<Long?>(null) + folders.map { it.folder.id }
                    val nextIdx = (opts.indexOf(preferences.defaultFolderId) + 1) % opts.size
                    viewModel.setDefaultFolderId(opts[nextIdx])
                }
                SettingsDivider()
                SettingsChoiceRow("Default Sort", preferences.defaultSortOrder.label) {
                    val entries = NotesSortOrder.entries
                    viewModel.setDefaultSortOrder(entries[(entries.indexOf(preferences.defaultSortOrder) + 1) % entries.size])
                }
                SettingsDivider()
                SettingsChoiceRow("FAB Tap Behavior", preferences.fabTapAction.label) {
                    val entries = FabTapAction.entries
                    viewModel.setFabTapAction(entries[(entries.indexOf(preferences.fabTapAction) + 1) % entries.size])
                }
                SettingsDivider()
                SettingsToggleRow("Automatic Saving", "Save continuously while editing", preferences.autoSaveEnabled) {
                    viewModel.setAutoSave(it)
                }
                SettingsDivider()
                SettingsToggleRow("Move Checked to Bottom", "Sink completed checklist items", preferences.moveCheckedToBottom) {
                    viewModel.setMoveCheckedToBottom(it)
                }
                SettingsDivider()
                SettingsToggleRow("Show Timestamps", "Display date metadata on cards", preferences.showTimestamps) {
                    viewModel.setShowTimestamps(it)
                }
                SettingsDivider()
                SettingsChoiceRow("Preview Length", "${preferences.previewMaxLines} lines") {
                    val next = when (preferences.previewMaxLines) {
                        3 -> 5
                        5 -> 8
                        else -> 3
                    }
                    viewModel.setPreviewMaxLines(next)
                }
                SettingsDivider()
                SettingsToggleRow("Markdown Mode Default", "Render markdown in new notes", preferences.defaultMarkdownMode) {
                    viewModel.setDefaultMarkdownMode(it)
                }
            }

            // 3. PRIVACY
            SettingsSectionHeader("03 // PRIVACY & SECURITY")
            NothingCard(modifier = Modifier.fillMaxWidth()) {
                SettingsToggleRow(
                    title = "Application Lock",
                    subtitle = if (preferences.hasPinConfigured) "Require passcode on launch" else "Tap to set passcode",
                    checked = preferences.appLockEnabled
                ) { enable ->
                    if (enable && !preferences.hasPinConfigured) {
                        showPinSetup = true
                    } else {
                        viewModel.setAppLockEnabled(enable)
                    }
                }
                SettingsDivider()
                SettingsChoiceRow(
                    "Passcode",
                    if (preferences.hasPinConfigured) "Change PIN" else "Set PIN"
                ) { showPinSetup = true }
                SettingsDivider()
                SettingsToggleRow("Biometric Authentication", "Unlock with fingerprint / biometrics", preferences.biometricEnabled) {
                    viewModel.setBiometricEnabled(it)
                }
                SettingsDivider()
                SettingsChoiceRow("Auto-Lock Timeout", preferences.autoLockTimeout.label) {
                    val entries = AutoLockTimeout.entries
                    viewModel.setAutoLockTimeout(entries[(entries.indexOf(preferences.autoLockTimeout) + 1) % entries.size])
                }
                SettingsDivider()
                SettingsToggleRow("Screenshot Protection", "Block screenshots & recent-app previews", preferences.screenshotProtection) {
                    viewModel.setScreenshotProtection(it)
                }
                SettingsDivider()
                SettingsToggleRow("Hide Locked Previews", "Mask locked notes in lists & widgets", preferences.hideLockedPreviews) {
                    viewModel.setHideLockedPreviews(it)
                }
                SettingsDivider()
                SettingsToggleRow("Encrypted Backups Default", "Protect backups with AES-256 password", preferences.encryptedBackupsByDefault) {
                    viewModel.setEncryptedBackupsByDefault(it)
                }
            }

            // 4. NOTIFICATIONS
            SettingsSectionHeader("04 // NOTIFICATIONS")
            NothingCard(modifier = Modifier.fillMaxWidth()) {
                SettingsToggleRow("Reminder Notifications", "Deliver scheduled note alerts", preferences.reminderNotificationsEnabled) {
                    viewModel.setReminderNotificationsEnabled(it)
                }
                SettingsDivider()
                SettingsToggleRow("Notification Sound", "Play alert tone", preferences.reminderSoundEnabled) {
                    viewModel.setReminderSoundEnabled(it)
                }
                SettingsDivider()
                SettingsToggleRow("Vibration", "Vibrate on reminder alert", preferences.reminderVibrationEnabled) {
                    viewModel.setReminderVibrationEnabled(it)
                }
                SettingsDivider()
                SettingsChoiceRow("Default Snooze", "${preferences.defaultSnoozeMinutes} minutes") {
                    val opts = listOf(5, 10, 15, 30, 60)
                    val next = opts[(opts.indexOf(preferences.defaultSnoozeMinutes).coerceAtLeast(0) + 1) % opts.size]
                    viewModel.setDefaultSnoozeMinutes(next)
                }
            }

            // 5. DATA & STORAGE
            SettingsSectionHeader("05 // DATA & STORAGE")
            NothingCard(modifier = Modifier.fillMaxWidth()) {
                SettingsChoiceRow(
                    "Storage Used",
                    "${DateTimeUtils.formatBytes(storageBreakdown.totalBytes)} (Tap to manage)"
                ) { onOpenAttachmentsManager() }
                SettingsDivider()
                SettingsChoiceRow("Browse Archive", "Search & restore archived notes") { onOpenArchive() }
                SettingsDivider()
                SettingsChoiceRow("Browse Trash", "Recover or purge deleted notes") { onOpenTrash() }
                SettingsDivider()
                SettingsChoiceRow("Create Full Backup", "Save .notenode archive") {
                    if (preferences.encryptedBackupsByDefault) showBackupPasswordDialog = true
                    else onRequestBackupUri(null)
                }
                SettingsDivider()
                SettingsChoiceRow("Restore Backup", "Load .notenode archive") {
                    showRestorePasswordDialog = true
                }
                SettingsDivider()
                SettingsChoiceRow("Import Notes", "TXT, Markdown, or Google Keep Takeout") {
                    onRequestImportKeepOrText()
                }
                SettingsDivider()
                SettingsChoiceRow("Export All Notes", "Export collection as Markdown") {
                    onRequestExportAllUri()
                }
                SettingsDivider()
                SettingsChoiceRow("Trash Retention", preferences.trashRetention.label) {
                    val entries = TrashRetentionDays.entries
                    viewModel.setTrashRetention(entries[(entries.indexOf(preferences.trashRetention) + 1) % entries.size])
                }
                SettingsDivider()
                SettingsToggleRow("Automatic Local Backups", "Daily local snapshot in private storage", preferences.autoLocalBackupEnabled) {
                    viewModel.setAutoLocalBackupEnabled(it)
                }
            }

            // 6. ABOUT
            SettingsSectionHeader("06 // ABOUT")
            NothingCard(modifier = Modifier.fillMaxWidth()) {
                SettingsChoiceRow("Application", "NoteNode v1.0.0") {}
                SettingsDivider()
                SettingsChoiceRow("Privacy Policy", "Offline-first • Zero telemetry") {
                    showInfoDialog = "PRIVACY POLICY" to "NoteNode operates 100% offline. Your notes, checklists, voice recordings, drawings, and documents never leave your device unless you explicitly share or export them. Locked notes and encrypted backups use AES-256-GCM encryption."
                }
                SettingsDivider()
                SettingsChoiceRow("Changelog", "v1.0.0 Initial Release") {
                    showInfoDialog = "CHANGELOG v1.0.0" to "• Nothing OS monochrome & dot-matrix UI\n• Rich text, Markdown & nested checklists\n• Voice notes, drawing canvas & OCR extraction\n• Folders, tags, recurring reminders & search\n• AES-256 vault lock & encrypted backups\n• 7 customizable home screen widgets"
                }
                SettingsDivider()
                SettingsChoiceRow("Acknowledgements", "Open-source libraries") {
                    showInfoDialog = "ACKNOWLEDGEMENTS" to "Built with Jetpack Compose, Material 3, AndroidX Room, DataStore, Biometric, Coil, ML Kit Text Recognition, and Google Fonts (Doto, Inter, JetBrains Mono)."
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPinSetup) {
        PinSetupDialog(
            onDismiss = { showPinSetup = false },
            onPinSet = { pin ->
                viewModel.setupPin(pin, enableAppLock = true)
                showPinSetup = false
            }
        )
    }

    if (showBackupPasswordDialog) {
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupPasswordDialog = false },
            title = { Text("ENCRYPT BACKUP", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter a password to encrypt your backup archive (or leave blank for unencrypted).", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = pw, onValueChange = { pw = it }, label = { Text("Backup password") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showBackupPasswordDialog = false
                    onRequestBackupUri(pw.ifBlank { null })
                }) { Text("CONTINUE") }
            },
            dismissButton = { TextButton(onClick = { showBackupPasswordDialog = false }) { Text("CANCEL") } }
        )
    }

    if (showRestorePasswordDialog) {
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestorePasswordDialog = false },
            title = { Text("RESTORE BACKUP", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("If the backup is password-protected, enter the password below before selecting the file.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = pw, onValueChange = { pw = it }, label = { Text("Password (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showRestorePasswordDialog = false
                    onRequestRestoreUri(pw.ifBlank { null })
                }) { Text("CHOOSE FILE") }
            },
            dismissButton = { TextButton(onClick = { showRestorePasswordDialog = false }) { Text("CANCEL") } }
        )
    }

    if (showInfoDialog != null) {
        val (title, body) = showInfoDialog!!
        AlertDialog(
            onDismissRequest = { showInfoDialog = null },
            title = { Text(title, fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = { showInfoDialog = null }) { Text("CLOSE") } }
        )
    }
}

@Composable
private fun SettingsSectionHeader(text: String) {
    val colors = LocalNoteNodeColors.current
    Text(
        text = text,
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 11.sp,
        letterSpacing = 1.4.sp,
        color = colors.textMuted,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = LocalNoteNodeColors.current.border.copy(alpha = 0.6f),
        modifier = Modifier.padding(vertical = 10.dp)
    )
}

@Composable
private fun SettingsChoiceRow(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary)
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = colors.accent
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalNoteNodeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
