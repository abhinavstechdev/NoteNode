package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.data.local.AttachmentType
import com.example.data.local.FolderWithCount
import com.example.data.local.NoteType
import com.example.data.local.NoteWithDetails
import com.example.data.preferences.FabTapAction
import com.example.data.preferences.NotesLayoutMode
import com.example.data.preferences.NotesSortOrder
import com.example.data.preferences.UserPreferences
import com.example.ui.HomeFilter
import com.example.ui.components.DotMatrixHeading
import com.example.ui.components.DottedEmptyState
import com.example.ui.components.EmptyStateType
import com.example.ui.components.MonochromeWaveform
import com.example.ui.components.NothingCard
import com.example.ui.components.NothingCheckbox
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors
import com.example.util.DateTimeUtils
import java.io.File

@Composable
fun NotesHomeScreen(
    notes: List<NoteWithDetails>,
    archivedNotes: List<NoteWithDetails>,
    folders: List<FolderWithCount>,
    preferences: UserPreferences,
    activeFilter: HomeFilter,
    selectedIds: Set<Long>,
    unlockedNoteIds: Set<Long>,
    isWideScreen: Boolean,
    onFilterSelected: (HomeFilter) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenNote: (Long) -> Unit,
    onToggleSelectNote: (Long) -> Unit,
    onClearSelection: () -> Unit,
    onCreateQuickNote: (NoteType) -> Unit,
    onQuickAttachDocument: () -> Unit,
    onToggleLayout: () -> Unit,
    onSortChange: (NotesSortOrder) -> Unit,
    onBatchPin: (Boolean) -> Unit,
    onBatchArchive: (Boolean) -> Unit,
    onBatchDelete: () -> Unit,
    onBatchMoveToFolder: (Long?) -> Unit,
    onBatchAddTag: (String) -> Unit,
    onBatchDuplicate: () -> Unit,
    onBatchLock: (Boolean) -> Unit,
    onBatchShare: (List<NoteWithDetails>) -> Unit,
    onBatchExport: (List<NoteWithDetails>) -> Unit,
    onToggleChecklistItem: (Long, Boolean) -> Unit,
    onLockAppNow: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    val haptics = LocalHapticFeedback.current
    val folderNames = remember(folders) { folders.associate { it.folder.id to it.folder.name } }
    var overflowExpanded by remember { mutableStateOf(false) }
    var fabMenuOpen by remember { mutableStateOf(false) }
    var showMoveFolderDialog by remember { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }

    val baseList = remember(notes, archivedNotes, activeFilter) {
        when (activeFilter) {
            HomeFilter.ALL -> notes.filter { !it.note.isArchived }
            HomeFilter.PINNED -> notes.filter { !it.note.isArchived && it.note.isPinned }
            HomeFilter.TAGS -> notes.filter { !it.note.isArchived && it.tags.isNotEmpty() }
            HomeFilter.ARCHIVE -> archivedNotes
            HomeFilter.CHECKLISTS -> notes.filter {
                !it.note.isArchived && (it.note.noteType == NoteType.CHECKLIST.name || it.checklistItems.isNotEmpty())
            }
            HomeFilter.LOCKED -> notes.filter { !it.note.isArchived && it.note.isLocked }
            HomeFilter.REMINDERS -> notes.filter {
                !it.note.isArchived && it.reminders.any { r -> !r.isCompleted }
            }
        }
    }

    val sortedNotes = remember(baseList, preferences.defaultSortOrder) {
        when (preferences.defaultSortOrder) {
            NotesSortOrder.MODIFIED_DESC -> baseList.sortedByDescending { it.note.updatedAt }
            NotesSortOrder.CREATED_DESC -> baseList.sortedByDescending { it.note.createdAt }
            NotesSortOrder.TITLE_ASC -> baseList.sortedBy {
                if (it.note.isLocked) "zzzz" else it.note.title.lowercase()
            }
        }
    }

    val showPinnedSplit = activeFilter == HomeFilter.ALL && sortedNotes.any { it.note.isPinned }
    val pinnedNotes = remember(sortedNotes, showPinnedSplit) {
        if (showPinnedSplit) sortedNotes.filter { it.note.isPinned } else emptyList()
    }
    val otherNotes = remember(sortedNotes, showPinnedSplit) {
        if (showPinnedSplit) sortedNotes.filter { !it.note.isPinned } else sortedNotes
    }

    val columns = when {
        preferences.layoutMode == NotesLayoutMode.LIST -> 1
        isWideScreen -> 3
        else -> 2
    }

    val selectedNotes = remember(selectedIds, notes, archivedNotes) {
        (notes + archivedNotes).filter { selectedIds.contains(it.note.id) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar or multi-select contextual bar
            if (selectedIds.isNotEmpty()) {
                SelectionActionBar(
                    selectedCount = selectedIds.size,
                    isArchivedView = activeFilter == HomeFilter.ARCHIVE,
                    anyUnpinned = selectedNotes.any { !it.note.isPinned },
                    anyUnlocked = selectedNotes.any { !it.note.isLocked },
                    onClear = onClearSelection,
                    onPin = { onBatchPin(selectedNotes.any { !it.note.isPinned }) },
                    onMoveFolder = { showMoveFolderDialog = true },
                    onAddTag = { showAddTagDialog = true },
                    onArchive = { onBatchArchive(activeFilter != HomeFilter.ARCHIVE) },
                    onLock = { onBatchLock(selectedNotes.any { !it.note.isLocked }) },
                    onDuplicate = onBatchDuplicate,
                    onShare = { onBatchShare(selectedNotes) },
                    onExport = { onBatchExport(selectedNotes) },
                    onDelete = onBatchDelete
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 12.dp, bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DotMatrixHeading(text = "NOTES", fontSize = 32.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenSearch,
                                modifier = Modifier.testTag("home_search_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Search notes",
                                    tint = colors.textPrimary
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { overflowExpanded = true },
                                    modifier = Modifier.testTag("home_overflow_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.MoreVert,
                                        contentDescription = "More options",
                                        tint = colors.textPrimary
                                    )
                                }
                                DropdownMenu(
                                    expanded = overflowExpanded,
                                    onDismissRequest = { overflowExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (preferences.layoutMode == NotesLayoutMode.GRID) "Switch to List View"
                                                else "Switch to Masonry Grid"
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (preferences.layoutMode == NotesLayoutMode.GRID) Icons.Outlined.ViewAgenda
                                                else Icons.Outlined.GridView,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            overflowExpanded = false
                                            onToggleLayout()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Manage Tags") },
                                        leadingIcon = { Icon(Icons.Outlined.Label, null) },
                                        onClick = {
                                            overflowExpanded = false
                                            onOpenTags()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Archive") },
                                        leadingIcon = { Icon(Icons.Outlined.Archive, null) },
                                        onClick = {
                                            overflowExpanded = false
                                            onOpenArchive()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Trash") },
                                        leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                                        onClick = {
                                            overflowExpanded = false
                                            onOpenTrash()
                                        }
                                    )
                                    NotesSortOrder.entries.forEach { sort ->
                                        DropdownMenuItem(
                                            text = {
                                                val prefix = if (preferences.defaultSortOrder == sort) "• " else "  "
                                                Text("${prefix}Sort: ${sort.label}")
                                            },
                                            onClick = {
                                                overflowExpanded = false
                                                onSortChange(sort)
                                            }
                                        )
                                    }
                                    if (preferences.hasPinConfigured) {
                                        DropdownMenuItem(
                                            text = { Text("Lock App Now") },
                                            leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                                            onClick = {
                                                overflowExpanded = false
                                                onLockAppNow()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "CAPTURE  •  ORGANIZE  •  REMEMBER",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.6.sp,
                        color = colors.textSecondary
                    )
                }
            }

            // Horizontal filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeFilter.entries.forEach { filter ->
                    val selected = activeFilter == filter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) colors.accent else colors.background)
                            .border(
                                width = 1.dp,
                                color = if (selected) colors.accent else colors.border,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { onFilterSelected(filter) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("filter_${filter.name}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter.label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp,
                            color = if (selected) colors.onAccent else colors.textSecondary
                        )
                    }
                }
            }

            if (activeFilter == HomeFilter.TAGS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onOpenTags) {
                        Text(
                            text = "OPEN TAGS MANAGER →",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = colors.accent
                        )
                    }
                }
            }

            // Notes content
            if (sortedNotes.isEmpty()) {
                val (emptyType, title, subtitle, btnLabel) = when (activeFilter) {
                    HomeFilter.ARCHIVE -> Quad(EmptyStateType.ARCHIVE, "NO ARCHIVED NOTES", "Archived notes stay out of your main feed while remaining searchable.", null)
                    HomeFilter.LOCKED -> Quad(EmptyStateType.NOTES, "NO LOCKED NOTES", "Lock sensitive notes from the editor menu for AES-encrypted privacy.", null)
                    HomeFilter.REMINDERS -> Quad(EmptyStateType.REMINDERS, "NO SCHEDULED NOTES", "Attach a reminder inside any note to see it here.", null)
                    else -> Quad(EmptyStateType.NOTES, "BLANK CANVAS", "Capture a thought, checklist, voice memo, or sketch instantly.", "CREATE NOTE")
                }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DottedEmptyState(
                        type = emptyType,
                        title = title,
                        subtitle = subtitle,
                        actionLabel = btnLabel,
                        onAction = if (btnLabel != null) {
                            { onCreateQuickNote(preferences.defaultNoteType) }
                        } else null
                    )
                }
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 6.dp,
                        bottom = 96.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalItemSpacing = 12.dp
                ) {
                    if (pinnedNotes.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PushPin,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "PINNED",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.6.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        items(
                            items = pinnedNotes,
                            key = { "pinned_${it.note.id}" },
                            span = { StaggeredGridItemSpan.FullLine }
                        ) { note ->
                            NotePreviewCard(
                                noteDetails = note,
                                folderName = note.note.folderId?.let { folderNames[it] },
                                isSelected = selectedIds.contains(note.note.id),
                                isUnlocked = unlockedNoteIds.contains(note.note.id),
                                preferences = preferences,
                                onClick = {
                                    if (selectedIds.isNotEmpty()) onToggleSelectNote(note.note.id)
                                    else onOpenNote(note.note.id)
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleSelectNote(note.note.id)
                                },
                                onToggleChecklistItem = onToggleChecklistItem
                            )
                        }
                    }

                    if (otherNotes.isNotEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (pinnedNotes.isNotEmpty()) 10.dp else 4.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.GridView,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (activeFilter == HomeFilter.ALL) "OTHERS" else activeFilter.label,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        letterSpacing = 1.6.sp,
                                        color = colors.textSecondary
                                    )
                                }
                                IconButton(
                                    onClick = onToggleLayout,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (preferences.layoutMode == NotesLayoutMode.GRID) Icons.Outlined.ViewAgenda
                                        else Icons.Outlined.GridView,
                                        contentDescription = "Toggle layout",
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        items(
                            items = otherNotes,
                            key = { "note_${it.note.id}" }
                        ) { note ->
                            NotePreviewCard(
                                noteDetails = note,
                                folderName = note.note.folderId?.let { folderNames[it] },
                                isSelected = selectedIds.contains(note.note.id),
                                isUnlocked = unlockedNoteIds.contains(note.note.id),
                                preferences = preferences,
                                onClick = {
                                    if (selectedIds.isNotEmpty()) onToggleSelectNote(note.note.id)
                                    else onOpenNote(note.note.id)
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleSelectNote(note.note.id)
                                },
                                onToggleChecklistItem = onToggleChecklistItem
                            )
                        }
                    }
                }
            }
        }

        // Dim backdrop when FAB menu is open
        if (fabMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable { fabMenuOpen = false }
            )
        }

        // Floating Action Button + Expandable Quick Capture Menu
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(
                visible = fabMenuOpen,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickCaptureMenuItem("Text Note", Icons.Outlined.Add) {
                        fabMenuOpen = false
                        onCreateQuickNote(NoteType.TEXT)
                    }
                    QuickCaptureMenuItem("Checklist", Icons.Outlined.CheckBox) {
                        fabMenuOpen = false
                        onCreateQuickNote(NoteType.CHECKLIST)
                    }
                    QuickCaptureMenuItem("Voice Note", Icons.Outlined.Mic) {
                        fabMenuOpen = false
                        onCreateQuickNote(NoteType.VOICE)
                    }
                    QuickCaptureMenuItem("Image Note", Icons.Outlined.Image) {
                        fabMenuOpen = false
                        onCreateQuickNote(NoteType.IMAGE)
                    }
                    QuickCaptureMenuItem("Drawing", Icons.Outlined.Draw) {
                        fabMenuOpen = false
                        onCreateQuickNote(NoteType.DRAWING)
                    }
                    QuickCaptureMenuItem("Attach Document", Icons.Outlined.AttachFile) {
                        fabMenuOpen = false
                        onQuickAttachDocument()
                    }
                }
            }

            FloatingActionButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (preferences.fabTapAction == FabTapAction.BLANK_NOTE && !fabMenuOpen) {
                        onCreateQuickNote(preferences.defaultNoteType)
                    } else {
                        fabMenuOpen = !fabMenuOpen
                    }
                },
                shape = CircleShape,
                containerColor = colors.accent,
                contentColor = colors.onAccent,
                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
                modifier = Modifier
                    .size(58.dp)
                    .testTag("home_fab")
            ) {
                Icon(
                    imageVector = if (fabMenuOpen) Icons.Outlined.Close else Icons.Outlined.Add,
                    contentDescription = if (fabMenuOpen) "Close quick capture" else "Create note",
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }

    if (showMoveFolderDialog) {
        AlertDialog(
            onDismissRequest = { showMoveFolderDialog = false },
            title = { Text("MOVE TO FOLDER", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = {
                Column {
                    TextButton(onClick = {
                        showMoveFolderDialog = false
                        onBatchMoveToFolder(null)
                    }) {
                        Text("No Folder (Root)")
                    }
                    folders.forEach { f ->
                        TextButton(onClick = {
                            showMoveFolderDialog = false
                            onBatchMoveToFolder(f.folder.id)
                        }) {
                            Icon(Icons.Outlined.Folder, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(f.folder.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveFolderDialog = false }) { Text("CLOSE") }
            }
        )
    }

    if (showAddTagDialog) {
        var tagInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTagDialog = false },
            title = { Text("ADD TAG", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text("Tag name") },
                    prefix = { Text("#") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tagInput.isNotBlank()) {
                            onBatchAddTag(tagInput)
                        }
                        showAddTagDialog = false
                    }
                ) { Text("APPLY") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTagDialog = false }) { Text("CANCEL") }
            }
        )
    }
}

