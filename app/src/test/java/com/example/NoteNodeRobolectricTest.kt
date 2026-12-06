package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupExportManager
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.NoteNodeDatabase
import com.example.data.local.NoteType
import com.example.data.local.RepeatInterval
import com.example.data.preferences.UserPreferences
import com.example.data.repository.NoteNodeRepository
import com.example.security.CryptoManager
import com.example.ui.HomeFilter
import com.example.ui.screens.NotesHomeScreen
import com.example.ui.theme.NoteNodeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NoteNodeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: NoteNodeDatabase
    private lateinit var repository: NoteNodeRepository
    private lateinit var backupManager: BackupExportManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NoteNodeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = NoteNodeRepository(
            context = context,
            noteDao = db.noteDao(),
            folderDao = db.folderDao(),
            tagDao = db.tagDao(),
            reminderDao = db.reminderDao()
        )
        backupManager = BackupExportManager(
            context = context,
            noteDao = db.noteDao(),
            folderDao = db.folderDao(),
            tagDao = db.tagDao(),
            reminderDao = db.reminderDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `pin hashing and password backup encryption roundtrip`() {
        val salt = CryptoManager.generateSaltBase64()
        val hash = CryptoManager.hashSecret("2468", salt)
        assertTrue(CryptoManager.verifySecret("2468", salt, hash))
        assertFalse(CryptoManager.verifySecret("1111", salt, hash))

        val payload = "Private NoteNode Backup".toByteArray()
        val enc = CryptoManager.encryptWithPassword(payload, "vaultPass!")
        assertTrue(CryptoManager.isPasswordEncryptedPackage(enc))
        val dec = CryptoManager.decryptWithPassword(enc, "vaultPass!")
        assertNotNull(dec)
        assertEquals("Private NoteNode Backup", String(dec!!))
    }

    @Test
    fun `note lifecycle create edit lock unlock trash restore`() = runTest {
        val noteId = repository.createNote(
            title = "App Ideas",
            content = "Keep it minimal",
            noteType = NoteType.TEXT
        )
        repository.saveNoteContent(
            noteId = noteId,
            title = "App Ideas",
            content = "Offline first",
            checklistItems = listOf(
                ChecklistItemEntity(noteId = noteId, text = "Private messenger", isChecked = false, position = 0),
                ChecklistItemEntity(noteId = noteId, text = "Android widgets", isChecked = true, position = 1)
            ),
            isPinned = true,
            isMarkdownMode = false,
            textAlignment = "START",
            cardColorHex = 0L,
            folderId = null,
            noteType = NoteType.CHECKLIST,
            saveVersionSnapshot = true
        )

        val saved = repository.getNoteById(noteId)!!
        assertEquals("App Ideas", saved.note.title)
        assertEquals(2, saved.checklistItems.size)
        assertTrue(saved.note.isPinned)

        // Lock encrypts content and clears plain SQL columns
        repository.setNoteLocked(noteId, true)
        val locked = repository.getNoteById(noteId)!!
        assertTrue(locked.note.isLocked)
        assertEquals("", locked.note.title)
        assertEquals("", locked.note.content)
        assertNotNull(locked.note.encryptedBlob)

        val decrypted = repository.decryptLockedNote(locked.note)
        assertNotNull(decrypted)
        assertEquals("App Ideas", decrypted!!.title)
        assertEquals("Offline first", decrypted.content)
        assertEquals(2, decrypted.checklistItems.size)

        // Unlock restores plain data
        repository.setNoteLocked(noteId, false)
        val unlocked = repository.getNoteById(noteId)!!
        assertFalse(unlocked.note.isLocked)
        assertEquals("App Ideas", unlocked.note.title)

        // Trash & Restore
        repository.moveToTrash(listOf(noteId))
        assertTrue(repository.getNoteById(noteId)!!.note.isTrashed)
        repository.restoreFromTrash(listOf(noteId))
        assertFalse(repository.getNoteById(noteId)!!.note.isTrashed)
    }

    @Test
    fun `folders tags merge and recurring reminders`() = runTest {
        val folderId = repository.createFolder("Work", "WORK", null, isPinned = true, isLocked = false)
        val noteId = repository.createNote("Sprint Plan", "Review roadmap", folderId = folderId)
        repository.addTagToNote(noteId, "work")
        repository.addTagToNote(noteId, "urgent")

        val tags = repository.tags.first()
        assertEquals(2, tags.size)

        val urgentTag = tags.first { it.tag.name == "urgent" }.tag
        val workTag = tags.first { it.tag.name == "work" }.tag
        repository.mergeTags(urgentTag, workTag)
        val afterMerge = repository.tags.first()
        assertEquals(1, afterMerge.size)
        assertEquals(1, afterMerge.first().noteCount)

        val remId = repository.upsertReminder(
            noteId = noteId,
            title = "Standup",
            triggerAtMillis = System.currentTimeMillis() + 60_000L,
            repeatInterval = RepeatInterval.DAILY
        )
        repository.completeReminder(remId, true)
        val rem = db.reminderDao().getReminderById(remId)!!
        // Daily recurring reminder advances and stays active
        assertFalse(rem.isCompleted)
    }

    @Test
    fun `encrypted backup restore and google keep json import`() = runTest {
        val folderId = repository.createFolder("Ideas", "IDEAS", null, false, false)
        val noteId = repository.createNote("Nothing Style", "Monochrome + Red", folderId = folderId)
        repository.addTagToNote(noteId, "design")

        val backupBytes = backupManager.createFullBackupBytes("secret123")
        // Clear DB and restore
        db.clearAllTables()
        val res = backupManager.restoreBackupFromBytes(backupBytes, "secret123")
        assertTrue(res.isSuccess)
        assertEquals(1, res.getOrNull()!!.notesImported)
        assertEquals(1, res.getOrNull()!!.foldersImported)

        // Second restore skips duplicates without overwriting
        val dupRes = backupManager.restoreBackupFromBytes(backupBytes, "secret123")
        assertTrue(dupRes.isSuccess)
        assertEquals(0, dupRes.getOrNull()!!.notesImported)
        assertEquals(1, dupRes.getOrNull()!!.duplicatesSkipped)

        // Google Keep Takeout JSON import
        val keepJson = """
            {
              "title": "Keep Checklist",
              "textContent": "",
              "isPinned": true,
              "isArchived": false,
              "isTrashed": false,
              "userEditedTimestampUsec": 1700000000000000,
              "listContent": [
                {"text": "Milk", "isChecked": false},
                {"text": "Coffee", "isChecked": true}
              ],
              "labels": [{"name": "groceries"}]
            }
        """.trimIndent().toByteArray()
        val keepRes = backupManager.importGoogleKeepOrText("Keep Checklist.json", keepJson)
        assertTrue(keepRes.isSuccess)
        assertEquals(1, keepRes.getOrNull()!!.notesImported)
    }

    @Test
    fun `home screen renders empty state and filter chips`() {
        composeRule.setContent {
            NoteNodeTheme {
                NotesHomeScreen(
                    notes = emptyList(),
                    archivedNotes = emptyList(),
                    folders = emptyList(),
                    preferences = UserPreferences(hasCompletedOnboarding = true),
                    activeFilter = HomeFilter.ALL,
                    selectedIds = emptySet(),
                    unlockedNoteIds = emptySet(),
                    isWideScreen = false,
                    onFilterSelected = {},
                    onOpenSearch = {},
                    onOpenTags = {},
                    onOpenArchive = {},
                    onOpenTrash = {},
                    onOpenNote = {},
                    onToggleSelectNote = {},
                    onClearSelection = {},
                    onCreateQuickNote = {},
                    onQuickAttachDocument = {},
                    onToggleLayout = {},
                    onSortChange = {},
                    onBatchPin = {},
                    onBatchArchive = {},
                    onBatchDelete = {},
                    onBatchMoveToFolder = {},
                    onBatchAddTag = {},
                    onBatchDuplicate = {},
                    onBatchLock = {},
                    onBatchShare = {},
                    onBatchExport = {},
                    onToggleChecklistItem = { _, _ -> },
                    onLockAppNow = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_fab").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_ALL").assertIsDisplayed()
        composeRule.onNodeWithText("BLANK CANVAS").assertIsDisplayed()
    }
}
