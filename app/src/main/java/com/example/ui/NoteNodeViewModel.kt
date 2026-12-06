package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.NoteNodeApplication
import com.example.data.backup.ExportFormat
import com.example.data.backup.ImportResult
import com.example.data.local.AttachmentEntity
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.FolderEntity
import com.example.data.local.FolderWithCount
import com.example.data.local.NoteType
import com.example.data.local.NoteWithDetails
import com.example.data.local.ReminderWithNote
import com.example.data.local.RepeatInterval
import com.example.data.local.TagEntity
import com.example.data.local.TagWithCount
import com.example.data.preferences.AutoLockTimeout
import com.example.data.preferences.FabTapAction
import com.example.data.preferences.NotesLayoutMode
import com.example.data.preferences.NotesSortOrder
import com.example.data.preferences.TrashRetentionDays
import com.example.data.preferences.UserPreferences
import com.example.data.repository.StorageBreakdown
import com.example.security.CryptoManager
import com.example.security.LockedNotePayload
import com.example.ui.theme.AppAccentColor
import com.example.ui.theme.AppFontSizeScale
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CardAppearance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HomeFilter(val label: String) {
    ALL("ALL"),
    PINNED("PINNED"),
    TAGS("TAGS"),
    ARCHIVE("ARCHIVE"),
    CHECKLISTS("CHECKLISTS"),
    LOCKED("LOCKED"),
    REMINDERS("REMINDERS")
}

data class SearchFilters(
    val query: String = "",
    val noteType: NoteType? = null,
    val folderId: Long? = null,
    val tagId: Long? = null,
    val pinnedOnly: Boolean = false,
    val includeArchived: Boolean = false,
    val attachmentType: String? = null,
    val dateRangeDays: Int? = null
)

class NoteNodeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NoteNodeApplication
    val repository = app.repository
    val prefsRepo = app.preferencesRepository
    val backupExportManager = app.backupExportManager

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    val activeNotes: StateFlow<List<NoteWithDetails>> = repository.activeNotes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val archivedNotes: StateFlow<List<NoteWithDetails>> = repository.archivedNotes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val trashedNotes: StateFlow<List<NoteWithDetails>> = repository.trashedNotes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val folders: StateFlow<List<FolderWithCount>> = repository.folders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val tags: StateFlow<List<TagWithCount>> = repository.tags.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val reminders: StateFlow<List<ReminderWithNote>> = repository.reminders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allAttachments: StateFlow<List<AttachmentEntity>> = repository.allAttachments.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _homeFilter = MutableStateFlow(HomeFilter.ALL)
    val homeFilter: StateFlow<HomeFilter> = _homeFilter.asStateFlow()

    private val _selectedNoteIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedNoteIds: StateFlow<Set<Long>> = _selectedNoteIds.asStateFlow()

    private val _searchFilters = MutableStateFlow(SearchFilters())
    val searchFilters: StateFlow<SearchFilters> = _searchFilters.asStateFlow()

    // Lock & Vault session state
    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _unlockedNoteIds = MutableStateFlow<Set<Long>>(emptySet())
    val unlockedNoteIds: StateFlow<Set<Long>> = _unlockedNoteIds.asStateFlow()

    private val _unlockedFolderIds = MutableStateFlow<Set<Long>>(emptySet())
    val unlockedFolderIds: StateFlow<Set<Long>> = _unlockedFolderIds.asStateFlow()

    private var lastBackgroundTimestamp: Long = 0L

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val searchResults: StateFlow<List<NoteWithDetails>> = combine(
        activeNotes,
        _searchFilters,
        _unlockedNoteIds
    ) { notes, filters, unlockedIds ->
        filterNotesForSearch(notes, filters, unlockedIds)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            prefsRepo.preferences.collect { prefs ->
                if (!prefs.appLockEnabled) {
                    _isAppLocked.value = false
                }
            }
        }
    }

    fun onAppStartOrResume(initialCheck: Boolean = false) {
        val prefs = preferences.value
        if (!prefs.appLockEnabled || !prefs.hasPinConfigured) {
            _isAppLocked.value = false
            return
        }
        if (initialCheck) {
            _isAppLocked.value = true
            return
        }
        if (lastBackgroundTimestamp > 0L) {
            val elapsed = System.currentTimeMillis() - lastBackgroundTimestamp
            if (elapsed >= prefs.autoLockTimeout.millis) {
                _isAppLocked.value = true
                _unlockedNoteIds.value = emptySet()
                _unlockedFolderIds.value = emptySet()
            }
        }
    }

    fun onAppBackgrounded() {
        lastBackgroundTimestamp = System.currentTimeMillis()
        val prefs = preferences.value
        if (prefs.appLockEnabled && prefs.hasPinConfigured && prefs.autoLockTimeout == AutoLockTimeout.IMMEDIATE) {
            _isAppLocked.value = true
            _unlockedNoteIds.value = emptySet()
            _unlockedFolderIds.value = emptySet()
        }
    }

    fun lockNow() {
        if (preferences.value.hasPinConfigured) {
            _isAppLocked.value = true
            _unlockedNoteIds.value = emptySet()
            _unlockedFolderIds.value = emptySet()
        }
    }

    fun unlockAppWithPin(pin: String): Boolean {
        val prefs = preferences.value
        val ok = CryptoManager.verifySecret(pin, prefs.pinSalt, prefs.pinHash)
        if (ok) {
            _isAppLocked.value = false
        }
        return ok
    }

    fun unlockAppWithBiometric() {
        _isAppLocked.value = false
    }

    fun unlockNote(noteId: Long) {
        _unlockedNoteIds.update { it + noteId }
    }

    fun unlockFolder(folderId: Long) {
        _unlockedFolderIds.update { it + folderId }
    }

    fun verifyPin(pin: String): Boolean {
        val prefs = preferences.value
        if (!prefs.hasPinConfigured) return true
        return CryptoManager.verifySecret(pin, prefs.pinSalt, prefs.pinHash)
    }

    fun setupPin(pin: String, enableAppLock: Boolean) {
        viewModelScope.launch {
            val salt = CryptoManager.generateSaltBase64()
            val hash = CryptoManager.hashSecret(pin, salt)
            prefsRepo.setPinCredential(hash, salt, enableAppLock)
            showMessage("Privacy PIN saved")
        }
    }

    fun decryptLockedNote(details: NoteWithDetails): LockedNotePayload? {
        return repository.decryptLockedNote(details.note)
    }

    fun setHomeFilter(filter: HomeFilter) {
        _homeFilter.value = filter
    }

    fun toggleNoteSelection(noteId: Long) {
        _selectedNoteIds.update { set ->
            if (set.contains(noteId)) set - noteId else set + noteId
        }
    }

    fun clearSelection() {
        _selectedNoteIds.value = emptySet()
    }

    fun selectAll(ids: List<Long>) {
        _selectedNoteIds.value = ids.toSet()
    }

    fun updateSearchFilters(transform: (SearchFilters) -> SearchFilters) {
        _searchFilters.update(transform)
    }

    fun clearSearchFilters() {
        _searchFilters.value = SearchFilters()
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun consumeMessage() {
        _statusMessage.value = null
    }

    suspend fun createNoteAndGetId(
        noteType: NoteType? = null,
        folderId: Long? = null,
        title: String = "",
        content: String = ""
    ): Long {
        val prefs = preferences.value
        return repository.createNote(
            title = title,
            content = content,
            noteType = noteType ?: prefs.defaultNoteType,
            folderId = folderId ?: prefs.defaultFolderId,
            isMarkdownMode = prefs.defaultMarkdownMode
        )
    }

    fun batchPin(pin: Boolean) {
        val ids = _selectedNoteIds.value.toList()
        viewModelScope.launch {
            repository.setPinned(ids, pin)
            clearSelection()
        }
    }

    fun batchArchive(archive: Boolean) {
        val ids = _selectedNoteIds.value.toList()
        viewModelScope.launch {
            repository.setArchived(ids, archive)
            clearSelection()
            showMessage(if (archive) "Archived ${ids.size} note(s)" else "Restored ${ids.size} note(s)")
        }
    }

    fun batchMoveToTrash() {
        val ids = _selectedNoteIds.value.toList()
        viewModelScope.launch {
            repository.moveToTrash(ids)
            clearSelection()
            showMessage("Moved ${ids.size} note(s) to Trash")
        }
    }

    fun batchMoveToFolder(folderId: Long?) {
        val ids = _selectedNoteIds.value.toList()
        viewModelScope.launch {
            repository.moveToFolder(ids, folderId)
            clearSelection()
            showMessage("Moved ${ids.size} note(s)")
        }
    }

    fun batchAddTag(tagName: String) {
        val ids = _selectedNoteIds.value.toList()
        viewModelScope.launch {
            repository.addTagToNotes(ids, tagName)
            clearSelection()
            showMessage("Tagged ${ids.size} note(s) with #$tagName")
        }
    }

    fun batchDuplicate() {
        val ids = _selectedNoteIds.value.toList()
        viewModelScope.launch {
            ids.forEach { repository.duplicateNote(it) }
            clearSelection()
            showMessage("Duplicated ${ids.size} note(s)")
        }
    }

    fun batchLock(lock: Boolean) {
        val ids = _selectedNoteIds.value.toList()
        viewModelScope.launch {
            ids.forEach { repository.setNoteLocked(it, lock) }
            clearSelection()
            showMessage(if (lock) "Locked ${ids.size} note(s)" else "Unlocked ${ids.size} note(s)")
        }
    }

    fun restoreFromTrash(ids: List<Long>) {
        viewModelScope.launch {
            repository.restoreFromTrash(ids)
            showMessage("Restored from Trash")
        }
    }

    fun restoreAllTrash() {
        viewModelScope.launch {
            repository.restoreAllTrash()
            showMessage("All notes restored")
        }
    }

    fun deletePermanently(ids: List<Long>) {
        viewModelScope.launch {
            repository.deletePermanently(ids)
            showMessage("Permanently deleted")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            repository.emptyTrash()
            showMessage("Trash emptied")
        }
    }

    fun createFolder(name: String, iconName: String, parentId: Long?, isPinned: Boolean, isLocked: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createFolder(name, iconName, parentId, isPinned, isLocked)
            showMessage("Folder \"$name\" created")
        }
    }

    fun updateFolder(folder: FolderEntity) {
        viewModelScope.launch { repository.updateFolder(folder) }
    }

    fun deleteFolder(folder: FolderEntity) {
        viewModelScope.launch {
            repository.deleteFolder(folder)
            showMessage("Deleted folder \"${folder.name}\"")
        }
    }

    fun moveFolderOrder(foldersList: List<FolderEntity>, fromIdx: Int, toIdx: Int) {
        if (fromIdx !in foldersList.indices || toIdx !in foldersList.indices) return
        val mutable = foldersList.toMutableList()
        val item = mutable.removeAt(fromIdx)
        mutable.add(toIdx, item)
        viewModelScope.launch {
            repository.reorderFolders(mutable.map { it.id })
        }
    }

    fun createTag(name: String) {
        viewModelScope.launch {
            repository.ensureTag(name)
            showMessage("Tag #${name.trim().removePrefix("#").lowercase()} ready")
        }
    }

    fun renameTag(tag: TagEntity, newName: String) {
        viewModelScope.launch {
            repository.renameTag(tag, newName)
            showMessage("Tag updated")
        }
    }

    fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            repository.deleteTag(tagId)
            showMessage("Tag deleted")
        }
    }

    fun mergeTags(source: TagEntity, target: TagEntity) {
        viewModelScope.launch {
            repository.mergeTags(source, target)
            showMessage("Merged #${source.name} into #${target.name}")
        }
    }

    fun completeReminder(id: Long, completed: Boolean) {
        viewModelScope.launch { repository.completeReminder(id, completed) }
    }

    fun snoozeReminder(id: Long, minutes: Int) {
        viewModelScope.launch {
            repository.snoozeReminder(id, minutes)
            showMessage("Snoozed for $minutes min")
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch { repository.deleteReminder(id) }
    }

    fun upsertReminder(
        noteId: Long,
        title: String,
        triggerAtMillis: Long,
        repeatInterval: RepeatInterval,
        customRepeatDays: Int = 1,
        existingId: Long = 0L
    ) {
        viewModelScope.launch {
            repository.upsertReminder(noteId, title, triggerAtMillis, repeatInterval, customRepeatDays, existingId)
            showMessage("Reminder scheduled")
        }
    }

    fun exportNotesToUri(notes: List<NoteWithDetails>, format: ExportFormat, uri: Uri, heading: String = "NoteNode") {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                backupExportManager.writeNotesExportToUri(notes, format, uri, heading)
            }
            showMessage(if (ok) "Exported as ${format.extension.uppercase()}" else "Export failed")
        }
    }

    fun createBackupToUri(uri: Uri, password: String?) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = backupExportManager.createFullBackupBytes(password)
                    app.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } != null
                }.getOrDefault(false)
            }
            if (ok) {
                prefsRepo.setLastBackupTimestamp(System.currentTimeMillis())
                showMessage("Backup saved successfully")
            } else {
                showMessage("Backup failed")
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri, password: String?, onResult: (Result<ImportResult>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Could not read file"))
                backupExportManager.restoreBackupFromBytes(bytes, password)
            }
            result.onSuccess {
                repository.refreshWidgets()
                showMessage("Restored ${it.notesImported} notes (${it.duplicatesSkipped} duplicates skipped)")
            }.onFailure {
                showMessage(it.message ?: "Restore failed")
            }
            onResult(result)
        }
    }

    fun importNotesFromUri(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Could not read file"))
                backupExportManager.importGoogleKeepOrText(displayName, bytes)
            }
            result.onSuccess {
                repository.refreshWidgets()
                showMessage("Imported ${it.notesImported} note(s)")
            }.onFailure {
                showMessage(it.message ?: "Import failed")
            }
        }
    }

    fun calculateStorageBreakdown(): StorageBreakdown = repository.calculateStorageUsageBytes()

    // Preferences setters
    fun setOnboarded() = viewModelScope.launch { prefsRepo.setOnboarded(true) }
    fun setThemeMode(v: AppThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(v) }
    fun setAccentColor(v: AppAccentColor) = viewModelScope.launch { prefsRepo.setAccentColor(v) }
    fun setCardAppearance(v: CardAppearance) = viewModelScope.launch { prefsRepo.setCardAppearance(v) }
    fun setLayoutMode(v: NotesLayoutMode) = viewModelScope.launch { prefsRepo.setLayoutMode(v) }
    fun setFontSizeScale(v: AppFontSizeScale) = viewModelScope.launch { prefsRepo.setFontSizeScale(v) }
    fun setFontStyle(v: AppFontStyle) = viewModelScope.launch { prefsRepo.setFontStyle(v) }
    fun setCompactSpacing(v: Boolean) = viewModelScope.launch { prefsRepo.setCompactSpacing(v) }
    fun setDefaultNoteType(v: NoteType) = viewModelScope.launch { prefsRepo.setDefaultNoteType(v) }
    fun setDefaultFolderId(v: Long?) = viewModelScope.launch { prefsRepo.setDefaultFolderId(v) }
    fun setDefaultSortOrder(v: NotesSortOrder) = viewModelScope.launch { prefsRepo.setDefaultSortOrder(v) }
    fun setAutoSave(v: Boolean) = viewModelScope.launch { prefsRepo.setAutoSaveEnabled(v) }
    fun setMoveCheckedToBottom(v: Boolean) = viewModelScope.launch { prefsRepo.setMoveCheckedToBottom(v) }
    fun setShowTimestamps(v: Boolean) = viewModelScope.launch { prefsRepo.setShowTimestamps(v) }
    fun setPreviewMaxLines(v: Int) = viewModelScope.launch { prefsRepo.setPreviewMaxLines(v) }
    fun setDefaultMarkdownMode(v: Boolean) = viewModelScope.launch { prefsRepo.setDefaultMarkdownMode(v) }
    fun setFabTapAction(v: FabTapAction) = viewModelScope.launch { prefsRepo.setFabTapAction(v) }
    fun setAppLockEnabled(v: Boolean) = viewModelScope.launch { prefsRepo.setAppLockEnabled(v) }
    fun setBiometricEnabled(v: Boolean) = viewModelScope.launch { prefsRepo.setBiometricEnabled(v) }
    fun setAutoLockTimeout(v: AutoLockTimeout) = viewModelScope.launch { prefsRepo.setAutoLockTimeout(v) }
    fun setScreenshotProtection(v: Boolean) = viewModelScope.launch { prefsRepo.setScreenshotProtection(v) }
    fun setHideLockedPreviews(v: Boolean) = viewModelScope.launch { prefsRepo.setHideLockedPreviews(v) }
    fun setEncryptedBackupsByDefault(v: Boolean) = viewModelScope.launch { prefsRepo.setEncryptedBackupsByDefault(v) }
    fun setReminderNotificationsEnabled(v: Boolean) = viewModelScope.launch { prefsRepo.setReminderNotificationsEnabled(v) }
    fun setReminderSoundEnabled(v: Boolean) = viewModelScope.launch { prefsRepo.setReminderSoundEnabled(v) }
    fun setReminderVibrationEnabled(v: Boolean) = viewModelScope.launch { prefsRepo.setReminderVibrationEnabled(v) }
    fun setDefaultSnoozeMinutes(v: Int) = viewModelScope.launch { prefsRepo.setDefaultSnoozeMinutes(v) }
    fun setTrashRetention(v: TrashRetentionDays) = viewModelScope.launch { prefsRepo.setTrashRetention(v) }
    fun setAutoLocalBackupEnabled(v: Boolean) = viewModelScope.launch { prefsRepo.setAutoLocalBackupEnabled(v) }

    private fun filterNotesForSearch(
        notes: List<NoteWithDetails>,
        filters: SearchFilters,
        unlockedIds: Set<Long>
    ): List<NoteWithDetails> {
        val folderMap = folders.value.associateBy { it.folder.id }
        val q = filters.query.trim().lowercase()
        val now = System.currentTimeMillis()
        return notes.filter { details ->
            val n = details.note
            if (!filters.includeArchived && n.isArchived) return@filter false
            // Privacy rule: locked notes must NOT appear in search results before authentication
            if (n.isLocked && !unlockedIds.contains(n.id)) return@filter false

            if (filters.pinnedOnly && !n.isPinned) return@filter false
            if (filters.folderId != null && n.folderId != filters.folderId) return@filter false
            if (filters.tagId != null && details.tags.none { it.id == filters.tagId }) return@filter false
            if (filters.noteType != null && n.noteType != filters.noteType.name) return@filter false
            if (filters.attachmentType != null && details.attachments.none { it.type == filters.attachmentType }) return@filter false
            if (filters.dateRangeDays != null) {
                val cutoff = now - filters.dateRangeDays * 86_400_000L
                if (n.updatedAt < cutoff) return@filter false
            }
            if (q.isBlank()) return@filter true

            val resolvedPayload = if (n.isLocked) decryptLockedNote(details) else null
            val titleText = (resolvedPayload?.title ?: n.title).lowercase()
            val bodyText = (resolvedPayload?.content ?: n.content).lowercase()
            val checklistText = if (resolvedPayload != null) {
                resolvedPayload.checklistItems.joinToString(" ") { it.text }.lowercase()
            } else {
                details.checklistItems.joinToString(" ") { it.text }.lowercase()
            }
            val folderName = n.folderId?.let { folderMap[it]?.folder?.name?.lowercase() }.orEmpty()
            val tagNames = details.tags.joinToString(" ") { it.name.lowercase() }
            val attachmentText = details.attachments.joinToString(" ") {
                val ext = if (it.isEncrypted) (CryptoManager.decryptString(it.extractedText) ?: "") else it.extractedText
                "${it.displayName} $ext".lowercase()
            }

            titleText.contains(q) ||
                bodyText.contains(q) ||
                checklistText.contains(q) ||
                folderName.contains(q) ||
                tagNames.contains(q) ||
                attachmentText.contains(q)
        }
    }
}
