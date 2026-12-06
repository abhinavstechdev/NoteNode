package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Merge
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.FolderEntity
import com.example.data.local.FolderWithCount
import com.example.data.local.NoteWithDetails
import com.example.data.local.TagEntity
import com.example.data.local.TagWithCount
import com.example.data.preferences.UserPreferences
import com.example.ui.components.DotMatrixHeading
import com.example.ui.components.DottedEmptyState
import com.example.ui.components.DottedFolderIcon
import com.example.ui.components.DottedTagIcon
import com.example.ui.components.EmptyStateType
import com.example.ui.components.NothingCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors

enum class FolderSortMode(val label: String) {
    CUSTOM("Custom Order"),
    NAME_ASC("Name A–Z"),
    COUNT_DESC("Most Notes")
}

private val FolderIcons = listOf(
    "FOLDER" to Icons.Outlined.Folder,
    "PERSONAL" to Icons.Outlined.Person,
    "WORK" to Icons.Outlined.WorkOutline,
    "IDEAS" to Icons.Outlined.Lightbulb,
    "STUDY" to Icons.Outlined.School,
    "TRAVEL" to Icons.Outlined.Flight,
    "ARCHIVE" to Icons.Outlined.Inventory2
)

@Composable
fun FoldersScreen(
    folders: List<FolderWithCount>,
    allNotes: List<NoteWithDetails>,
    preferences: UserPreferences,
    unlockedFolderIds: Set<Long>,
    unlockedNoteIds: Set<Long>,
    onCreateFolder: (name: String, iconName: String, parentId: Long?, isPinned: Boolean, isLocked: Boolean) -> Unit,
    onUpdateFolder: (FolderEntity) -> Unit,
    onDeleteFolder: (FolderEntity) -> Unit,
    onReorderFolders: (List<FolderEntity>, Int, Int) -> Unit,
    onUnlockFolder: (Long) -> Unit,
    onOpenNote: (Long) -> Unit,
    onCreateNoteInFolder: (Long) -> Unit,
    onExportFolder: (FolderEntity, List<NoteWithDetails>) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onSetupPin: (String, Boolean) -> Unit,
    onToggleChecklistItem: (Long, Boolean) -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var currentParentId by remember { mutableStateOf<Long?>(null) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(FolderSortMode.CUSTOM) }
    var overflowExpanded by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var deletingFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var pendingUnlockFolder by remember { mutableStateOf<FolderEntity?>(null) }
    var pendingPinSetupForFolder by remember { mutableStateOf<FolderEntity?>(null) }

    val currentFolder = remember(folders, currentParentId) {
        currentParentId?.let { id -> folders.firstOrNull { it.folder.id == id }?.folder }
    }

    val childFolders = remember(folders, currentParentId, searchQuery, sortMode) {
        val q = searchQuery.trim().lowercase()
        val filtered = folders.filter {
            val matchesParent = if (q.isNotBlank()) true else it.folder.parentFolderId == currentParentId
            val matchesQuery = q.isBlank() || it.folder.name.lowercase().contains(q)
            matchesParent && matchesQuery
        }
        when (sortMode) {
            FolderSortMode.CUSTOM -> filtered.sortedWith(compareByDescending<FolderWithCount> { it.folder.isPinned }.thenBy { it.folder.sortOrder })
            FolderSortMode.NAME_ASC -> filtered.sortedWith(compareByDescending<FolderWithCount> { it.folder.isPinned }.thenBy { it.folder.name.lowercase() })
            FolderSortMode.COUNT_DESC -> filtered.sortedByDescending { it.noteCount }
        }
    }

    val folderNotes = remember(allNotes, currentParentId) {
        if (currentParentId == null) emptyList()
        else allNotes.filter { !it.note.isArchived && it.note.folderId == currentParentId }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    if (currentFolder != null) {
                        IconButton(onClick = { currentParentId = currentFolder.parentFolderId }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Up folder", tint = colors.textPrimary)
                        }
                        DotMatrixHeading(text = currentFolder.name.uppercase(), fontSize = 26.sp)
                    } else {
                        DotMatrixHeading(text = "FOLDERS", fontSize = 32.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { searchVisible = !searchVisible; if (!searchVisible) searchQuery = "" },
                        modifier = Modifier.testTag("folders_search_btn")
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search folders", tint = colors.textPrimary)
                    }
                    Box {
                        IconButton(onClick = { overflowExpanded = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Folder options", tint = colors.textPrimary)
                        }
                        DropdownMenu(expanded = overflowExpanded, onDismissRequest = { overflowExpanded = false }) {
                            FolderSortMode.entries.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("${if (sortMode == m) "• " else "  "}Sort: ${m.label}") },
                                    onClick = { overflowExpanded = false; sortMode = m }
                                )
                            }
                            if (currentFolder != null) {
                                DropdownMenuItem(
                                    text = { Text("Export Folder") },
                                    leadingIcon = { Icon(Icons.Outlined.FileDownload, null) },
                                    onClick = {
                                        overflowExpanded = false
                                        onExportFolder(currentFolder, folderNotes)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search folders...") },
                    singleLine = true,
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }

            if (childFolders.isEmpty() && folderNotes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DottedEmptyState(
                        type = EmptyStateType.FOLDERS,
                        title = if (currentFolder != null) "EMPTY FOLDER" else "NO FOLDERS YET",
                        subtitle = if (currentFolder != null) "Add notes or nested subfolders here." else "Organize notes into private, pinnable, or nested folders.",
                        actionLabel = if (currentFolder != null) "NEW NOTE HERE" else "CREATE FOLDER",
                        onAction = {
                            if (currentFolder != null) onCreateNoteInFolder(currentFolder.id)
                            else showCreateDialog = true
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(childFolders, key = { _, item -> "folder_${item.folder.id}" }) { idx, item ->
                        FolderRowCard(
                            item = item,
                            canMoveUp = sortMode == FolderSortMode.CUSTOM && idx > 0,
                            canMoveDown = sortMode == FolderSortMode.CUSTOM && idx < childFolders.lastIndex,
                            onClick = {
                                if (item.folder.isLocked && !unlockedFolderIds.contains(item.folder.id)) {
                                    pendingUnlockFolder = item.folder
                                } else {
                                    currentParentId = item.folder.id
                                }
                            },
                            onMoveUp = { onReorderFolders(childFolders.map { it.folder }, idx, idx - 1) },
                            onMoveDown = { onReorderFolders(childFolders.map { it.folder }, idx, idx + 1) },
                            onEdit = { editingFolder = item.folder },
                            onTogglePin = { onUpdateFolder(item.folder.copy(isPinned = !item.folder.isPinned)) },
                            onToggleLock = {
                                if (!item.folder.isLocked && !preferences.hasPinConfigured) {
                                    pendingPinSetupForFolder = item.folder
                                } else {
                                    onUpdateFolder(item.folder.copy(isLocked = !item.folder.isLocked))
                                }
                            },
                            onExport = {
                                val notesIn = allNotes.filter { it.note.folderId == item.folder.id && !it.note.isArchived }
                                onExportFolder(item.folder, notesIn)
                            },
                            onDelete = { deletingFolder = item.folder }
                        )
                    }

                    if (folderNotes.isNotEmpty()) {
                        item {
                            Text(
                                text = "NOTES IN ${currentFolder?.name?.uppercase().orEmpty()}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                letterSpacing = 1.4.sp,
                                color = colors.textMuted,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(folderNotes, key = { "fn_${it.note.id}" }) { n ->
                            NotePreviewCard(
                                noteDetails = n,
                                folderName = null,
                                isSelected = false,
                                isUnlocked = unlockedNoteIds.contains(n.note.id),
                                preferences = preferences,
                                onClick = { onOpenNote(n.note.id) },
                                onLongClick = {},
                                onToggleChecklistItem = onToggleChecklistItem
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            shape = CircleShape,
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .size(58.dp)
                .testTag("folders_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Create folder", modifier = Modifier.size(28.dp))
        }
    }

    if (showCreateDialog) {
        FolderEditorDialog(
            initial = null,
            onDismiss = { showCreateDialog = false },
            onSave = { name, iconName, pinned, locked ->
                if (locked && !preferences.hasPinConfigured) {
                    onCreateFolder(name, iconName, currentParentId, pinned, false)
                } else {
                    onCreateFolder(name, iconName, currentParentId, pinned, locked)
                }
                showCreateDialog = false
            }
        )
    }

    if (editingFolder != null) {
        val f = editingFolder!!
        FolderEditorDialog(
            initial = f,
            onDismiss = { editingFolder = null },
            onSave = { name, iconName, pinned, locked ->
                onUpdateFolder(f.copy(name = name, iconName = iconName, isPinned = pinned, isLocked = locked))
                editingFolder = null
            }
        )
    }

    if (deletingFolder != null) {
        val f = deletingFolder!!
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            title = { Text("DELETE FOLDER", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = { Text("Delete \"${f.name}\"? Notes inside will stay safe in All Notes.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteFolder(f); deletingFolder = null },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("DELETE") }
            },
            dismissButton = { TextButton(onClick = { deletingFolder = null }) { Text("CANCEL") } }
        )
    }

    if (pendingUnlockFolder != null) {
        val f = pendingUnlockFolder!!
        PinVerifyDialog(
            title = "UNLOCK ${f.name.uppercase()}",
            biometricEnabled = preferences.biometricEnabled,
            onVerifyPin = onVerifyPin,
            onDismiss = { pendingUnlockFolder = null },
            onSuccess = {
                onUnlockFolder(f.id)
                currentParentId = f.id
                pendingUnlockFolder = null
            }
        )
    }

    if (pendingPinSetupForFolder != null) {
        val f = pendingPinSetupForFolder!!
        PinSetupDialog(
            onDismiss = { pendingPinSetupForFolder = null },
            onPinSet = { pin ->
                onSetupPin(pin, preferences.appLockEnabled)
                onUpdateFolder(f.copy(isLocked = true))
                pendingPinSetupForFolder = null
            }
        )
    }
}

@Composable
private fun FolderRowCard(
    item: FolderWithCount,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleLock: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var menuOpen by remember { mutableStateOf(false) }

    NothingCard(
        onClick = onClick,
        onLongClick = { menuOpen = true },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("folder_card_${item.folder.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (item.folder.iconName == "FOLDER") {
                    DottedFolderIcon(tint = colors.textPrimary, size = 28.dp)
                } else {
                    val customIcon = FolderIcons.firstOrNull { it.first == item.folder.iconName }?.second ?: Icons.Outlined.Folder
                    Icon(customIcon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = item.folder.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        if (item.folder.isPinned) {
                            Icon(Icons.Outlined.PushPin, contentDescription = "Pinned", tint = colors.accent, modifier = Modifier.size(13.dp))
                        }
                        if (item.folder.isLocked) {
                            Icon(Icons.Outlined.Lock, contentDescription = "Locked", tint = colors.accent, modifier = Modifier.size(13.dp))
                        }
                    }
                    Text(
                        text = "${item.noteCount} ${if (item.noteCount == 1) "note" else "notes"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Folder actions", tint = colors.textMuted, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Rename / Icon") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                            onClick = { menuOpen = false; onEdit() }
                        )
                        DropdownMenuItem(
                            text = { Text(if (item.folder.isPinned) "Unpin" else "Pin Folder") },
                            leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                            onClick = { menuOpen = false; onTogglePin() }
                        )
                        DropdownMenuItem(
                            text = { Text(if (item.folder.isLocked) "Unlock Folder" else "Lock Folder") },
                            leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                            onClick = { menuOpen = false; onToggleLock() }
                        )
                        if (canMoveUp) {
                            DropdownMenuItem(
                                text = { Text("Move Up") },
                                leadingIcon = { Icon(Icons.Outlined.ArrowUpward, null) },
                                onClick = { menuOpen = false; onMoveUp() }
                            )
                        }
                        if (canMoveDown) {
                            DropdownMenuItem(
                                text = { Text("Move Down") },
                                leadingIcon = { Icon(Icons.Outlined.ArrowDownward, null) },
                                onClick = { menuOpen = false; onMoveDown() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Export Folder") },
                            leadingIcon = { Icon(Icons.Outlined.FileDownload, null) },
                            onClick = { menuOpen = false; onExport() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Folder") },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = colors.accent) },
                            onClick = { menuOpen = false; onDelete() }
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "Open folder",
                    tint = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun FolderEditorDialog(
    initial: FolderEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, iconName: String, isPinned: Boolean, isLocked: Boolean) -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var iconName by remember { mutableStateOf(initial?.iconName ?: "FOLDER") }
    var isPinned by remember { mutableStateOf(initial?.isPinned ?: false) }
    var isLocked by remember { mutableStateOf(initial?.isLocked ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) "NEW FOLDER" else "EDIT FOLDER",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 14.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("ICON", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = colors.textMuted)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FolderIcons.forEach { (key, vec) ->
                        val active = iconName == key
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) colors.accent else colors.cardSurface)
                                .border(1.dp, if (active) colors.accent else colors.border, RoundedCornerShape(10.dp))
                                .clickable { iconName = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(vec, contentDescription = key, tint = if (active) colors.onAccent else colors.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pin folder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lock folder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isLocked, onCheckedChange = { isLocked = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name.trim(), iconName, isPinned, isLocked) },
                enabled = name.isNotBlank()
            ) { Text("SAVE") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } }
    )
}

// ---- TAGS SCREEN (Reference Screen 4) ----

enum class TagSortMode(val label: String) {
    USAGE_DESC("Most Used"),
    NAME_ASC("Name A–Z")
}

@Composable
fun TagsScreen(
    tags: List<TagWithCount>,
    allNotes: List<NoteWithDetails>,
    preferences: UserPreferences,
    unlockedNoteIds: Set<Long>,
    onBack: () -> Unit,
    onCreateTag: (String) -> Unit,
    onRenameTag: (TagEntity, String) -> Unit,
    onDeleteTag: (Long) -> Unit,
    onMergeTags: (TagEntity, TagEntity) -> Unit,
    onOpenNote: (Long) -> Unit,
    onToggleChecklistItem: (Long, Boolean) -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var searchVisible by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(TagSortMode.USAGE_DESC) }
    var overflowOpen by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renamingTag by remember { mutableStateOf<TagEntity?>(null) }
    var mergingTag by remember { mutableStateOf<TagEntity?>(null) }
    val selectedFilterTagIds = remember { mutableStateListOf<Long>() }

    val filteredTags = remember(tags, query, sortMode) {
        val q = query.trim().removePrefix("#").lowercase()
        val list = tags.filter { q.isBlank() || it.tag.name.lowercase().contains(q) }
        when (sortMode) {
            TagSortMode.USAGE_DESC -> list.sortedByDescending { it.noteCount }
            TagSortMode.NAME_ASC -> list.sortedBy { it.tag.name.lowercase() }
        }
    }

    val matchingNotes = remember(allNotes, selectedFilterTagIds.toList()) {
        if (selectedFilterTagIds.isEmpty()) emptyList()
        else allNotes.filter { note ->
            !note.note.isArchived && selectedFilterTagIds.all { reqId ->
                note.tags.any { it.id == reqId }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar matching Reference Screen 4
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        if (selectedFilterTagIds.isNotEmpty()) selectedFilterTagIds.clear()
                        else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                    }
                    Spacer(Modifier.width(4.dp))
                    DotMatrixHeading(text = "TAGS", fontSize = 30.sp)
                }

                Box {
                    IconButton(onClick = { overflowOpen = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Tag options", tint = colors.textPrimary)
                    }
                    DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Create Tag") },
                            leadingIcon = { Icon(Icons.Outlined.Add, null) },
                            onClick = { overflowOpen = false; showCreateDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text(if (searchVisible) "Hide Search" else "Search Tags") },
                            leadingIcon = { Icon(Icons.Outlined.Search, null) },
                            onClick = { overflowOpen = false; searchVisible = !searchVisible }
                        )
                        TagSortMode.entries.forEach { m ->
                            DropdownMenuItem(
                                text = { Text("${if (sortMode == m) "• " else "  "}Sort: ${m.label}") },
                                onClick = { overflowOpen = false; sortMode = m }
                            )
                        }
                    }
                }
            }

            if (searchVisible) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter tags...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                )
            }

            if (selectedFilterTagIds.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ACTIVE:", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = colors.textMuted)
                    tags.filter { selectedFilterTagIds.contains(it.tag.id) }.forEach { t ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.accent)
                                .clickable { selectedFilterTagIds.remove(t.tag.id) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("#${t.tag.name} ×", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = colors.onAccent)
                        }
                    }
                }
            }

            if (filteredTags.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DottedEmptyState(
                        type = EmptyStateType.TAGS,
                        title = "NO TAGS YET",
                        subtitle = "Tag notes to cross-reference projects, topics, and ideas.",
                        actionLabel = "CREATE TAG",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredTags, key = { "tag_${it.tag.id}" }) { item ->
                        val active = selectedFilterTagIds.contains(item.tag.id)
                        var itemMenu by remember { mutableStateOf(false) }

                        NothingCard(
                            isSelected = active,
                            onClick = {
                                if (active) selectedFilterTagIds.remove(item.tag.id)
                                else selectedFilterTagIds.add(item.tag.id)
                            },
                            onLongClick = { itemMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    DottedTagIcon(
                                        tint = if (active) colors.accent else colors.textPrimary,
                                        size = 20.dp
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Text(
                                        text = "#${item.tag.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (active) colors.accent else colors.textPrimary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.noteCount.toString(),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 13.sp,
                                        color = colors.textSecondary
                                    )
                                    Box {
                                        IconButton(onClick = { itemMenu = true }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Outlined.MoreVert, contentDescription = "Tag options", tint = colors.textMuted, modifier = Modifier.size(16.dp))
                                        }
                                        DropdownMenu(expanded = itemMenu, onDismissRequest = { itemMenu = false }) {
                                            DropdownMenuItem(
                                                text = { Text("Rename") },
                                                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                                onClick = { itemMenu = false; renamingTag = item.tag }
                                            )
                                            if (tags.size > 1) {
                                                DropdownMenuItem(
                                                    text = { Text("Merge into another tag") },
                                                    leadingIcon = { Icon(Icons.Outlined.Merge, null) },
                                                    onClick = { itemMenu = false; mergingTag = item.tag }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Delete") },
                                                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = colors.accent) },
                                                onClick = { itemMenu = false; onDeleteTag(item.tag.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (selectedFilterTagIds.isNotEmpty()) {
                        item {
                            Text(
                                text = "MATCHING NOTES (${matchingNotes.size})",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                letterSpacing = 1.4.sp,
                                color = colors.textMuted,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(matchingNotes, key = { "tm_${it.note.id}" }) { n ->
                            NotePreviewCard(
                                noteDetails = n,
                                folderName = null,
                                isSelected = false,
                                isUnlocked = unlockedNoteIds.contains(n.note.id),
                                preferences = preferences,
                                onClick = { onOpenNote(n.note.id) },
                                onLongClick = {},
                                onToggleChecklistItem = onToggleChecklistItem
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            shape = CircleShape,
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .size(58.dp)
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Create tag", modifier = Modifier.size(28.dp))
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("CREATE TAG", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    prefix = { Text("#") },
                    label = { Text("Tag name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) onCreateTag(name)
                    showCreateDialog = false
                }) { Text("CREATE") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("CANCEL") } }
        )
    }

    if (renamingTag != null) {
        val tag = renamingTag!!
        var newName by remember { mutableStateOf(tag.name) }
        AlertDialog(
            onDismissRequest = { renamingTag = null },
            title = { Text("RENAME TAG", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    prefix = { Text("#") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) onRenameTag(tag, newName)
                    renamingTag = null
                }) { Text("SAVE") }
            },
            dismissButton = { TextButton(onClick = { renamingTag = null }) { Text("CANCEL") } }
        )
    }

    if (mergingTag != null) {
        val source = mergingTag!!
        AlertDialog(
            onDismissRequest = { mergingTag = null },
            title = { Text("MERGE #${source.name} INTO", fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp) },
            text = {
                Column {
                    tags.filter { it.tag.id != source.id }.forEach { target ->
                        TextButton(onClick = {
                            onMergeTags(source, target.tag)
                            mergingTag = null
                        }) {
                            Text("#${target.tag.name} (${target.noteCount} notes)")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { mergingTag = null }) { Text("CANCEL") } }
        )
    }
}
