package com.example

import android.app.Application
import com.example.data.backup.BackupExportManager
import com.example.data.local.NoteNodeDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.NoteNodeRepository
import com.example.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class NoteNodeApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { NoteNodeDatabase.getInstance(this) }
    val preferencesRepository by lazy { UserPreferencesRepository(this) }
    val repository by lazy {
        NoteNodeRepository(
            context = this,
            noteDao = database.noteDao(),
            folderDao = database.folderDao(),
            tagDao = database.tagDao(),
            reminderDao = database.reminderDao()
        )
    }
    val backupExportManager by lazy {
        BackupExportManager(
            context = this,
            noteDao = database.noteDao(),
            folderDao = database.folderDao(),
            tagDao = database.tagDao(),
            reminderDao = database.reminderDao()
        )
    }

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.ensureChannel(this)
        applicationScope.launch {
            val prefs = preferencesRepository.preferences.first()
            if (prefs.trashRetention.days > 0) {
                repository.purgeExpiredTrash(prefs.trashRetention.days)
            }
            if (prefs.autoLocalBackupEnabled) {
                val now = System.currentTimeMillis()
                if (now - prefs.lastBackupTimestamp > 86_400_000L) {
                    backupExportManager.createLocalAutoBackup()?.let {
                        preferencesRepository.setLastBackupTimestamp(now)
                    }
                }
            }
        }
    }
}
