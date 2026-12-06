package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.backup.ExportFormat
import com.example.data.local.AttachmentEntity
import com.example.data.local.AttachmentType
import com.example.data.local.NoteType
import com.example.data.local.NoteWithDetails
import com.example.data.preferences.NotesLayoutMode
import com.example.ui.NoteNodeViewModel
import com.example.ui.components.MainNavDestination
import com.example.ui.components.NothingBottomNavBar
import com.example.ui.components.NothingNavigationRail
import com.example.ui.editor.ExportFormatDialog
import com.example.ui.editor.NoteEditorScreen
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.AttachmentsManagerScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.NotesHomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TagsScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.theme.LocalNoteNodeColors
import com.example.ui.theme.NoteNodeTheme
import com.example.util.FileAttachmentHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AppScreen {
    data class MainTab(val tab: MainNavDestination) : AppScreen
    data class Editor(val noteId: Long, val initialAction: String? = null) : AppScreen
    data object Search : AppScreen
    data object Tags : AppScreen
    data object Archive : AppScreen
    data object Trash : AppScreen
    data object AttachmentsManager : AppScreen
}

class MainActivity : FragmentActivity() {
    private val viewModel: NoteNodeViewModel by viewModels()
    private val pendingIntentTrigger = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            viewModel.onAppStartOrResume(initialCheck = true)
        }
        pendingIntentTrigger.value = intent

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
            val unlockedNotes by viewModel.unlockedNoteIds.collectAsStateWithLifecycle()

            LaunchedEffect(prefs.screenshotProtection, prefs.appLockEnabled, isAppLocked, unlockedNotes) {
                val shouldSecure = prefs.screenshotProtection && (prefs.appLockEnabled || unlockedNotes.isNotEmpty())
                if (shouldSecure) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            NoteNodeTheme(
                themeMode = prefs.themeMode,
                accentColor = prefs.accentColor,
                fontStyle = prefs.fontStyle,
                fontSizeScale = prefs.fontSizeScale,
                cardAppearance = prefs.cardAppearance,
                compactSpacing = prefs.compactSpacing
            ) {
                when {
                    !prefs.hasCompletedOnboarding -> {
                        OnboardingScreen(
                            preferences = prefs,
                            onSelectTheme = viewModel::setThemeMode,
                            onSetupPin = viewModel::setupPin,
                            onFinish = viewModel::setOnboarded
                        )
                    }
                    isAppLocked -> {
                        LockScreen(
                            biometricEnabled = prefs.biometricEnabled,
                            onVerifyPin = viewModel::unlockAppWithPin,
                            onBiometricSuccess = viewModel::unlockAppWithBiometric
                        )
                    }
                    else -> {
                        NoteNodeRootHost(
                            viewModel = viewModel,
                            pendingIntent = pendingIntentTrigger.value,
                            onConsumeIntent = { pendingIntentTrigger.value = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingIntentTrigger.value = intent
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppStartOrResume(initialCheck = false)
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }

    companion object {
        const val EXTRA_OPEN_NOTE_ID = "extra_open_note_id"
        const val EXTRA_WIDGET_ACTION = "extra_widget_action"
    }
}

@Composable
private fun NoteNodeRootHost(
    viewModel: NoteNodeViewModel,
    pendingIntent: Intent?,
    onConsumeIntent: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalNoteNodeColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val activeNotes by viewModel.activeNotes.collectAsStateWithLifecycle()
    val archivedNotes by viewModel.archivedNotes.collectAsStateWithLifecycle()
    val trashedNotes by viewModel.trashedNotes.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val attachments by viewModel.allAttachments.collectAsStateWithLifecycle()
    val activeFilter by viewModel.homeFilter.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedNoteIds.collectAsStateWithLifecycle()
    val searchFilters by viewModel.searchFilters.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val unlockedNoteIds by viewModel.unlockedNoteIds.collectAsStateWithLifecycle()
    val unlockedFolderIds by viewModel.unlockedFolderIds.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var backStack by remember { mutableStateOf<List<AppScreen>>(listOf(AppScreen.MainTab(MainNavDestination.NOTES))) }
    val currentScreen = backStack.last()

    fun navigateTo(screen: AppScreen) {
        backStack = backStack + screen
    }

    fun switchMainTab(tab: MainNavDestination) {
        viewModel.clearSelection()
        backStack = listOf(AppScreen.MainTab(tab))
    }

    fun popBack() {
        if (backStack.size > 1) {
            backStack = backStack.dropLast(1)
        }
    }

    // Pending SAF Export / Backup / Import state
    var pendingExportJob by remember { mutableStateOf<Triple<List<NoteWithDetails>, ExportFormat, String>?>(null) }
    var batchExportNotesPending by remember { mutableStateOf<List<NoteWithDetails>?>(null) }
    var pendingBackupPassword by remember { mutableStateOf<String?>(null) }
    var pendingRestorePassword by remember { mutableStateOf<String?>(null) }

    val exportCreateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        val job = pendingExportJob
        pendingExportJob = null
        if (uri != null && job != null) {
            viewModel.exportNotesToUri(job.first, job.second, uri, job.third)
        }
    }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val pw = pendingBackupPassword
        pendingBackupPassword = null
        if (uri != null) {
            viewModel.createBackupToUri(uri, pw)
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val pw = pendingRestorePassword
        pendingRestorePassword = null
        if (uri != null) {
            viewModel.restoreBackupFromUri(uri, pw) {}
        }
    }

    val importNotesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            } ?: "import.txt"
            viewModel.importNotesFromUri(uri, name)
        }
    }

    val quickAttachDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val noteId = viewModel.createNoteAndGetId(NoteType.TEXT)
                withContext(Dispatchers.IO) {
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
                navigateTo(AppScreen.Editor(noteId))
            }
        }
    }

    // Handle status snackbars
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    // Handle Widget & Notification Intents
    LaunchedEffect(pendingIntent) {
        val intent = pendingIntent ?: return@LaunchedEffect
        val openNoteId = intent.getLongExtra(MainActivity.EXTRA_OPEN_NOTE_ID, -1L)
        val widgetAction = intent.getStringExtra(MainActivity.EXTRA_WIDGET_ACTION)
        onConsumeIntent()

        when {
            openNoteId > 0L -> navigateTo(AppScreen.Editor(openNoteId))
            widgetAction == "NEW_TEXT" -> {
                val id = viewModel.createNoteAndGetId(NoteType.TEXT)
                navigateTo(AppScreen.Editor(id))
            }
            widgetAction == "NEW_CHECKLIST" -> {
                val id = viewModel.createNoteAndGetId(NoteType.CHECKLIST)
                navigateTo(AppScreen.Editor(id))
            }
            widgetAction == "NEW_VOICE" -> {
                val id = viewModel.createNoteAndGetId(NoteType.VOICE)
                navigateTo(AppScreen.Editor(id, initialAction = "VOICE"))
            }
            widgetAction == "NEW_DRAWING" -> {
                val id = viewModel.createNoteAndGetId(NoteType.DRAWING)
                navigateTo(AppScreen.Editor(id, initialAction = "DRAWING"))
            }
            widgetAction == "OPEN_SEARCH" -> navigateTo(AppScreen.Search)
            widgetAction == "OPEN_REMINDERS" -> switchMainTab(MainNavDestination.REMINDERS)
        }
    }

    BackHandler(enabled = backStack.size > 1 || selectedIds.isNotEmpty()) {
        if (selectedIds.isNotEmpty()) viewModel.clearSelection()
        else popBack()
    }

    // Editor renders full-screen with its own bottom bar & IME handling
    if (currentScreen is AppScreen.Editor) {
        NoteEditorScreen(
            noteId = currentScreen.noteId,
            initialAction = currentScreen.initialAction,
            viewModel = viewModel,
            onBack = { popBack() },
            onRequestExportUri = { fmt, note ->
                val baseName = note.note.title.ifBlank { "notenode_note" }.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                pendingExportJob = Triple(listOf(note), fmt, note.note.title.ifBlank { "NoteNode" })
                exportCreateLauncher.launch("$baseName.${fmt.extension}")
            }
        )
        return
    }

    val isMainTab = currentScreen is AppScreen.MainTab
    val activeTab = (currentScreen as? AppScreen.MainTab)?.tab

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
            containerColor = colors.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isMainTab && !isWide) {
                    NothingBottomNavBar(
                        currentRoute = activeTab?.route,
                        onNavigate = { switchMainTab(it) }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .then(if (!isMainTab && !isWide) Modifier else Modifier)
            ) {
                if (isMainTab && isWide) {
                    NothingNavigationRail(
                        currentRoute = activeTab?.route,
                        onNavigate = { switchMainTab(it) }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .then(if (isWide) Modifier.statusBarsPadding() else Modifier)
                ) {
                    when (currentScreen) {
                        is AppScreen.MainTab -> when (currentScreen.tab) {
                            MainNavDestination.NOTES -> NotesHomeScreen(
                                notes = activeNotes,
                                archivedNotes = archivedNotes,
                                folders = folders,
                                preferences = prefs,
                                activeFilter = activeFilter,
                                selectedIds = selectedIds,
                                unlockedNoteIds = unlockedNoteIds,
                                isWideScreen = isWide,
                                onFilterSelected = viewModel::setHomeFilter,
                                onOpenSearch = { navigateTo(AppScreen.Search) },
                                onOpenTags = { navigateTo(AppScreen.Tags) },
                                onOpenArchive = { navigateTo(AppScreen.Archive) },
                                onOpenTrash = { navigateTo(AppScreen.Trash) },
                                onOpenNote = { id -> navigateTo(AppScreen.Editor(id)) },
                                onToggleSelectNote = viewModel::toggleNoteSelection,
                                onClearSelection = viewModel::clearSelection,
                                onCreateQuickNote = { type ->
                                    scope.launch {
                                        val id = viewModel.createNoteAndGetId(type)
                                        val action = when (type) {
                                            NoteType.VOICE -> "VOICE"
                                            NoteType.DRAWING -> "DRAWING"
                                            NoteType.IMAGE -> "IMAGE"
                                            else -> null
                                        }
                                        navigateTo(AppScreen.Editor(id, action))
                                    }
                                },
                                onQuickAttachDocument = { quickAttachDocLauncher.launch(arrayOf("*/*")) },
                                onToggleLayout = {
                                    val next = if (prefs.layoutMode == NotesLayoutMode.GRID) NotesLayoutMode.LIST else NotesLayoutMode.GRID
                                    viewModel.setLayoutMode(next)
                                },
                                onSortChange = viewModel::setDefaultSortOrder,
                                onBatchPin = viewModel::batchPin,
                                onBatchArchive = viewModel::batchArchive,
                                onBatchDelete = viewModel::batchMoveToTrash,
                                onBatchMoveToFolder = viewModel::batchMoveToFolder,
                                onBatchAddTag = viewModel::batchAddTag,
                                onBatchDuplicate = viewModel::batchDuplicate,
                                onBatchLock = viewModel::batchLock,
                                onBatchShare = { list ->
                                    val body = list.joinToString("\n\n---\n\n") { viewModel.backupExportManager.formatNoteAsText(it) }
                                    FileAttachmentHelper.shareText(context, "NoteNode Notes", body)
                                    viewModel.clearSelection()
                                },
                                onBatchExport = { list ->
                                    batchExportNotesPending = list
                                    viewModel.clearSelection()
                                },
                                onToggleChecklistItem = { itemId, checked ->
                                    scope.launch { viewModel.repository.toggleChecklistItem(itemId, checked) }
                                },
                                onLockAppNow = viewModel::lockNow
                            )

                            MainNavDestination.FOLDERS -> FoldersScreen(
                                folders = folders,
                                allNotes = activeNotes,
                                preferences = prefs,
                                unlockedFolderIds = unlockedFolderIds,
                                unlockedNoteIds = unlockedNoteIds,
                                onCreateFolder = viewModel::createFolder,
                                onUpdateFolder = viewModel::updateFolder,
                                onDeleteFolder = viewModel::deleteFolder,
                                onReorderFolders = viewModel::moveFolderOrder,
                                onUnlockFolder = viewModel::unlockFolder,
                                onOpenNote = { id -> navigateTo(AppScreen.Editor(id)) },
                                onCreateNoteInFolder = { fId ->
                                    scope.launch {
                                        val id = viewModel.createNoteAndGetId(folderId = fId)
                                        navigateTo(AppScreen.Editor(id))
                                    }
                                },
                                onExportFolder = { folder, notesInFolder ->
                                    pendingExportJob = Triple(notesInFolder, ExportFormat.MARKDOWN, folder.name)
                                    exportCreateLauncher.launch("${folder.name.replace(" ", "_")}.md")
                                },
                                onVerifyPin = viewModel::verifyPin,
                                onSetupPin = viewModel::setupPin,
                                onToggleChecklistItem = { itemId, checked ->
                                    scope.launch { viewModel.repository.toggleChecklistItem(itemId, checked) }
                                }
                            )

                            MainNavDestination.REMINDERS -> RemindersScreen(
                                reminders = reminders,
                                availableNotes = activeNotes,
                                preferences = prefs,
                                onCompleteReminder = viewModel::completeReminder,
                                onSnoozeReminder = viewModel::snoozeReminder,
                                onRescheduleReminder = viewModel::upsertReminder,
                                onDeleteReminder = viewModel::deleteReminder,
                                onOpenNote = { id -> navigateTo(AppScreen.Editor(id)) }
                            )

                            MainNavDestination.SETTINGS -> {
                                val breakdown = remember(activeNotes, attachments) {
                                    viewModel.calculateStorageBreakdown()
                                }
                                SettingsScreen(
                                    viewModel = viewModel,
                                    preferences = prefs,
                                    folders = folders,
                                    storageBreakdown = breakdown,
                                    onOpenAttachmentsManager = { navigateTo(AppScreen.AttachmentsManager) },
                                    onOpenArchive = { navigateTo(AppScreen.Archive) },
                                    onOpenTrash = { navigateTo(AppScreen.Trash) },
                                    onRequestBackupUri = { pw ->
                                        pendingBackupPassword = pw
                                        backupCreateLauncher.launch("NoteNode_Backup_${System.currentTimeMillis()}.notenode")
                                    },
                                    onRequestRestoreUri = { pw ->
                                        pendingRestorePassword = pw
                                        backupRestoreLauncher.launch(arrayOf("*/*"))
                                    },
                                    onRequestImportKeepOrText = {
                                        importNotesLauncher.launch(arrayOf("text/plain", "text/markdown", "application/json", "application/zip", "*/*"))
                                    },
                                    onRequestExportAllUri = {
                                        pendingExportJob = Triple(activeNotes, ExportFormat.MARKDOWN, "NoteNode All Notes")
                                        exportCreateLauncher.launch("NoteNode_All_Notes.md")
                                    }
                                )
                            }
                        }

                        AppScreen.Search -> SearchScreen(
                            filters = searchFilters,
                            results = searchResults,
                            folders = folders,
                            tags = tags,
                            onUpdateFilters = viewModel::updateSearchFilters,
                            onClearFilters = viewModel::clearSearchFilters,
                            onBack = { popBack() },
                            onOpenNote = { id -> navigateTo(AppScreen.Editor(id)) }
                        )

                        AppScreen.Tags -> TagsScreen(
                            tags = tags,
                            allNotes = activeNotes,
                            preferences = prefs,
                            unlockedNoteIds = unlockedNoteIds,
                            onBack = { popBack() },
                            onCreateTag = viewModel::createTag,
                            onRenameTag = viewModel::renameTag,
                            onDeleteTag = viewModel::deleteTag,
                            onMergeTags = viewModel::mergeTags,
                            onOpenNote = { id -> navigateTo(AppScreen.Editor(id)) },
                            onToggleChecklistItem = { itemId, checked ->
                                scope.launch { viewModel.repository.toggleChecklistItem(itemId, checked) }
                            }
                        )

                        AppScreen.Archive -> ArchiveScreen(
                            archivedNotes = archivedNotes,
                            preferences = prefs,
                            unlockedNoteIds = unlockedNoteIds,
                            onBack = { popBack() },
                            onOpenNote = { id -> navigateTo(AppScreen.Editor(id)) },
                            onRestoreNotes = { ids -> scope.launch { viewModel.repository.setArchived(ids, false) } },
                            onDeleteNotes = { ids -> scope.launch { viewModel.repository.moveToTrash(ids) } }
                        )

                        AppScreen.Trash -> TrashScreen(
                            trashedNotes = trashedNotes,
                            retentionDays = prefs.trashRetention,
                            onBack = { popBack() },
                            onRestoreNote = { id -> viewModel.restoreFromTrash(listOf(id)) },
                            onRestoreAll = viewModel::restoreAllTrash,
                            onDeletePermanently = { id -> viewModel.deletePermanently(listOf(id)) },
                            onEmptyTrash = viewModel::emptyTrash
                        )

                        AppScreen.AttachmentsManager -> AttachmentsManagerScreen(
                            attachments = attachments,
                            onBack = { popBack() },
                            onDeleteAttachment = { att ->
                                scope.launch { viewModel.repository.removeAttachment(att) }
                            }
                        )

                        is AppScreen.Editor -> Unit
                    }
                }
            }
        }
    }

    if (batchExportNotesPending != null) {
        val list = batchExportNotesPending!!
        ExportFormatDialog(
            onSelectFormat = { fmt ->
                pendingExportJob = Triple(list, fmt, "NoteNode Selection")
                exportCreateLauncher.launch("NoteNode_Export.${fmt.extension}")
                batchExportNotesPending = null
            },
            onDismiss = { batchExportNotesPending = null }
        )
    }
}