@Composable
private fun QuickCaptureMenuItem(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colors.cardSurface)
                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Text(
                text = label.uppercase(),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.5.sp,
                letterSpacing = 0.8.sp,
                color = colors.textPrimary
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            shape = CircleShape,
            containerColor = colors.elevatedSurface,
            contentColor = colors.textPrimary,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    isArchivedView: Boolean,
    anyUnpinned: Boolean,
    anyUnlocked: Boolean,
    onClear: () -> Unit,
    onPin: () -> Unit,
    onMoveFolder: () -> Unit,
    onAddTag: () -> Unit,
    onArchive: () -> Unit,
    onLock: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var moreExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.elevatedSurface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClear) {
                Icon(Icons.Outlined.Close, contentDescription = "Clear selection", tint = colors.textPrimary)
            }
            Text(
                text = "$selectedCount SELECTED",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                color = colors.textPrimary
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPin) {
                Icon(
                    Icons.Outlined.PushPin,
                    contentDescription = if (anyUnpinned) "Pin" else "Unpin",
                    tint = if (anyUnpinned) colors.textPrimary else colors.accent
                )
            }
            IconButton(onClick = onMoveFolder) {
                Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = "Move to folder", tint = colors.textPrimary)
            }
            IconButton(onClick = onAddTag) {
                Icon(Icons.Outlined.Label, contentDescription = "Add tag", tint = colors.textPrimary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = colors.accent)
            }
            Box {
                IconButton(onClick = { moreExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Batch actions", tint = colors.textPrimary)
                }
                DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(if (isArchivedView) "Unarchive" else "Archive") },
                        leadingIcon = { Icon(if (isArchivedView) Icons.Outlined.Unarchive else Icons.Outlined.Archive, null) },
                        onClick = { moreExpanded = false; onArchive() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (anyUnlocked) "Lock" else "Unlock") },
                        leadingIcon = { Icon(if (anyUnlocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen, null) },
                        onClick = { moreExpanded = false; onLock() }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        onClick = { moreExpanded = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Outlined.Share, null) },
                        onClick = { moreExpanded = false; onShare() }
                    )
                    DropdownMenuItem(
                        text = { Text("Export") },
                        leadingIcon = { Icon(Icons.Outlined.FileDownload, null) },
                        onClick = { moreExpanded = false; onExport() }
                    )
                }
            }
        }
    }
}

