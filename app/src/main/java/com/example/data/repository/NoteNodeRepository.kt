package com.example.data.repository

import android.content.Context
import com.example.data.local.AttachmentEntity
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.FolderDao
import com.example.data.local.FolderEntity
import com.example.data.local.FolderWithCount
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTagCrossRef
import com.example.data.local.NoteType
import com.example.data.local.NoteVersionEntity
import com.example.data.local.NoteWithDetails
import com.example.data.local.ReminderDao
import com.example.data.local.ReminderEntity
import com.example.data.local.ReminderWithNote
import com.example.data.local.RepeatInterval
import com.example.data.local.TagDao
import com.example.data.local.TagEntity
import com.example.data.local.TagWithCount
import com.example.notifications.ReminderScheduler
import com.example.security.CryptoManager
import com.example.security.LockedChecklistEntry
import com.example.security.LockedNotePayload
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

class NoteNodeRepository(
    private val context: Context,
    private val noteDao: NoteDao,
    private val folderDao: FolderDao,
    private val tagDao: TagDao,
    private val reminderDao: ReminderDao
) {
    val activeNotes: Flow<List<NoteWithDetails>> = noteDao.observeActiveNotes()
    val archivedNotes: Flow<List<NoteWithDetails>> = noteDao.observeArchivedNotes()
    val trashedNotes: Flow<List<NoteWithDetails>> = noteDao.observeTrashedNotes()
    val folders: Flow<List<FolderWithCount>> = folderDao.observeFoldersWithCount()
    val tags: Flow<List<TagWithCount>> = tagDao.observeTagsWithCount()
    val reminders: Flow<List<ReminderWithNote>> = reminderDao.observeRemindersWithNote()
    val allAttachments: Flow<List<AttachmentEntity>> = noteDao.observeAllAttachments()

    fun observeNote(noteId: Long): Flow<NoteWithDetails?> = noteDao.observeNoteById(noteId)
    fun observeVersions(noteId: Long): Flow<List<NoteVersionEntity>> = noteDao.observeVersionsForNote(noteId)

    suspend fun getNoteById(noteId: Long): NoteWithDetails? = noteDao.getNoteById(noteId)

    suspend fun createNote(
        title: String = "",
        content: String = "",
        noteType: NoteType = NoteType.TEXT,
        folderId: Long? = null,
        isMarkdownMode: Boolean = false,
        initialChecklist: List<String> = emptyList()
    ): Long {
        val now = System.currentTimeMillis()
        val id = noteDao.insertNote(
            NoteEntity(
                title = title,
                content = content,
                noteType = noteType.name,
                folderId = folderId,
                isMarkdownMode = isMarkdownMode,
                createdAt = now,
                updatedAt = now
            )
        )
        if (initialChecklist.isNotEmpty()) {
            noteDao.insertChecklistItems(
                initialChecklist.mapIndexed { idx, text ->
                    ChecklistItemEntity(noteId = id, text = text, position = idx)
                }
            )
        } else if (noteType == NoteType.CHECKLIST) {
            noteDao.insertChecklistItem(ChecklistItemEntity(noteId = id, text = "", position = 0))
        }
        refreshWidgets()
        return id
    }

    suspend fun saveNoteContent(
        noteId: Long,
        title: String,
        content: String,
        checklistItems: List<ChecklistItemEntity>,
        isPinned: Boolean,
        isMarkdownMode: Boolean,
        textAlignment: String,
        cardColorHex: Long,
        folderId: Long?,
        noteType: NoteType,
        saveVersionSnapshot: Boolean = false
    ) {
        val existing = noteDao.getNoteById(noteId) ?: return
        val now = System.currentTimeMillis()
        if (existing.note.isLocked) {
            val payload = LockedNotePayload(
                title = title,
                content = content,
                checklistItems = checklistItems.mapIndexed { index, item ->
                    LockedChecklistEntry(
                        text = item.text,
                        isChecked = item.isChecked,
                        position = index,
                        indentLevel = item.indentLevel
                    )
                }
            )
            val blob = CryptoManager.encryptPayload(payload)
            noteDao.updateNote(
                existing.note.copy(
                    title = "",
                    content = "",
                    encryptedBlob = blob,
                    isPinned = isPinned,
                    isMarkdownMode = isMarkdownMode,
                    textAlignment = textAlignment,
                    cardColorHex = cardColorHex,
                    folderId = folderId,
                    noteType = noteType.name,
                    updatedAt = now
                )
            )
            noteDao.deleteChecklistItemsForNote(noteId)
        } else {
            noteDao.updateNote(
                existing.note.copy(
                    title = title,
                    content = content,
                    encryptedBlob = null,
                    isPinned = isPinned,
                    isMarkdownMode = isMarkdownMode,
                    textAlignment = textAlignment,
                    cardColorHex = cardColorHex,
                    folderId = folderId,
                    noteType = noteType.name,
                    updatedAt = now
                )
            )
            noteDao.deleteChecklistItemsForNote(noteId)
            if (checklistItems.isNotEmpty()) {
                noteDao.insertChecklistItems(
                    checklistItems.mapIndexed { idx, item ->
                        item.copy(id = 0, noteId = noteId, position = idx)
                    }
                )
            }
            if (saveVersionSnapshot && (title.isNotBlank() || content.isNotBlank() || checklistItems.isNotEmpty())) {
                recordVersionSnapshot(noteId, title, content, checklistItems)
            }
        }
        refreshWidgets()
    }

    suspend fun recordVersionSnapshot(
        noteId: Long,
        title: String,
        content: String,
        checklistItems: List<ChecklistItemEntity>
    ) {
        val arr = JSONArray()
        checklistItems.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("text", item.text)
                    put("checked", item.isChecked)
                    put("indent", item.indentLevel)
                }
            )
        }
        noteDao.insertVersion(
            NoteVersionEntity(
                noteId = noteId,
                title = title,
                content = content,
                checklistSnapshot = arr.toString(),
                savedAt = System.currentTimeMillis()
            )
        )
        noteDao.trimVersions(noteId)
    }

    suspend fun restoreVersion(noteId: Long, version: NoteVersionEntity) {
        val existing = noteDao.getNoteById(noteId) ?: return
        val parsedChecklist = buildList {
            runCatching {
                val arr = JSONArray(version.checklistSnapshot)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ChecklistItemEntity(
                            noteId = noteId,
                            text = obj.optString("text", ""),
                            isChecked = obj.optBoolean("checked", false),
                            position = i,
                            indentLevel = obj.optInt("indent", 0)
                        )
                    )
                }
            }
        }
        saveNoteContent(
            noteId = noteId,
            title = version.title,
            content = version.content,
            checklistItems = parsedChecklist,
            isPinned = existing.note.isPinned,
            isMarkdownMode = existing.note.isMarkdownMode,
            textAlignment = existing.note.textAlignment,
            cardColorHex = existing.note.cardColorHex,
            folderId = existing.note.folderId,
            noteType = runCatching { NoteType.valueOf(existing.note.noteType) }.getOrDefault(NoteType.TEXT),
            saveVersionSnapshot = false
        )
    }

    fun decryptLockedNote(note: NoteEntity): LockedNotePayload? {
        val blob = note.encryptedBlob ?: return null
        return CryptoManager.decryptPayload(blob)
    }

    suspend fun setNoteLocked(noteId: Long, lock: Boolean) {
        val details = noteDao.getNoteById(noteId) ?: return
        val note = details.note
        if (note.isLocked == lock) return

        if (lock) {
            val payload = LockedNotePayload(
                title = note.title,
                content = note.content,
                checklistItems = details.checklistItems.sortedBy { it.position }.mapIndexed { idx, c ->
                    LockedChecklistEntry(c.text, c.isChecked, idx, c.indentLevel)
                }
            )
            val blob = CryptoManager.encryptPayload(payload)
            noteDao.updateNote(
                note.copy(
                    title = "",
                    content = "",
                    isLocked = true,
                    encryptedBlob = blob,
                    updatedAt = System.currentTimeMillis()
                )
            )
            noteDao.deleteChecklistItemsForNote(noteId)
            details.attachments.forEach { att ->
                if (!att.isEncrypted) {
                    val file = File(att.filePath)
                    if (CryptoManager.encryptFileInPlace(file)) {
                        noteDao.updateAttachment(
                            att.copy(
                                isEncrypted = true,
                                extractedText = if (att.extractedText.isNotBlank()) CryptoManager.encryptString(att.extractedText) else "",
                                drawingDataJson = if (att.drawingDataJson.isNotBlank()) CryptoManager.encryptString(att.drawingDataJson) else ""
                            )
                        )
                    }
                }
            }
        } else {
            val payload = note.encryptedBlob?.let { CryptoManager.decryptPayload(it) }
            noteDao.updateNote(
                note.copy(
                    title = payload?.title ?: note.title,
                    content = payload?.content ?: note.content,
                    isLocked = false,
                    encryptedBlob = null,
                    updatedAt = System.currentTimeMillis()
                )
            )
            noteDao.deleteChecklistItemsForNote(noteId)
            if (payload != null && payload.checklistItems.isNotEmpty()) {
                noteDao.insertChecklistItems(
                    payload.checklistItems.map {
                        ChecklistItemEntity(
                            noteId = noteId,
                            text = it.text,
                            isChecked = it.isChecked,
                            position = it.position,
                            indentLevel = it.indentLevel
                        )
                    }
                )
            }
            details.attachments.forEach { att ->
                if (att.isEncrypted) {
                    val file = File(att.filePath)
                    if (CryptoManager.decryptFileInPlace(file)) {
                        val plainText = if (att.extractedText.isNotBlank()) {
                            CryptoManager.decryptString(att.extractedText) ?: ""
                        } else ""
                        val plainDrawing = if (att.drawingDataJson.isNotBlank()) {
                            CryptoManager.decryptString(att.drawingDataJson) ?: ""
                        } else ""
                        noteDao.updateAttachment(
                            att.copy(
                                isEncrypted = false,
                                extractedText = plainText,
                                drawingDataJson = plainDrawing
                            )
                        )
                    }
                }
            }
        }
        refreshWidgets()
    }

    suspend fun toggleChecklistItem(itemId: Long, checked: Boolean) {
        // Used by interactive checklist widgets and quick card actions
        val all = noteDao.getAllNotesSnapshot()
        for (n in all) {
            val match = n.checklistItems.firstOrNull { it.id == itemId }
            if (match != null) {
                noteDao.updateChecklistItem(match.copy(isChecked = checked))
                noteDao.updateNote(n.note.copy(updatedAt = System.currentTimeMillis()))
                refreshWidgets()
                return
            }
        }
    }

    suspend fun setPinned(ids: List<Long>, pinned: Boolean) {
        if (ids.isEmpty()) return
        noteDao.setPinnedForIds(ids, pinned)
        refreshWidgets()
    }

    suspend fun setArchived(ids: List<Long>, archived: Boolean) {
        if (ids.isEmpty()) return
        noteDao.setArchivedForIds(ids, archived)
        refreshWidgets()
    }

    suspend fun moveToTrash(ids: List<Long>) {
        if (ids.isEmpty()) return
        noteDao.moveToTrashForIds(ids)
        refreshWidgets()
    }

    suspend fun restoreFromTrash(ids: List<Long>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        ids.forEach { id ->
            noteDao.getNoteById(id)?.note?.let { n ->
                noteDao.updateNote(n.copy(isTrashed = false, trashedAt = null, updatedAt = now))
            }
        }
        refreshWidgets()
    }

    suspend fun restoreAllTrash() {
        noteDao.restoreAllTrash()
        refreshWidgets()
    }

    suspend fun deletePermanently(ids: List<Long>) {
        ids.forEach { id ->
            val details = noteDao.getNoteById(id)
            details?.attachments?.forEach { att ->
                runCatching { File(att.filePath).delete() }
            }
            details?.reminders?.forEach { rem ->
                ReminderScheduler.cancel(context, rem.id)
            }
            noteDao.deleteNotePermanently(id)
        }
        refreshWidgets()
    }

    suspend fun emptyTrash() {
        val trashed = noteDao.getAllNotesSnapshot().filter { it.note.isTrashed }
        trashed.forEach { details ->
            details.attachments.forEach { att ->
                runCatching { File(att.filePath).delete() }
            }
            details.reminders.forEach { rem ->
                ReminderScheduler.cancel(context, rem.id)
            }
        }
        noteDao.emptyTrash()
        refreshWidgets()
    }

    suspend fun purgeExpiredTrash(retentionDays: Int) {
        if (retentionDays <= 0) return
        val cutoff = System.currentTimeMillis() - retentionDays * 86_400_000L
        val expired = noteDao.getAllNotesSnapshot().filter {
            it.note.isTrashed && (it.note.trashedAt ?: Long.MAX_VALUE) < cutoff
        }
        expired.forEach { details ->
            details.attachments.forEach { att ->
                runCatching { File(att.filePath).delete() }
            }
        }
        noteDao.purgeExpiredTrash(cutoff)
    }

    suspend fun duplicateNote(noteId: Long): Long? {
        val src = noteDao.getNoteById(noteId) ?: return null
        val payload = if (src.note.isLocked) decryptLockedNote(src.note) else null
        val now = System.currentTimeMillis()
        val copyTitle = if (src.note.isLocked) {
            (payload?.title ?: "Locked Note") + " (Copy)"
        } else {
            if (src.note.title.isBlank()) "Untitled (Copy)" else "${src.note.title} (Copy)"
        }
        val copyNote = src.note.copy(
            id = 0,
            title = if (src.note.isLocked) "" else copyTitle,
            content = if (src.note.isLocked) "" else src.note.content,
            encryptedBlob = if (src.note.isLocked && payload != null) {
                CryptoManager.encryptPayload(payload.copy(title = copyTitle))
            } else null,
            isPinned = false,
            createdAt = now,
            updatedAt = now
        )
        val newId = noteDao.insertNote(copyNote)
        if (!src.note.isLocked && src.checklistItems.isNotEmpty()) {
            noteDao.insertChecklistItems(
                src.checklistItems.map { it.copy(id = 0, noteId = newId) }
            )
        }
        src.tags.forEach { tag ->
            tagDao.insertNoteTagRef(NoteTagCrossRef(noteId = newId, tagId = tag.id))
        }
        refreshWidgets()
        return newId
    }

    suspend fun moveToFolder(ids: List<Long>, folderId: Long?) {
        if (ids.isEmpty()) return
        noteDao.moveToFolderForIds(ids, folderId)
        refreshWidgets()
    }

    // Attachments
    suspend fun addAttachment(attachment: AttachmentEntity): Long {
        val note = noteDao.getNoteById(attachment.noteId)?.note
        val finalAtt = if (note?.isLocked == true && !attachment.isEncrypted) {
            val f = File(attachment.filePath)
            val encrypted = CryptoManager.encryptFileInPlace(f)
            attachment.copy(
                isEncrypted = encrypted,
                extractedText = if (attachment.extractedText.isNotBlank()) CryptoManager.encryptString(attachment.extractedText) else "",
                drawingDataJson = if (attachment.drawingDataJson.isNotBlank()) CryptoManager.encryptString(attachment.drawingDataJson) else ""
            )
        } else attachment
        val id = noteDao.insertAttachment(finalAtt)
        note?.let { noteDao.updateNote(it.copy(updatedAt = System.currentTimeMillis())) }
        refreshWidgets()
        return id
    }

    suspend fun updateDrawingAttachment(
        existing: AttachmentEntity,
        renderedPlainFile: File,
        drawingDataJson: String
    ): AttachmentEntity {
        val note = noteDao.getNoteById(existing.noteId)?.note
        val shouldEncrypt = existing.isEncrypted || (note?.isLocked == true)
        val targetFile = File(existing.filePath)
        if (renderedPlainFile.absolutePath != targetFile.absolutePath) {
            renderedPlainFile.copyTo(targetFile, overwrite = true)
            renderedPlainFile.delete()
        }
        val encryptedOk = if (shouldEncrypt) CryptoManager.encryptFileInPlace(targetFile) else false
        val storedDrawingJson = if (encryptedOk && drawingDataJson.isNotBlank()) {
            CryptoManager.encryptString(drawingDataJson)
        } else {
            drawingDataJson
        }
        val updated = existing.copy(
            sizeBytes = targetFile.length(),
            drawingDataJson = storedDrawingJson,
            isEncrypted = encryptedOk
        )
        noteDao.updateAttachment(updated)
        clearDecryptedPreviewCache(existing)
        note?.let { noteDao.updateNote(it.copy(updatedAt = System.currentTimeMillis())) }
        refreshWidgets()
        return updated
    }

    fun getDecryptedDrawingJson(attachment: AttachmentEntity): String {
        if (attachment.drawingDataJson.isBlank()) return ""
        return if (attachment.isEncrypted) {
            CryptoManager.decryptString(attachment.drawingDataJson).orEmpty()
        } else {
            attachment.drawingDataJson
        }
    }

    suspend fun renameAttachment(attachment: AttachmentEntity, newName: String) {
        noteDao.updateAttachment(attachment.copy(displayName = newName.trim()))
    }

    suspend fun updateAttachmentExtractedText(attachment: AttachmentEntity, text: String) {
        val value = if (attachment.isEncrypted && text.isNotBlank()) CryptoManager.encryptString(text) else text
        noteDao.updateAttachment(attachment.copy(extractedText = value))
    }

    suspend fun removeAttachment(attachment: AttachmentEntity) {
        clearDecryptedPreviewCache(attachment)
        runCatching { File(attachment.filePath).delete() }
        noteDao.deleteAttachmentById(attachment.id)
    }

    fun clearDecryptedPreviewCache(attachment: AttachmentEntity) {
        val src = File(attachment.filePath)
        val cacheDir = File(context.cacheDir, "unlocked_preview")
        val ext = src.extension.ifBlank { "bin" }
        runCatching { File(cacheDir, "dec_${attachment.id}_${src.nameWithoutExtension}.$ext").delete() }
    }

    fun getDecryptedAttachmentTempFile(attachment: AttachmentEntity): File? {
        val src = File(attachment.filePath)
        if (!src.exists()) return null
        if (!attachment.isEncrypted) return src
        val plainBytes = CryptoManager.decryptBytes(src.readBytes()) ?: return null
        val cacheDir = File(context.cacheDir, "unlocked_preview").apply { mkdirs() }
        val ext = src.extension.ifBlank { "bin" }
        val tmp = File(cacheDir, "dec_${attachment.id}_${src.nameWithoutExtension}.$ext")
        tmp.writeBytes(plainBytes)
        return tmp
    }

    // Folders
    suspend fun createFolder(
        name: String,
        iconName: String = "FOLDER",
        parentFolderId: Long? = null,
        isPinned: Boolean = false,
        isLocked: Boolean = false
    ): Long {
        val existing = folderDao.getAllFoldersSnapshot()
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val now = System.currentTimeMillis()
        return folderDao.insertFolder(
            FolderEntity(
                name = name.trim(),
                iconName = iconName,
                parentFolderId = parentFolderId,
                sortOrder = nextOrder,
                isPinned = isPinned,
                isLocked = isLocked,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateFolder(folder: FolderEntity) {
        folderDao.updateFolder(folder.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteFolder(folder: FolderEntity) {
        folderDao.reparentSubfolders(folder.id, folder.parentFolderId)
        folderDao.detachNotesFromFolder(folder.id)
        folderDao.deleteFolderById(folder.id)
        refreshWidgets()
    }

    suspend fun reorderFolders(orderedIds: List<Long>) {
        val all = folderDao.getAllFoldersSnapshot().associateBy { it.id }
        orderedIds.forEachIndexed { idx, id ->
            all[id]?.let { folderDao.updateFolder(it.copy(sortOrder = idx)) }
        }
    }

    // Tags
    suspend fun ensureTag(rawName: String): Long {
        val normalized = rawName.trim().removePrefix("#").lowercase()
        if (normalized.isBlank()) return -1L
        val existing = tagDao.getTagByName(normalized)
        if (existing != null) return existing.id
        val inserted = tagDao.insertTag(TagEntity(name = normalized))
        return if (inserted > 0) inserted else tagDao.getTagByName(normalized)?.id ?: -1L
    }

    suspend fun addTagToNote(noteId: Long, rawTagName: String) {
        val tagId = ensureTag(rawTagName)
        if (tagId > 0) {
            tagDao.insertNoteTagRef(NoteTagCrossRef(noteId = noteId, tagId = tagId))
        }
    }

    suspend fun addTagToNotes(noteIds: List<Long>, rawTagName: String) {
        val tagId = ensureTag(rawTagName)
        if (tagId > 0) {
            noteIds.forEach { nId ->
                tagDao.insertNoteTagRef(NoteTagCrossRef(noteId = nId, tagId = tagId))
            }
        }
    }

    suspend fun removeTagFromNote(noteId: Long, tagId: Long) {
        tagDao.deleteNoteTagRef(noteId, tagId)
    }

    suspend fun renameTag(tag: TagEntity, newName: String) {
        val normalized = newName.trim().removePrefix("#").lowercase()
        if (normalized.isBlank()) return
        val duplicate = tagDao.getTagByName(normalized)
        if (duplicate != null && duplicate.id != tag.id) {
            mergeTags(sourceTag = tag, targetTag = duplicate)
        } else {
            tagDao.updateTag(tag.copy(name = normalized))
        }
    }

    suspend fun deleteTag(tagId: Long) {
        tagDao.deleteTagById(tagId)
    }

    suspend fun mergeTags(sourceTag: TagEntity, targetTag: TagEntity) {
        if (sourceTag.id == targetTag.id) return
        val noteIds = tagDao.getNoteIdsForTag(sourceTag.id)
        noteIds.forEach { nId ->
            tagDao.insertNoteTagRef(NoteTagCrossRef(noteId = nId, tagId = targetTag.id))
        }
        tagDao.deleteTagById(sourceTag.id)
    }

    // Reminders
    suspend fun upsertReminder(
        noteId: Long,
        title: String,
        triggerAtMillis: Long,
        repeatInterval: RepeatInterval = RepeatInterval.NONE,
        customRepeatDays: Int = 1,
        existingId: Long = 0L
    ): Long {
        val entity = ReminderEntity(
            id = existingId,
            noteId = noteId,
            title = title,
            triggerAtMillis = triggerAtMillis,
            repeatInterval = repeatInterval.name,
            customRepeatDays = customRepeatDays.coerceAtLeast(1),
            isCompleted = false,
            snoozedUntilMillis = null
        )
        val id = reminderDao.insertReminder(entity)
        val saved = entity.copy(id = id)
        ReminderScheduler.schedule(context, saved)
        refreshWidgets()
        return id
    }

    suspend fun completeReminder(reminderId: Long, completed: Boolean) {
        val rem = reminderDao.getReminderById(reminderId) ?: return
        val repeat = runCatching { RepeatInterval.valueOf(rem.repeatInterval) }.getOrDefault(RepeatInterval.NONE)
        if (completed && repeat != RepeatInterval.NONE) {
            // Reschedule next occurrence automatically for recurring reminders
            val nextTime = computeNextOccurrence(rem.triggerAtMillis, repeat, rem.customRepeatDays)
            val updated = rem.copy(triggerAtMillis = nextTime, isCompleted = false, snoozedUntilMillis = null)
            reminderDao.updateReminder(updated)
            ReminderScheduler.schedule(context, updated)
        } else {
            reminderDao.updateReminder(rem.copy(isCompleted = completed, snoozedUntilMillis = null))
            if (completed) {
                ReminderScheduler.cancel(context, rem.id)
            } else {
                ReminderScheduler.schedule(context, rem)
            }
        }
        refreshWidgets()
    }

    suspend fun snoozeReminder(reminderId: Long, minutes: Int) {
        val rem = reminderDao.getReminderById(reminderId) ?: return
        val nextAt = System.currentTimeMillis() + minutes * 60_000L
        val updated = rem.copy(triggerAtMillis = nextAt, snoozedUntilMillis = nextAt, isCompleted = false)
        reminderDao.updateReminder(updated)
        ReminderScheduler.schedule(context, updated)
        refreshWidgets()
    }

    suspend fun deleteReminder(reminderId: Long) {
        ReminderScheduler.cancel(context, reminderId)
        reminderDao.deleteReminderById(reminderId)
        refreshWidgets()
    }

    suspend fun rescheduleAllPendingReminders() {
        val pending = reminderDao.getPendingReminders()
        pending.forEach { rem ->
            ReminderScheduler.schedule(context, rem)
        }
    }

    private fun computeNextOccurrence(currentMillis: Long, repeat: RepeatInterval, customDays: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = maxOf(currentMillis, System.currentTimeMillis()) }
        when (repeat) {
            RepeatInterval.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RepeatInterval.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RepeatInterval.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RepeatInterval.CUSTOM_DAYS -> cal.add(Calendar.DAY_OF_YEAR, customDays.coerceAtLeast(1))
            RepeatInterval.NONE -> Unit
        }
        return cal.timeInMillis
    }

    fun calculateStorageUsageBytes(): StorageBreakdown {
        val dbFile = context.getDatabasePath("notenode.db")
        val dbBytes = (dbFile?.length() ?: 0L) +
            (context.getDatabasePath("notenode.db-wal")?.length() ?: 0L)
        val attachDir = File(context.filesDir, "attachments")
        var images = 0L
        var audio = 0L
        var drawings = 0L
        var docs = 0L
        attachDir.walkTopDown().filter { it.isFile }.forEach { f ->
            val name = f.name.lowercase()
            when {
                name.startsWith("draw_") -> drawings += f.length()
                name.endsWith(".m4a") || name.endsWith(".mp3") || name.endsWith(".wav") || name.startsWith("voice_") -> audio += f.length()
                name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png") || name.endsWith(".webp") || name.startsWith("img_") -> images += f.length()
                else -> docs += f.length()
            }
        }
        return StorageBreakdown(
            databaseBytes = dbBytes,
            imagesBytes = images,
            audioBytes = audio,
            drawingsBytes = drawings,
            documentsBytes = docs
        )
    }

    fun refreshWidgets() {
        WidgetUpdater.refreshAll(context)
    }
}

data class StorageBreakdown(
    val databaseBytes: Long,
    val imagesBytes: Long,
    val audioBytes: Long,
    val drawingsBytes: Long,
    val documentsBytes: Long
) {
    val totalBytes: Long get() = databaseBytes + imagesBytes + audioBytes + drawingsBytes + documentsBytes
}
