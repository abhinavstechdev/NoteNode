package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Transaction
    @Query("SELECT * FROM notes WHERE isTrashed = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeActiveNotes(): Flow<List<NoteWithDetails>>

    @Transaction
    @Query("SELECT * FROM notes WHERE isTrashed = 1 ORDER BY trashedAt DESC")
    fun observeTrashedNotes(): Flow<List<NoteWithDetails>>

    @Transaction
    @Query("SELECT * FROM notes WHERE isArchived = 1 AND isTrashed = 0 ORDER BY updatedAt DESC")
    fun observeArchivedNotes(): Flow<List<NoteWithDetails>>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :noteId")
    fun observeNoteById(noteId: Long): Flow<NoteWithDetails?>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :noteId")
    suspend fun getNoteById(noteId: Long): NoteWithDetails?

    @Transaction
    @Query("SELECT * FROM notes")
    suspend fun getAllNotesSnapshot(): List<NoteWithDetails>

    @Query("SELECT * FROM notes WHERE isPinned = 1 AND isArchived = 0 AND isTrashed = 0 ORDER BY updatedAt DESC")
    suspend fun getPinnedNotesSnapshot(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE isArchived = 0 AND isTrashed = 0 ORDER BY updatedAt DESC LIMIT :limit")
    suspend fun getRecentNotesSnapshot(limit: Int): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNotePermanently(noteId: Long)

    @Query("DELETE FROM notes WHERE isTrashed = 1")
    suspend fun emptyTrash()

    @Query("DELETE FROM notes WHERE isTrashed = 1 AND trashedAt IS NOT NULL AND trashedAt < :cutoffMillis")
    suspend fun purgeExpiredTrash(cutoffMillis: Long)

    @Query("UPDATE notes SET isTrashed = 0, trashedAt = NULL, updatedAt = :now WHERE isTrashed = 1")
    suspend fun restoreAllTrash(now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isPinned = :pinned, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setPinnedForIds(ids: List<Long>, pinned: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isArchived = :archived, isPinned = 0, updatedAt = :now WHERE id IN (:ids)")
    suspend fun setArchivedForIds(ids: List<Long>, archived: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET isTrashed = 1, trashedAt = :now, isPinned = 0 WHERE id IN (:ids)")
    suspend fun moveToTrashForIds(ids: List<Long>, now: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET folderId = :folderId, updatedAt = :now WHERE id IN (:ids)")
    suspend fun moveToFolderForIds(ids: List<Long>, folderId: Long?, now: Long = System.currentTimeMillis())

    // Checklist items
    @Query("SELECT * FROM checklist_items WHERE noteId = :noteId ORDER BY position ASC")
    suspend fun getChecklistItems(noteId: Long): List<ChecklistItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChecklistItems(items: List<ChecklistItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChecklistItem(item: ChecklistItemEntity): Long

    @Update
    suspend fun updateChecklistItem(item: ChecklistItemEntity)

    @Query("DELETE FROM checklist_items WHERE noteId = :noteId")
    suspend fun deleteChecklistItemsForNote(noteId: Long)

    @Query("DELETE FROM checklist_items WHERE id = :itemId")
    suspend fun deleteChecklistItem(itemId: Long)

    // Attachments
    @Query("SELECT * FROM attachments ORDER BY createdAt DESC")
    fun observeAllAttachments(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE noteId = :noteId ORDER BY createdAt ASC")
    suspend fun getAttachmentsForNote(noteId: Long): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(attachment: AttachmentEntity): Long

    @Update
    suspend fun updateAttachment(attachment: AttachmentEntity)

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteAttachmentById(id: Long)

    // Versions
    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY savedAt DESC LIMIT 30")
    fun observeVersionsForNote(noteId: Long): Flow<List<NoteVersionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(version: NoteVersionEntity): Long

    @Query("DELETE FROM note_versions WHERE noteId = :noteId AND id NOT IN (SELECT id FROM note_versions WHERE noteId = :noteId ORDER BY savedAt DESC LIMIT 30)")
    suspend fun trimVersions(noteId: Long)
}

@Dao
interface FolderDao {
    @Query(
        """
        SELECT folders.*,
               (SELECT COUNT(*) FROM notes WHERE notes.folderId = folders.id AND notes.isTrashed = 0 AND notes.isArchived = 0) AS noteCount
        FROM folders
        ORDER BY folders.isPinned DESC, folders.sortOrder ASC, folders.name ASC
        """
    )
    fun observeFoldersWithCount(): Flow<List<FolderWithCount>>

    @Query("SELECT * FROM folders ORDER BY isPinned DESC, sortOrder ASC, name ASC")
    suspend fun getAllFoldersSnapshot(): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :folderId")
    suspend fun getFolderById(folderId: Long): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Update
    suspend fun updateFolder(folder: FolderEntity)

    @Query("UPDATE notes SET folderId = NULL WHERE folderId = :folderId")
    suspend fun detachNotesFromFolder(folderId: Long)

    @Query("UPDATE folders SET parentFolderId = :newParentId WHERE parentFolderId = :folderId")
    suspend fun reparentSubfolders(folderId: Long, newParentId: Long?)

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolderById(folderId: Long)
}

@Dao
interface TagDao {
    @Query(
        """
        SELECT tags.*,
               (SELECT COUNT(*) FROM note_tag_cross_ref
                INNER JOIN notes ON notes.id = note_tag_cross_ref.noteId
                WHERE note_tag_cross_ref.tagId = tags.id AND notes.isTrashed = 0) AS noteCount
        FROM tags
        ORDER BY tags.name ASC
        """
    )
    fun observeTagsWithCount(): Flow<List<TagWithCount>>

    @Query("SELECT * FROM tags ORDER BY name ASC")
    suspend fun getAllTagsSnapshot(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getTagByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Update
    suspend fun updateTag(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTagById(tagId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNoteTagRef(ref: NoteTagCrossRef)

    @Query("DELETE FROM note_tag_cross_ref WHERE noteId = :noteId AND tagId = :tagId")
    suspend fun deleteNoteTagRef(noteId: Long, tagId: Long)

    @Query("DELETE FROM note_tag_cross_ref WHERE noteId = :noteId")
    suspend fun clearTagsForNote(noteId: Long)

    @Query("SELECT noteId FROM note_tag_cross_ref WHERE tagId = :tagId")
    suspend fun getNoteIdsForTag(tagId: Long): List<Long>

    @Query("SELECT * FROM note_tag_cross_ref")
    suspend fun getAllCrossRefs(): List<NoteTagCrossRef>
}

@Dao
interface ReminderDao {
    @Query(
        """
        SELECT reminders.*,
               notes.title AS noteTitle,
               notes.isLocked AS noteIsLocked,
               notes.isTrashed AS noteIsTrashed
        FROM reminders
        INNER JOIN notes ON notes.id = reminders.noteId
        WHERE notes.isTrashed = 0
        ORDER BY reminders.isCompleted ASC, reminders.triggerAtMillis ASC
        """
    )
    fun observeRemindersWithNote(): Flow<List<ReminderWithNote>>

    @Query("SELECT * FROM reminders WHERE isCompleted = 0")
    suspend fun getPendingReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAllRemindersSnapshot(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getReminderById(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Delete
    suspend fun deleteReminder(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminderById(id: Long)
}