@Composable
fun NotePreviewCard(
    noteDetails: NoteWithDetails,
    folderName: String?,
    isSelected: Boolean,
    isUnlocked: Boolean,
    preferences: UserPreferences,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleChecklistItem: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNoteNodeColors.current
    val note = noteDetails.note
    val lockedHidden = note.isLocked && (preferences.hideLockedPreviews || !isUnlocked)
    val customBg = if (note.cardColorHex != 0L && colors.isDark) Color(note.cardColorHex) else null

    NothingCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("note_card_${note.id}"),
        isSelected = isSelected,
        customBackgroundColor = customBg,
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        // Header row: title + red pin / lock indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            val displayTitle = when {
                lockedHidden -> "Locked Note"
                note.title.isNotBlank() -> note.title
                else -> "Untitled"
            }
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (note.isPinned) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Pinned",
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
            } else if (note.isLocked) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Locked",
                    tint = colors.accent,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (lockedHidden) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.elevatedSurface)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "PROTECTED • TAP TO UNLOCK",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    color = colors.textMuted
                )
            }
        } else {
            // Image / Drawing thumbnail preview
            val previewVisual = noteDetails.attachments.firstOrNull {
                !it.isEncrypted && (it.type == AttachmentType.IMAGE.name || it.type == AttachmentType.DRAWING.name)
            }
            if (previewVisual != null) {
                val context = LocalContext.current
                val visualFile = File(previewVisual.filePath)
                if (visualFile.exists() && visualFile.length() > 0L) {
                    val isDrawing = previewVisual.type == AttachmentType.DRAWING.name
                    val req = remember(visualFile.absolutePath, visualFile.lastModified(), previewVisual.sizeBytes) {
                        val key = "${visualFile.absolutePath}_${visualFile.lastModified()}_${previewVisual.sizeBytes}"
                        ImageRequest.Builder(context)
                            .data(visualFile)
                            .memoryCacheKey(key)
                            .diskCacheKey(key)
                            .crossfade(false)
                            .build()
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(116.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDrawing) Color(0xFF151515) else colors.elevatedSurface)
                            .border(1.dp, colors.border.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(req),
                            contentDescription = previewVisual.displayName,
                            contentScale = if (isDrawing) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            // Checklist preview
            val sortedChecklist = noteDetails.checklistItems.sortedBy { it.position }
            if (sortedChecklist.isNotEmpty()) {
                val visibleItems = sortedChecklist.take(4)
                visibleItems.forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 2.5.dp)
                    ) {
                        NothingCheckbox(
                            checked = item.isChecked,
                            onCheckedChange = { onToggleChecklistItem(item.id, !item.isChecked) },
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = item.text.ifBlank { "Item" },
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (item.isChecked) colors.textMuted else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (sortedChecklist.size > 4) {
                    Text(
                        text = "+${sortedChecklist.size - 4} more items",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = colors.textMuted
                    )
                }
                val done = sortedChecklist.count { it.isChecked }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$done/${sortedChecklist.size} DONE",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.8.sp,
                    color = if (done == sortedChecklist.size) colors.accent else colors.textMuted
                )
            }

            // Body content preview
            if (note.content.isNotBlank()) {
                if (sortedChecklist.isNotEmpty()) Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = note.content.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = preferences.previewMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Audio attachment indicator
            val audioAtt = noteDetails.attachments.firstOrNull { it.type == AttachmentType.AUDIO.name }
            if (audioAtt != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.elevatedSurface)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Outlined.Mic, contentDescription = "Audio note", tint = colors.accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    MonochromeWaveform(
                        amplitudes = emptyList(),
                        progress = 0.35f,
                        modifier = Modifier.weight(1f).height(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = DateTimeUtils.formatDurationMs(audioAtt.durationMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        color = colors.textSecondary
                    )
                }
            }

            // Tags & Folder pills
            if (noteDetails.tags.isNotEmpty() || folderName != null || noteDetails.reminders.any { !it.isCompleted }) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    if (folderName != null) {
                        MetaMicroChip(text = folderName.uppercase(), icon = Icons.Outlined.Folder)
                    }
                    noteDetails.reminders.firstOrNull { !it.isCompleted }?.let { rem ->
                        MetaMicroChip(
                            text = DateTimeUtils.formatReminderDateTime(rem.triggerAtMillis).uppercase(),
                            icon = Icons.Outlined.NotificationsActive,
                            isAccent = true
                        )
                    }
                    noteDetails.tags.take(3).forEach { tag ->
                        MetaMicroChip(text = "#${tag.name}")
                    }
                }
            }

            val docCount = noteDetails.attachments.count { it.type == AttachmentType.DOCUMENT.name }
            if (docCount > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$docCount FILE${if (docCount > 1) "S" else ""}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        color = colors.textMuted
                    )
                }
            }
        }

        if (preferences.showTimestamps) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = DateTimeUtils.formatCardTimestamp(note.updatedAt),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = colors.textMuted
            )
        }
    }
}

@Composable
private fun MetaMicroChip(
    text: String,
    icon: ImageVector? = null,
    isAccent: Boolean = false
) {
    val colors = LocalNoteNodeColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, if (isAccent) colors.accent.copy(alpha = 0.6f) else colors.border, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isAccent) colors.accent else colors.textSecondary,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
        }
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            color = if (isAccent) colors.accent else colors.textSecondary,
            maxLines = 1
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
