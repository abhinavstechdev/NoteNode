package com.example.ui.editor

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.data.backup.ExportFormat
import com.example.data.local.AttachmentEntity
import com.example.data.local.AttachmentType
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.NoteType
import com.example.data.local.NoteWithDetails
import com.example.ui.NoteNodeViewModel
import com.example.ui.screens.DrawingCanvasScreen
import com.example.ui.screens.ImageViewerDialog
import com.example.ui.screens.PinSetupDialog
import com.example.ui.screens.PinVerifyDialog
import com.example.ui.screens.VoiceRecorderDialog
import com.example.ui.theme.DotMatrixFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors
import com.example.util.DateTimeUtils
import com.example.util.FileAttachmentHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class EditorUndoSnapshot(
    val title: String,
    val content: String,
    val checklist: List<EditableChecklistRow>
)

@Composable
fun NoteEditorScreen(
    noteId: Long,
    initialAction: String?,
    viewModel: NoteNodeViewModel,
    onBack: () -> Unit,
    onRequestExportUri: (ExportFormat, NoteWithDetails) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalNoteNodeColors.current

    val noteDetails by viewModel.repository.observeNote(noteId).collectAsStateWithLifecycle(initialValue = null)
    val versions by viewModel.repository.observeVersions(noteId).collectAsStateWithLifecycle(initialValue = emptyList())
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val allTags by viewModel.tags.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val unlockedNoteIds by viewModel.unlockedNoteIds.collectAsStateWithLifecycle()

    val currentNote = noteDetails
    if (currentNote == null) {
        Box(modifier = Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
            Text("LOADING...", fontFamily = JetBrainsMonoFontFamily, color = colors.textMuted)
        }
        return
    }

    // Lock Gate if note is locked and not yet unlocked in session
    val needsUnlock = currentNote.note.isLocked && !unlockedNoteIds.contains(noteId)
    if (needsUnlock) {
        PinVerifyDialog(
            title = "UNLOCK NOTE",
            biometricEnabled = preferences.biometricEnabled,
            onVerifyPin = { viewModel.verifyPin(it) },
            onDismiss = onBack,
            onSuccess = { viewModel.unlockNote(noteId) }
        )
        return
    }

    // Resolve initial plain state (decrypting if locked)
    var initialized by remember(noteId) { mutableStateOf(false) }
    var title by remember(noteId) { mutableStateOf("") }
    var contentField by remember(noteId) { mutableStateOf(TextFieldValue("")) }
    val checklist = remember(noteId) { mutableStateListOf<EditableChecklistRow>() }
    var isPinned by remember(noteId) { mutableStateOf(false) }
    var isMarkdownMode by remember(noteId) { mutableStateOf(false) }
    var textAlignment by remember(noteId) { mutableStateOf("START") }
    var cardColorHex by remember(noteId) { mutableLongStateOf(0L) }
    var folderId by remember(noteId) { mutableStateOf<Long?>(null) }
    var noteType by remember(noteId) { mutableStateOf(NoteType.TEXT) }
    var nextLocalKey by remember(noteId) { mutableLongStateOf(1L) }

    val undoStack = remember(noteId) { mutableStateListOf<EditorUndoSnapshot>() }
    val redoStack = remember(noteId) { mutableStateListOf<EditorUndoSnapshot>() }
    var isApplyingUndoRedo by remember { mutableStateOf(false) }

    LaunchedEffect(currentNote.note.id, currentNote.note.isLocked, unlockedNoteIds) {
        if (!initialized) {
            if (currentNote.note.isLocked) {
                val payload = viewModel.decryptLockedNote(currentNote)
                title = payload?.title.orEmpty()
                contentField = TextFieldValue(payload?.content.orEmpty())
                checklist.clear()
                payload?.checklistItems?.forEach { item ->
                    checklist.add(EditableChecklistRow(nextLocalKey++, item.text, item.isChecked, item.indentLevel))
                }
            } else {
                title = currentNote.note.title
                contentField = TextFieldValue(currentNote.note.content)
                checklist.clear()
                currentNote.checklistItems.sortedBy { it.position }.forEach { item ->
                    checklist.add(EditableChecklistRow(nextLocalKey++, item.text, item.isChecked, item.indentLevel))
                }
            }
            isPinned = currentNote.note.isPinned
            isMarkdownMode = currentNote.note.isMarkdownMode
            textAlignment = currentNote.note.textAlignment
            cardColorHex = currentNote.note.cardColorHex
            folderId = currentNote.note.folderId
            noteType = runCatching { NoteType.valueOf(currentNote.note.noteType) }.getOrDefault(NoteType.TEXT)
            initialized = true
        }
    }

    var showVoiceDialog by remember { mutableStateOf(false) }
    var showDrawingScreen by remember { mutableStateOf(false) }
    var showFormatBar by remember { mutableStateOf(false) }
    var showInsertMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var showVersionHistory by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showWordCountDialog by remember { mutableStateOf(false) }
    var showPinSetupBeforeLock by remember { mutableStateOf(false) }
    var isReadingMode by remember { mutableStateOf(false) }
    var isFullScreen by remember { mutableStateOf(false) }
    var viewingImageAttachment by remember { mutableStateOf<AttachmentEntity?>(null) }
    var editingDrawingAttachment by remember { mutableStateOf<AttachmentEntity?>(null) }
    var imageVersionBump by remember { mutableIntStateOf(0) }

    // Pending camera capture file
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val copied = FileAttachmentHelper.copyUriToAttachments(context, uri, "img", "jpg")
                if (copied != null) {
                    val (file, name, mime) = copied
                    val ocr = FileAttachmentHelper.extractTextFromImage(context, file)
                    viewModel.repository.addAttachment(
                        AttachmentEntity(
                            noteId = noteId,
                            type = AttachmentType.IMAGE.name,
                            filePath = file.absolutePath,
                            displayName = name,
                            mimeType = mime,
                            sizeBytes = file.length(),
                            extractedText = ocr
                        )
                    )
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val src = pendingCameraFile
        if (success && src != null && src.exists()) {
            scope.launch(Dispatchers.IO) {
                val dest = File(FileAttachmentHelper.getAttachmentsDir(context), "cam_${System.currentTimeMillis()}.jpg")
                src.copyTo(dest, overwrite = true)
                src.delete()
                val ocr = FileAttachmentHelper.extractTextFromImage(context, dest)
                viewModel.repository.addAttachment(
                    AttachmentEntity(
                        noteId = noteId,
                        type = AttachmentType.IMAGE.name,
                        filePath = dest.absolutePath,
                        displayName = "Camera_${System.currentTimeMillis()}.jpg",
                        mimeType = "image/jpeg",
                        sizeBytes = dest.length(),
                        extractedText = ocr
                    )
                )
            }
        } else {
            src?.delete()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (file, uri) = FileAttachmentHelper.createCameraCaptureFileAndUri(context)
            pendingCameraFile = file
            cameraLauncher.launch(uri)
        } else {
            viewModel.showMessage("Camera permission denied")
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val copied = FileAttachmentHelper.copyUriToAttachments(context, uri, "doc", "bin")
                if (copied != null) {
                    val (file, name, mime) = copied
                    viewModel.repository.addAttachment(
                        AttachmentEntity(
                            noteId = noteId,
                            type = AttachmentType.DOCUMENT.name,
                            filePath = file.absolutePath,
                            displayName = name,
                            mimeType = mime,
                            sizeBytes = file.length()
                        )
                    )
                }
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        showReminderDialog = true
    }

    // Handle quick capture action from FAB
    LaunchedEffect(initialAction, initialized) {
        if (initialized && initialAction != null) {
            when (initialAction) {
                "VOICE" -> showVoiceDialog = true
                "DRAWING" -> showDrawingScreen = true
                "IMAGE" -> photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
                "DOCUMENT" -> documentPickerLauncher.launch(arrayOf("*/*"))
            }
        }
    }

    fun pushUndoState() {
        if (isApplyingUndoRedo) return
        val snap = EditorUndoSnapshot(title, contentField.text, checklist.toList())
        if (undoStack.lastOrNull() != snap) {
            undoStack.add(snap)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
    }

    suspend fun persistNow(saveVersion: Boolean = false) {
        if (!initialized) return
        val entities = checklist.mapIndexed { idx, row ->
            ChecklistItemEntity(
                noteId = noteId,
                text = row.text,
                isChecked = row.isChecked,
                position = idx,
                indentLevel = row.indentLevel
            )
        }
        viewModel.repository.saveNoteContent(
            noteId = noteId,
            title = title,
            content = contentField.text,
            checklistItems = entities,
            isPinned = isPinned,
            isMarkdownMode = isMarkdownMode,
            textAlignment = textAlignment,
            cardColorHex = cardColorHex,
            folderId = folderId,
            noteType = if (checklist.isNotEmpty() && contentField.text.isBlank()) NoteType.CHECKLIST else noteType,
            saveVersionSnapshot = saveVersion
        )
    }

    // Automatic saving with debounce
    LaunchedEffect(
        initialized,
        title,
        contentField.text,
        checklist.toList(),
        isPinned,
        isMarkdownMode,
        textAlignment,
        cardColorHex,
        folderId
    ) {
        if (!initialized || !preferences.autoSaveEnabled) return@LaunchedEffect
        delay(450L)
        persistNow(saveVersion = false)
    }

    // Save snapshot on exit
    DisposableEffect(Unit) {
        onDispose {
            if (initialized) {
                val snapTitle = title
                val snapContent = contentField.text
                val snapChecklist = checklist.toList()
                val snapPinned = isPinned
                val snapMd = isMarkdownMode
                val snapAlign = textAlignment
                val snapColor = cardColorHex
                val snapFolder = folderId
                val snapType = if (snapChecklist.isNotEmpty() && snapContent.isBlank()) NoteType.CHECKLIST else noteType
                viewModel.viewModelScopeLaunchSave(
                    noteId = noteId,
                    title = snapTitle,
                    content = snapContent,
                    checklist = snapChecklist,
                    isPinned = snapPinned,
                    isMarkdownMode = snapMd,
                    textAlignment = snapAlign,
                    cardColorHex = snapColor,
                    folderId = snapFolder,
                    noteType = snapType
                )
            }
        }
    }

    BackHandler(enabled = !(showDrawingScreen || editingDrawingAttachment != null)) {
        when {
            viewingImageAttachment != null -> viewingImageAttachment = null
            isFullScreen -> isFullScreen = false
            else -> {
                scope.launch {
                    persistNow(saveVersion = true)
                    onBack()
                }
            }
        }
    }

    if (showDrawingScreen || editingDrawingAttachment != null) {
        val targetAtt = editingDrawingAttachment
        val initialDrawingJson = remember(targetAtt?.id, targetAtt?.drawingDataJson, targetAtt?.isEncrypted) {
            targetAtt?.let { viewModel.repository.getDecryptedDrawingJson(it) }.orEmpty()
        }
        DrawingCanvasScreen(
            noteId = noteId,
            existingAttachmentId = targetAtt?.id,
            initialDrawingJson = initialDrawingJson,
            onBack = {
                showDrawingScreen = false
                editingDrawingAttachment = null
            },
            onSaveDrawing = { renderedFile, drawingJson ->
                runCatching {
                    withContext(Dispatchers.IO) {
                        if (targetAtt != null) {
                            viewModel.repository.updateDrawingAttachment(
                                existing = targetAtt,
                                renderedPlainFile = renderedFile,
                                drawingDataJson = drawingJson
                            )
                        } else {
                            viewModel.repository.addAttachment(
                                AttachmentEntity(
                                    noteId = noteId,
                                    type = AttachmentType.DRAWING.name,
                                    filePath = renderedFile.absolutePath,
                                    displayName = "Sketch_${System.currentTimeMillis()}.png",
                                    mimeType = "image/png",
                                    sizeBytes = renderedFile.length(),
                                    drawingDataJson = drawingJson
                                )
                            )
                        }
                    }
                    imageVersionBump++
                    showDrawingScreen = false
                    editingDrawingAttachment = null
                }
            }
        )
        return
    }

    val editorBackground = if (cardColorHex != 0L && colors.isDark) Color(cardColorHex) else colors.background
    val folderName = remember(folderId, folders) {
        folders.firstOrNull { it.folder.id == folderId }?.folder?.name
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(editorBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top Bar
        if (!isFullScreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        scope.launch {
                            persistNow(saveVersion = true)
                            onBack()
                        }
                    },
                    modifier = Modifier.testTag("editor_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                isApplyingUndoRedo = true
                                redoStack.add(EditorUndoSnapshot(title, contentField.text, checklist.toList()))
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                title = prev.title
                                contentField = TextFieldValue(prev.content, TextRange(prev.content.length))
                                checklist.clear()
                                checklist.addAll(prev.checklist)
                                isApplyingUndoRedo = false
                            }
                        },
                        enabled = undoStack.isNotEmpty()
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = "Undo",
                            tint = if (undoStack.isNotEmpty()) colors.textPrimary else colors.textMuted
                        )
                    }
                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                isApplyingUndoRedo = true
                                undoStack.add(EditorUndoSnapshot(title, contentField.text, checklist.toList()))
                                val next = redoStack.removeAt(redoStack.lastIndex)
                                title = next.title
                                contentField = TextFieldValue(next.content, TextRange(next.content.length))
                                checklist.clear()
                                checklist.addAll(next.checklist)
                                isApplyingUndoRedo = false
                            }
                        },
                        enabled = redoStack.isNotEmpty()
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Redo,
                            contentDescription = "Redo",
                            tint = if (redoStack.isNotEmpty()) colors.textPrimary else colors.textMuted
                        )
                    }
                    IconButton(
                        onClick = { isPinned = !isPinned },
                        modifier = Modifier.testTag("editor_pin_btn")
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) "Unpin" else "Pin",
                            tint = if (isPinned) colors.accent else colors.textPrimary
                        )
                    }
                    IconButton(
                        onClick = { showAppearanceDialog = true },
                        modifier = Modifier.testTag("editor_appearance_btn")
                    ) {
                        Icon(Icons.Outlined.Palette, contentDescription = "Appearance", tint = colors.textPrimary)
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("editor_overflow_btn")
                        ) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Note options", tint = colors.textPrimary)
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isReadingMode) "Exit Reading Mode" else "Reading Mode") },
                                leadingIcon = { Icon(Icons.Outlined.Visibility, null) },
                                onClick = { showOverflowMenu = false; isReadingMode = !isReadingMode }
                            )
                            DropdownMenuItem(
                                text = { Text("Full-Screen Writing") },
                                leadingIcon = { Icon(Icons.Outlined.CloseFullscreen, null) },
                                onClick = { showOverflowMenu = false; isFullScreen = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Word & Character Count") },
                                leadingIcon = { Icon(Icons.Outlined.FindInPage, null) },
                                onClick = { showOverflowMenu = false; showWordCountDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Find & Replace") },
                                leadingIcon = { Icon(Icons.Outlined.FindInPage, null) },
                                onClick = { showOverflowMenu = false; showFindReplace = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Version History") },
                                leadingIcon = { Icon(Icons.Outlined.History, null) },
                                onClick = { showOverflowMenu = false; showVersionHistory = true }
                            )
                            if (checklist.isEmpty() && contentField.text.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Convert Text to Checklist") },
                                    leadingIcon = { Icon(Icons.Outlined.CheckBox, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        pushUndoState()
                                        contentField.text.lines().filter { it.isNotBlank() }.forEach { line ->
                                            checklist.add(EditableChecklistRow(nextLocalKey++, line.trim(), false, 0))
                                        }
                                        contentField = TextFieldValue("")
                                    }
                                )
                            } else if (checklist.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Convert Checklist to Text") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.FormatListBulleted, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        pushUndoState()
                                        val converted = checklist.joinToString("\n") { "• ${it.text}" }
                                        val merged = if (contentField.text.isBlank()) converted else "${contentField.text}\n$converted"
                                        contentField = TextFieldValue(merged)
                                        checklist.clear()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Move to Folder") },
                                leadingIcon = { Icon(Icons.Outlined.Folder, null) },
                                onClick = { showOverflowMenu = false; showFolderDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Manage Tags") },
                                leadingIcon = { Icon(Icons.Outlined.Label, null) },
                                onClick = { showOverflowMenu = false; showTagDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Add Reminder") },
                                leadingIcon = { Icon(Icons.Outlined.NotificationsActive, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        showReminderDialog = true
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (currentNote.note.isLocked) "Unlock Note" else "Lock Note") },
                                leadingIcon = { Icon(if (currentNote.note.isLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        persistNow()
                                        if (!currentNote.note.isLocked && !preferences.hasPinConfigured) {
                                            showPinSetupBeforeLock = true
                                        } else {
                                            viewModel.repository.setNoteLocked(noteId, !currentNote.note.isLocked)
                                            viewModel.showMessage(if (!currentNote.note.isLocked) "Note encrypted & locked" else "Note unlocked")
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Duplicate Note") },
                                leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        persistNow()
                                        viewModel.repository.duplicateNote(noteId)
                                        viewModel.showMessage("Note duplicated")
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Share") },
                                leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        persistNow()
                                        val latest = viewModel.repository.getNoteById(noteId) ?: currentNote
                                        val formatted = viewModel.backupExportManager.formatNoteAsText(latest)
                                        FileAttachmentHelper.shareText(context, title.ifBlank { "Note" }, formatted)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export") },
                                leadingIcon = { Icon(Icons.Outlined.FileDownload, null) },
                                onClick = { showOverflowMenu = false; showExportDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (currentNote.note.isArchived) "Unarchive" else "Archive") },
                                leadingIcon = { Icon(Icons.Outlined.Archive, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        persistNow()
                                        viewModel.repository.setArchived(listOf(noteId), !currentNote.note.isArchived)
                                        onBack()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Move to Trash") },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = colors.accent) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        persistNow()
                                        viewModel.repository.moveToTrash(listOf(noteId))
                                        onBack()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { isFullScreen = false }) {
                    Text("EXIT FULL-SCREEN", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = colors.accent)
                }
            }
        }

        // Scrollable Editor Body
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            // Editable Title in signature Dot-Matrix display font
            BasicTextField(
                value = title,
                onValueChange = {
                    pushUndoState()
                    title = it
                },
                readOnly = isReadingMode,
                textStyle = TextStyle(
                    fontFamily = DotMatrixFontFamily,
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    letterSpacing = 1.2.sp,
                    color = colors.textPrimary
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input"),
                decorationBox = { inner ->
                    if (title.isEmpty()) {
                        Text(
                            text = "Note Title",
                            fontFamily = DotMatrixFontFamily,
                            fontSize = 26.sp,
                            color = colors.textMuted
                        )
                    }
                    inner()
                }
            )

            Spacer(Modifier.height(6.dp))
            Text(
                text = DateTimeUtils.formatEditorTimestamp(currentNote.note.updatedAt),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = colors.textMuted,
                modifier = Modifier.clickable { showWordCountDialog = true }
            )

            // Folder / Tags / Reminder quick chips
            if (folderName != null || currentNote.tags.isNotEmpty() || currentNote.reminders.any { !it.isCompleted }) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (folderName != null) {
                        EditorMetaPill(text = folderName.uppercase(), icon = Icons.Outlined.Folder) {
                            showFolderDialog = true
                        }
                    }
                    currentNote.reminders.firstOrNull { !it.isCompleted }?.let { rem ->
                        EditorMetaPill(
                            text = DateTimeUtils.formatReminderDateTime(rem.triggerAtMillis).uppercase(),
                            icon = Icons.Outlined.NotificationsActive,
                            isAccent = true
                        ) { showReminderDialog = true }
                    }
                    currentNote.tags.forEach { tag ->
                        EditorMetaPill(text = "#${tag.name}") { showTagDialog = true }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Checklist Items
            if (checklist.isNotEmpty()) {
                val orderedIndices = remember(checklist.toList(), preferences.moveCheckedToBottom) {
                    if (!preferences.moveCheckedToBottom) checklist.indices.toList()
                    else checklist.indices.sortedBy { checklist[it].isChecked }
                }
                val doneCount = checklist.count { it.isChecked }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$doneCount/${checklist.size} COMPLETED",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        color = colors.textMuted
                    )
                    if (!isReadingMode) {
                        TextButton(onClick = {
                            pushUndoState()
                            checklist.add(EditableChecklistRow(nextLocalKey++, "", false, 0))
                        }) {
                            Text("+ ITEM", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = colors.accent)
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { if (checklist.isEmpty()) 0f else doneCount.toFloat() / checklist.size.toFloat() },
                    color = colors.accent,
                    trackColor = colors.border,
                    modifier = Modifier.fillMaxWidth().height(2.dp)
                )
                Spacer(Modifier.height(8.dp))

                orderedIndices.forEach { idx ->
                    val item = checklist[idx]
                    ChecklistRowItem(
                        item = item,
                        canMoveUp = !isReadingMode && idx > 0,
                        canMoveDown = !isReadingMode && idx < checklist.lastIndex,
                        onToggle = {
                            pushUndoState()
                            checklist[idx] = item.copy(isChecked = !item.isChecked)
                        },
                        onTextChange = { newText ->
                            if (!isReadingMode) {
                                pushUndoState()
                                checklist[idx] = item.copy(text = newText)
                            }
                        },
                        onIndentChange = { level ->
                            if (!isReadingMode) {
                                pushUndoState()
                                checklist[idx] = item.copy(indentLevel = level)
                            }
                        },
                        onMoveUp = {
                            pushUndoState()
                            val prev = checklist[idx - 1]
                            checklist[idx - 1] = item
                            checklist[idx] = prev
                        },
                        onMoveDown = {
                            pushUndoState()
                            val next = checklist[idx + 1]
                            checklist[idx + 1] = item
                            checklist[idx] = next
                        },
                        onDelete = {
                            pushUndoState()
                            checklist.removeAt(idx)
                        }
                    )
                }

                HorizontalDivider(
                    color = colors.border,
                    modifier = Modifier.padding(vertical = 14.dp)
                )
            }

            // Writing / Reading Area
            val bodyAlign = when (textAlignment) {
                "CENTER" -> TextAlign.Center
                "END" -> TextAlign.End
                else -> TextAlign.Start
            }
            val bodyStyle = MaterialTheme.typography.bodyLarge.copy(
                color = colors.textPrimary,
                textAlign = bodyAlign
            )

            if (isReadingMode || isMarkdownMode) {
                MarkdownRichRenderer(
                    text = contentField.text.ifBlank { if (checklist.isEmpty()) "Empty note" else "" },
                    baseStyle = bodyStyle,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                BasicTextField(
                    value = contentField,
                    onValueChange = { next ->
                        if (next.text != contentField.text) pushUndoState()
                        contentField = next
                    },
                    textStyle = bodyStyle,
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("editor_content_input"),
                    decorationBox = { inner ->
                        if (contentField.text.isEmpty()) {
                            Text(
                                text = "Start writing...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textMuted
                            )
                        }
                        inner()
                    }
                )
            }

            // Inline Attachments (Images, Drawings, Voice Recordings, Documents)
            if (currentNote.attachments.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    currentNote.attachments.forEach { att ->
                        val displayFile = remember(att.id, att.filePath, att.isEncrypted, imageVersionBump) {
                            viewModel.repository.getDecryptedAttachmentTempFile(att) ?: File(att.filePath)
                        }
                        when (att.type) {
                            AttachmentType.IMAGE.name, AttachmentType.DRAWING.name -> {
                                VisualAttachmentPreviewCard(
                                    attachment = att,
                                    displayFile = displayFile,
                                    versionBump = imageVersionBump,
                                    onOpenViewer = { viewingImageAttachment = att },
                                    onEditDrawing = if (att.type == AttachmentType.DRAWING.name) {
                                        { editingDrawingAttachment = att }
                                    } else null
                                )
                            }
                            AttachmentType.AUDIO.name -> {
                                if (displayFile.exists()) {
                                    AudioAttachmentCard(
                                        attachment = att,
                                        audioFile = displayFile,
                                        onRename = { newName ->
                                            scope.launch { viewModel.repository.renameAttachment(att, newName) }
                                        },
                                        onDelete = {
                                            scope.launch { viewModel.repository.removeAttachment(att) }
                                        },
                                        onUpdateTranscript = { text ->
                                            scope.launch { viewModel.repository.updateAttachmentExtractedText(att, text) }
                                        }
                                    )
                                }
                            }
                            AttachmentType.DOCUMENT.name -> {
                                if (displayFile.exists()) {
                                    DocumentAttachmentCard(
                                        attachment = att,
                                        file = displayFile,
                                        onRename = { newName ->
                                            scope.launch { viewModel.repository.renameAttachment(att, newName) }
                                        },
                                        onDelete = {
                                            scope.launch { viewModel.repository.removeAttachment(att) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(36.dp))
        }

        // Expandable Formatting Bar (`Aa`)
        AnimatedVisibility(visible = showFormatBar && !isReadingMode) {
            RichFormattingToolbar(
                currentAlignment = textAlignment,
                isMarkdownMode = isMarkdownMode,
                onInsertSyntax = { prefix, suffix ->
                    pushUndoState()
                    val sel = contentField.selection
                    val text = contentField.text
                    val start = minOf(sel.start, sel.end).coerceIn(0, text.length)
                    val end = maxOf(sel.start, sel.end).coerceIn(start, text.length)
                    val selected = text.substring(start, end)
                    val updated = text.substring(0, start) + prefix + selected + suffix + text.substring(end)
                    val cursorPos = start + prefix.length + selected.length
                    contentField = TextFieldValue(updated, TextRange(cursorPos))
                },
                onInsertBlock = { block ->
                    pushUndoState()
                    val pos = contentField.selection.start.coerceIn(0, contentField.text.length)
                    val updated = contentField.text.substring(0, pos) + block + contentField.text.substring(pos)
                    contentField = TextFieldValue(updated, TextRange(pos + block.length))
                },
                onAlignmentChange = { textAlignment = it },
                onToggleMarkdown = { isMarkdownMode = !isMarkdownMode }
            )
        }

        // Bottom Editor Toolbar (matching Screen 2 + voice/draw/attach)
        if (!isReadingMode && !isFullScreen) {
            HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(editorBackground)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    IconButton(onClick = { showInsertMenu = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = "Insert content", tint = colors.textPrimary)
                    }
                    DropdownMenu(expanded = showInsertMenu, onDismissRequest = { showInsertMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Record Audio") },
                            leadingIcon = { Icon(Icons.Outlined.Mic, null) },
                            onClick = { showInsertMenu = false; showVoiceDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Draw Sketch") },
                            leadingIcon = { Icon(Icons.Outlined.Draw, null) },
                            onClick = { showInsertMenu = false; showDrawingScreen = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Attach Document") },
                            leadingIcon = { Icon(Icons.Outlined.AttachFile, null) },
                            onClick = { showInsertMenu = false; documentPickerLauncher.launch(arrayOf("*/*")) }
                        )
                        DropdownMenuItem(
                            text = { Text("Add Tags") },
                            leadingIcon = { Icon(Icons.Outlined.Label, null) },
                            onClick = { showInsertMenu = false; showTagDialog = true }
                        )
                    }
                }
                IconButton(onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }) {
                    Icon(Icons.Outlined.Image, contentDescription = "Select image", tint = colors.textPrimary)
                }
                IconButton(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        val (file, uri) = FileAttachmentHelper.createCameraCaptureFileAndUri(context)
                        pendingCameraFile = file
                        cameraLauncher.launch(uri)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                }) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = "Open camera", tint = colors.textPrimary)
                }
                IconButton(
                    onClick = {
                        pushUndoState()
                        checklist.add(EditableChecklistRow(nextLocalKey++, "", false, 0))
                    },
                    modifier = Modifier.testTag("editor_add_checklist_btn")
                ) {
                    Icon(Icons.Outlined.CheckBox, contentDescription = "Create checklist", tint = colors.textPrimary)
                }
                IconButton(onClick = { showFormatBar = !showFormatBar }) {
                    Text(
                        text = "Aa",
                        fontWeight = FontWeight.Medium,
                        fontSize = 18.sp,
                        color = if (showFormatBar) colors.accent else colors.textPrimary
                    )
                }
                IconButton(onClick = { showVoiceDialog = true }) {
                    Icon(Icons.Outlined.Mic, contentDescription = "Record audio", tint = colors.textPrimary)
                }
                IconButton(onClick = { showDrawingScreen = true }) {
                    Icon(Icons.Outlined.Draw, contentDescription = "Draw", tint = colors.textPrimary)
                }
                IconButton(onClick = { documentPickerLauncher.launch(arrayOf("*/*")) }) {
                    Icon(Icons.Outlined.AttachFile, contentDescription = "Attach document", tint = colors.textPrimary)
                }
            }
        }
    }

    // Sub-dialogs
    if (showVoiceDialog) {
        VoiceRecorderDialog(
            onDismiss = { showVoiceDialog = false },
            onRecordingSaved = { file, durationMs, wave, transcript ->
                scope.launch(Dispatchers.IO) {
                    viewModel.repository.addAttachment(
                        AttachmentEntity(
                            noteId = noteId,
                            type = AttachmentType.AUDIO.name,
                            filePath = file.absolutePath,
                            displayName = "Voice_${System.currentTimeMillis()}.m4a",
                            mimeType = "audio/mp4",
                            sizeBytes = file.length(),
                            durationMs = durationMs,
                            waveformJson = wave,
                            extractedText = transcript
                        )
                    )
                }
                showVoiceDialog = false
            }
        )
    }

    if (viewingImageAttachment != null) {
        val latestAtt = currentNote.attachments.firstOrNull { it.id == viewingImageAttachment!!.id } ?: viewingImageAttachment!!
        val displayFile = remember(latestAtt.id, latestAtt.filePath, latestAtt.isEncrypted, imageVersionBump) {
            viewModel.repository.getDecryptedAttachmentTempFile(latestAtt) ?: File(latestAtt.filePath)
        }
        ImageViewerDialog(
            attachment = latestAtt,
            displayFile = displayFile,
            onDismiss = { viewingImageAttachment = null },
            onEditDrawing = if (latestAtt.type == AttachmentType.DRAWING.name) {
                {
                    viewingImageAttachment = null
                    editingDrawingAttachment = latestAtt
                }
            } else null,
            onImageModified = {
                if (latestAtt.isEncrypted) {
                    scope.launch(Dispatchers.IO) {
                        val enc = com.example.security.CryptoManager.encryptBytes(displayFile.readBytes())
                        File(latestAtt.filePath).writeBytes(enc)
                        withContext(Dispatchers.Main) { imageVersionBump++ }
                    }
                } else {
                    imageVersionBump++
                }
            },
            onTextExtracted = { text ->
                scope.launch { viewModel.repository.updateAttachmentExtractedText(latestAtt, text) }
            },
            onRename = { newName ->
                scope.launch { viewModel.repository.renameAttachment(latestAtt, newName) }
            },
            onDelete = {
                scope.launch { viewModel.repository.removeAttachment(latestAtt) }
            }
        )
    }
    } // end root Box

    if (showAppearanceDialog) {
        AppearanceOptionsDialog(
            currentColorHex = cardColorHex,
            isMarkdownMode = isMarkdownMode,
            isReadingMode = isReadingMode,
            isFullScreen = isFullScreen,
            onSelectColor = { cardColorHex = it },
            onToggleMarkdown = { isMarkdownMode = it },
            onToggleReadingMode = { isReadingMode = it },
            onToggleFullScreen = { isFullScreen = it },
            onDismiss = { showAppearanceDialog = false }
        )
    }

    if (showFindReplace) {
        FindReplaceDialog(
            contentText = contentField.text,
            onReplaceAll = { find, replace ->
                pushUndoState()
                val updated = contentField.text.replace(find, replace, ignoreCase = true)
                contentField = TextFieldValue(updated)
            },
            onDismiss = { showFindReplace = false }
        )
    }

    if (showVersionHistory) {
        VersionHistoryDialog(
            versions = versions,
            onRestore = { ver ->
                scope.launch {
                    viewModel.repository.restoreVersion(noteId, ver)
                    initialized = false
                }
            },
            onDismiss = { showVersionHistory = false }
        )
    }

    if (showTagDialog) {
        TagPickerDialog(
            allTags = allTags,
            assignedTagNames = currentNote.tags.map { it.name }.toSet(),
            onAddTag = { name -> scope.launch { viewModel.repository.addTagToNote(noteId, name) } },
            onRemoveTag = { tagId -> scope.launch { viewModel.repository.removeTagFromNote(noteId, tagId) } },
            onDismiss = { showTagDialog = false }
        )
    }

    if (showFolderDialog) {
        FolderPickerDialog(
            folders = folders,
            currentFolderId = folderId,
            onSelectFolder = { folderId = it },
            onDismiss = { showFolderDialog = false }
        )
    }

    if (showReminderDialog) {
        val existingRem = currentNote.reminders.firstOrNull { !it.isCompleted }
        ReminderSetupDialog(
            initialTitle = existingRem?.title ?: title.ifBlank { "Note reminder" },
            initialTriggerMillis = existingRem?.triggerAtMillis ?: (System.currentTimeMillis() + 3_600_000L),
            onConfirm = { remTitle, triggerAt, repeat, customDays ->
                viewModel.upsertReminder(noteId, remTitle, triggerAt, repeat, customDays, existingRem?.id ?: 0L)
            },
            onDismiss = { showReminderDialog = false }
        )
    }

    if (showExportDialog) {
        ExportFormatDialog(
            onSelectFormat = { fmt ->
                scope.launch {
                    persistNow()
                    val latest = viewModel.repository.getNoteById(noteId) ?: currentNote
                    onRequestExportUri(fmt, latest)
                }
            },
            onDismiss = { showExportDialog = false }
        )
    }

    if (showWordCountDialog) {
        val full = "$title\n${contentField.text}\n${checklist.joinToString("\n") { it.text }}".trim()
        val words = if (full.isBlank()) 0 else full.split(Regex("\\s+")).size
        val chars = full.length
        AlertDialog(
            onDismissRequest = { showWordCountDialog = false },
            title = { Text("NOTE METRICS", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Words: $words", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp)
                    Text("Characters: $chars", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp)
                    Text("Created: ${DateTimeUtils.formatEditorTimestamp(currentNote.note.createdAt)}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                    Text("Modified: ${DateTimeUtils.formatEditorTimestamp(currentNote.note.updatedAt)}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showWordCountDialog = false }) { Text("CLOSE") } }
        )
    }

    if (showPinSetupBeforeLock) {
        PinSetupDialog(
            onDismiss = { showPinSetupBeforeLock = false },
            onPinSet = { pin ->
                viewModel.setupPin(pin, enableAppLock = preferences.appLockEnabled)
                showPinSetupBeforeLock = false
                scope.launch {
                    viewModel.repository.setNoteLocked(noteId, true)
                    viewModel.unlockNote(noteId)
                    viewModel.showMessage("Note encrypted & locked")
                }
            }
        )
    }
}

@Composable
private fun EditorMetaPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    isAccent: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.cardSurface)
            .border(1.dp, if (isAccent) colors.accent else colors.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (isAccent) colors.accent else colors.textSecondary, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = if (isAccent) colors.accent else colors.textSecondary
        )
    }
}

@Composable
private fun VisualAttachmentPreviewCard(
    attachment: AttachmentEntity,
    displayFile: File,
    versionBump: Int,
    onOpenViewer: () -> Unit,
    onEditDrawing: (() -> Unit)?
) {
    val context = LocalContext.current
    val colors = LocalNoteNodeColors.current
    var retryNonce by remember(attachment.id) { mutableIntStateOf(0) }
    val isDrawing = attachment.type == AttachmentType.DRAWING.name

    val fileMeta = remember(displayFile.absolutePath, displayFile.lastModified(), versionBump, retryNonce) {
        val exists = displayFile.exists() && displayFile.length() > 0L
        if (!exists) {
            Triple(false, 4f / 3f, 0L)
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(displayFile.absolutePath, opts)
            val ratio = if (opts.outWidth > 0 && opts.outHeight > 0) {
                (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.6f, 2.2f)
            } else {
                0.75f
            }
            Triple(true, ratio, displayFile.lastModified())
        }
    }
    val fileValid = fileMeta.first
    val aspectRatio = fileMeta.second
    val lastMod = fileMeta.third

    val imageRequest = remember(displayFile.absolutePath, lastMod, versionBump, retryNonce) {
        val key = "${displayFile.absolutePath}_${lastMod}_${versionBump}_$retryNonce"
        ImageRequest.Builder(context)
            .data(displayFile)
            .memoryCacheKey(key)
            .diskCacheKey(key)
            .crossfade(false)
            .build()
    }
    val painter = rememberAsyncImagePainter(model = imageRequest)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp, max = 320.dp)
            .aspectRatio(aspectRatio, matchHeightConstraintsFirst = false)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E0E0E))
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .clickable(enabled = fileValid) { onOpenViewer() }
            .testTag("attachment_preview_${attachment.id}"),
        contentAlignment = Alignment.Center
    ) {
        if (isDrawing) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val tile = 12.dp.toPx()
                val cols = (size.width / tile).toInt() + 1
                val rows = (size.height / tile).toInt() + 1
                val c1 = Color(0xFF141414)
                val c2 = Color(0xFF1C1C1C)
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) c1 else c2,
                            topLeft = Offset(c * tile, r * tile),
                            size = Size(tile, tile)
                        )
                    }
                }
            }
        }

        if (!fileValid) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(Icons.Outlined.BrokenImage, contentDescription = null, tint = colors.accent)
                Text(
                    text = "Preview unavailable",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
                OutlinedButton(onClick = { retryNonce++ }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("RETRY", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                }
            }
        } else {
            Image(
                painter = painter,
                contentDescription = attachment.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            if (painter.state is AsyncImagePainter.State.Error) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.8f))
                        .padding(16.dp)
                ) {
                    Icon(Icons.Outlined.BrokenImage, contentDescription = null, tint = colors.accent)
                    Text(
                        text = "Failed to load image",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                    OutlinedButton(onClick = { retryNonce++ }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("RETRY", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                    }
                }
            }
        }

        if (onEditDrawing != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                    .clickable { onEditDrawing() }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("edit_drawing_badge_${attachment.id}")
            ) {
                Icon(Icons.Outlined.Draw, contentDescription = "Edit drawing", tint = colors.accent, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("EDIT", fontFamily = JetBrainsMonoFontFamily, fontSize = 9.5.sp, color = Color.White)
            }
        }
    }
}

private fun NoteNodeViewModel.viewModelScopeLaunchSave(
    noteId: Long,
    title: String,
    content: String,
    checklist: List<EditableChecklistRow>,
    isPinned: Boolean,
    isMarkdownMode: Boolean,
    textAlignment: String,
    cardColorHex: Long,
    folderId: Long?,
    noteType: NoteType
) {
    val appScope = (getApplication<android.app.Application>() as com.example.NoteNodeApplication).applicationScope
    appScope.launch {
        val entities = checklist.mapIndexed { idx, row ->
            ChecklistItemEntity(
                noteId = noteId,
                text = row.text,
                isChecked = row.isChecked,
                position = idx,
                indentLevel = row.indentLevel
            )
        }
        repository.saveNoteContent(
            noteId = noteId,
            title = title,
            content = content,
            checklistItems = entities,
            isPinned = isPinned,
            isMarkdownMode = isMarkdownMode,
            textAlignment = textAlignment,
            cardColorHex = cardColorHex,
            folderId = folderId,
            noteType = noteType,
            saveVersionSnapshot = true
        )
    }
}
