package com.example.data.backup

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.local.AttachmentEntity
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.FolderDao
import com.example.data.local.FolderEntity
import com.example.data.local.NoteDao
import com.example.data.local.NoteEntity
import com.example.data.local.NoteTagCrossRef
import com.example.data.local.NoteType
import com.example.data.local.NoteWithDetails
import com.example.data.local.ReminderDao
import com.example.data.local.ReminderEntity
import com.example.data.local.TagDao
import com.example.data.local.TagEntity
import com.example.security.CryptoManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    TXT("txt", "text/plain", "Plain Text (.txt)"),
    MARKDOWN("md", "text/markdown", "Markdown (.md)"),
    HTML("html", "text/html", "HTML (.html)"),
    PDF("pdf", "application/pdf", "PDF Document (.pdf)")
}

data class ImportResult(
    val notesImported: Int,
    val duplicatesSkipped: Int,
    val foldersImported: Int,
    val tagsImported: Int
)

class BackupExportManager(
    private val context: Context,
    private val noteDao: NoteDao,
    private val folderDao: FolderDao,
    private val tagDao: TagDao,
    private val reminderDao: ReminderDao
) {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    fun formatNoteAsText(note: NoteWithDetails): String {
        val (title, content, checklist) = resolvePlainContent(note)
        return buildString {
            if (title.isNotBlank()) appendLine(title)
            appendLine("Updated: ${dateFormat.format(Date(note.note.updatedAt))}")
            if (note.tags.isNotEmpty()) {
                appendLine(note.tags.joinToString(" ") { "#${it.name}" })
            }
            appendLine()
            if (checklist.isNotEmpty()) {
                checklist.sortedBy { it.position }.forEach { item ->
                    val indent = "  ".repeat(item.indentLevel)
                    val box = if (item.isChecked) "[x]" else "[ ]"
                    appendLine("$indent$box ${item.text}")
                }
                if (content.isNotBlank()) appendLine()
            }
            if (content.isNotBlank()) appendLine(content)
        }.trimEnd()
    }

    fun formatNoteAsMarkdown(note: NoteWithDetails): String {
        val (title, content, checklist) = resolvePlainContent(note)
        return buildString {
            appendLine("# ${title.ifBlank { "Untitled Note" }}")
            appendLine()
            appendLine("> Updated: ${dateFormat.format(Date(note.note.updatedAt))}")
            if (note.tags.isNotEmpty()) {
                appendLine("> Tags: ${note.tags.joinToString(" ") { "`#${it.name}`" }}")
            }
            appendLine()
            if (checklist.isNotEmpty()) {
                checklist.sortedBy { it.position }.forEach { item ->
                    val indent = "  ".repeat(item.indentLevel)
                    val mark = if (item.isChecked) "- [x]" else "- [ ]"
                    appendLine("$indent$mark ${item.text}")
                }
                appendLine()
            }
            if (content.isNotBlank()) appendLine(content)
        }.trimEnd()
    }

    fun formatNotesAsHtml(notes: List<NoteWithDetails>, heading: String = "NoteNode Export"): String {
        return buildString {
            appendLine("<!DOCTYPE html><html><head><meta charset=\"utf-8\">")
            appendLine("<title>${escapeHtml(heading)}</title>")
            appendLine("<style>body{background:#000;color:#fff;font-family:sans-serif;max-width:760px;margin:32px auto;padding:0 16px;} .card{background:#0D0D0D;border:1px solid #242424;border-radius:14px;padding:20px;margin-bottom:20px;} .meta{color:#888;font-family:monospace;font-size:12px;} .done{text-decoration:line-through;color:#777;} .accent{color:#E31B23;}</style>")
            appendLine("</head><body>")
            appendLine("<h1>${escapeHtml(heading)}<span class=\"accent\">.</span></h1>")
            notes.forEach { n ->
                val (title, content, checklist) = resolvePlainContent(n)
                appendLine("<div class=\"card\">")
                appendLine("<h2>${escapeHtml(title.ifBlank { "Untitled" })}</h2>")
                appendLine("<p class=\"meta\">${dateFormat.format(Date(n.note.updatedAt))}</p>")
                if (checklist.isNotEmpty()) {
                    appendLine("<ul>")
                    checklist.sortedBy { it.position }.forEach { c ->
                        val cls = if (c.isChecked) " class=\"done\"" else ""
                        val box = if (c.isChecked) "&#9745;" else "&#9744;"
                        appendLine("<li$cls>$box ${escapeHtml(c.text)}</li>")
                    }
                    appendLine("</ul>")
                }
                if (content.isNotBlank()) {
                    appendLine("<p>${escapeHtml(content).replace("\n", "<br>")}</p>")
                }
                appendLine("</div>")
            }
            appendLine("</body></html>")
        }
    }

    fun writeNotesExportToUri(notes: List<NoteWithDetails>, format: ExportFormat, destUri: Uri, heading: String = "NoteNode Export"): Boolean {
        return try {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                when (format) {
                    ExportFormat.TXT -> {
                        val body = notes.joinToString("\n\n----------------------------------------\n\n") { formatNoteAsText(it) }
                        out.write(body.toByteArray(Charsets.UTF_8))
                    }
                    ExportFormat.MARKDOWN -> {
                        val body = notes.joinToString("\n\n---\n\n") { formatNoteAsMarkdown(it) }
                        out.write(body.toByteArray(Charsets.UTF_8))
                    }
                    ExportFormat.HTML -> {
                        out.write(formatNotesAsHtml(notes, heading).toByteArray(Charsets.UTF_8))
                    }
                    ExportFormat.PDF -> {
                        val doc = buildPdfDocument(notes)
                        doc.writeTo(out)
                        doc.close()
                    }
                }
            } != null
        } catch (_: Exception) {
            false
        }
    }

    fun exportNotesToTempFile(notes: List<NoteWithDetails>, format: ExportFormat, fileNameBase: String): File? {
        return try {
            val dir = File(context.filesDir, "exports").apply { mkdirs() }
            val safeName = fileNameBase.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "notenode_export" }
            val file = File(dir, "$safeName.${format.extension}")
            file.outputStream().use { out ->
                when (format) {
                    ExportFormat.TXT -> out.write(notes.joinToString("\n\n---\n\n") { formatNoteAsText(it) }.toByteArray())
                    ExportFormat.MARKDOWN -> out.write(notes.joinToString("\n\n---\n\n") { formatNoteAsMarkdown(it) }.toByteArray())
                    ExportFormat.HTML -> out.write(formatNotesAsHtml(notes, fileNameBase).toByteArray())
                    ExportFormat.PDF -> {
                        val doc = buildPdfDocument(notes)
                        doc.writeTo(out)
                        doc.close()
                    }
                }
            }
            file
        } catch (_: Exception) {
            null
        }
    }

    private fun buildPdfDocument(notes: List<NoteWithDetails>): PdfDocument {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44
        val contentWidth = pageWidth - margin * 2

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 18f
            isFakeBoldText = true
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 11.5f
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 9.5f
        }

        notes.forEachIndexed { idx, note ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            var y = margin.toFloat()

            val (title, content, checklist) = resolvePlainContent(note)
            canvas.drawText(title.ifBlank { "Untitled Note" }, margin.toFloat(), y + 18f, titlePaint)
            y += 28f
            canvas.drawText(dateFormat.format(Date(note.note.updatedAt)), margin.toFloat(), y + 10f, metaPaint)
            y += 24f

            val fullText = buildString {
                checklist.sortedBy { it.position }.forEach {
                    appendLine("${if (it.isChecked) "[x]" else "[ ]"} ${it.text}")
                }
                if (checklist.isNotEmpty() && content.isNotBlank()) appendLine()
                append(content)
            }

            if (fullText.isNotBlank()) {
                val layout = StaticLayout.Builder.obtain(fullText, 0, fullText.length, bodyPaint, contentWidth)
                    .setLineSpacing(4f, 1.15f)
                    .build()
                canvas.save()
                canvas.translate(margin.toFloat(), y)
                layout.draw(canvas)
                canvas.restore()
            }
            doc.finishPage(page)
        }
        return doc
    }

    suspend fun createFullBackupBytes(password: String?): ByteArray {
        val allNotes = noteDao.getAllNotesSnapshot()
        val allFolders = folderDao.getAllFoldersSnapshot()
        val allTags = tagDao.getAllTagsSnapshot()
        val allCrossRefs = tagDao.getAllCrossRefs()
        val allReminders = reminderDao.getAllRemindersSnapshot()

        val root = JSONObject().apply {
            put("formatVersion", 1)
            put("app", "NoteNode")
            put("exportedAt", System.currentTimeMillis())

            put("folders", JSONArray().apply {
                allFolders.forEach { f ->
                    put(JSONObject().apply {
                        put("id", f.id)
                        put("name", f.name)
                        put("iconName", f.iconName)
                        put("parentFolderId", f.parentFolderId ?: JSONObject.NULL)
                        put("sortOrder", f.sortOrder)
                        put("isPinned", f.isPinned)
                        put("isLocked", f.isLocked)
                        put("createdAt", f.createdAt)
                        put("updatedAt", f.updatedAt)
                    })
                }
            })

            put("tags", JSONArray().apply {
                allTags.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("name", t.name)
                        put("createdAt", t.createdAt)
                    })
                }
            })

            put("noteTags", JSONArray().apply {
                allCrossRefs.forEach { r ->
                    put(JSONObject().apply {
                        put("noteId", r.noteId)
                        put("tagId", r.tagId)
                    })
                }
            })

            put("reminders", JSONArray().apply {
                allReminders.forEach { rem ->
                    put(JSONObject().apply {
                        put("noteId", rem.noteId)
                        put("title", rem.title)
                        put("triggerAtMillis", rem.triggerAtMillis)
                        put("repeatInterval", rem.repeatInterval)
                        put("customRepeatDays", rem.customRepeatDays)
                        put("isCompleted", rem.isCompleted)
                        put("createdAt", rem.createdAt)
                    })
                }
            })

            put("notes", JSONArray().apply {
                allNotes.forEach { details ->
                    val (plainTitle, plainContent, plainChecklist) = resolvePlainContent(details)
                    put(JSONObject().apply {
                        put("id", details.note.id)
                        put("title", plainTitle)
                        put("content", plainContent)
                        put("noteType", details.note.noteType)
                        put("folderId", details.note.folderId ?: JSONObject.NULL)
                        put("isPinned", details.note.isPinned)
                        put("isArchived", details.note.isArchived)
                        put("isTrashed", details.note.isTrashed)
                        put("trashedAt", details.note.trashedAt ?: JSONObject.NULL)
                        put("isLocked", details.note.isLocked)
                        put("cardColorHex", details.note.cardColorHex)
                        put("isMarkdownMode", details.note.isMarkdownMode)
                        put("textAlignment", details.note.textAlignment)
                        put("createdAt", details.note.createdAt)
                        put("updatedAt", details.note.updatedAt)
                        put("checklist", JSONArray().apply {
                            plainChecklist.forEach { c ->
                                put(JSONObject().apply {
                                    put("text", c.text)
                                    put("isChecked", c.isChecked)
                                    put("position", c.position)
                                    put("indentLevel", c.indentLevel)
                                })
                            }
                        })
                        put("attachments", JSONArray().apply {
                            details.attachments.forEach { att ->
                                put(JSONObject().apply {
                                    put("type", att.type)
                                    put("archiveEntry", "attachments/${details.note.id}_${File(att.filePath).name}")
                                    put("displayName", att.displayName)
                                    put("mimeType", att.mimeType)
                                    put("sizeBytes", att.sizeBytes)
                                    put("durationMs", att.durationMs)
                                    put("waveformJson", att.waveformJson)
                                    put("extractedText", if (att.isEncrypted && att.extractedText.isNotBlank()) {
                                        CryptoManager.decryptString(att.extractedText) ?: ""
                                    } else att.extractedText)
                                    put("drawingDataJson", if (att.isEncrypted && att.drawingDataJson.isNotBlank()) {
                                        CryptoManager.decryptString(att.drawingDataJson) ?: ""
                                    } else att.drawingDataJson)
                                    put("createdAt", att.createdAt)
                                })
                            }
                        })
                    })
                }
            })
        }

        val zipStream = ByteArrayOutputStream()
        ZipOutputStream(zipStream).use { zip ->
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(root.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            allNotes.forEach { details ->
                details.attachments.forEach { att ->
                    val src = File(att.filePath)
                    if (src.exists()) {
                        val bytes = if (att.isEncrypted) CryptoManager.decryptBytes(src.readBytes()) else src.readBytes()
                        if (bytes != null) {
                            zip.putNextEntry(ZipEntry("attachments/${details.note.id}_${src.name}"))
                            zip.write(bytes)
                            zip.closeEntry()
                        }
                    }
                }
            }
        }
        val rawZip = zipStream.toByteArray()
        return if (!password.isNullOrBlank()) {
            CryptoManager.encryptWithPassword(rawZip, password)
        } else {
            rawZip
        }
    }

    suspend fun createLocalAutoBackup(): File? {
        return try {
            val dir = File(context.filesDir, "backups").apply { mkdirs() }
            val bytes = createFullBackupBytes(password = null)
            val file = File(dir, "notenode_auto_backup.notenode")
            file.writeBytes(bytes)
            file
        } catch (_: Exception) {
            null
        }
    }

    suspend fun restoreBackupFromBytes(rawBytes: ByteArray, password: String?): Result<ImportResult> {
        return try {
            val zipBytes = if (CryptoManager.isPasswordEncryptedPackage(rawBytes)) {
                if (password.isNullOrBlank()) {
                    return Result.failure(IllegalArgumentException("Password required to decrypt backup"))
                }
                CryptoManager.decryptWithPassword(rawBytes, password)
                    ?: return Result.failure(IllegalArgumentException("Incorrect backup password"))
            } else {
                rawBytes
            }

            var backupJsonText: String? = null
            val attachmentFiles = mutableMapOf<String, ByteArray>()

            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name
                        if (name == "backup.json") {
                            backupJsonText = zis.readBytes().toString(Charsets.UTF_8)
                        } else if (name.startsWith("attachments/") && !name.contains("..")) {
                            attachmentFiles[name] = zis.readBytes()
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val json = JSONObject(backupJsonText ?: return Result.failure(IllegalStateException("Invalid backup archive")))
            val existingNotes = noteDao.getAllNotesSnapshot()
            val existingKeys = existingNotes.map { "${it.note.createdAt}_${it.note.title}" }.toMutableSet()

            val folderIdMap = mutableMapOf<Long, Long>()
            var foldersImported = 0
            val existingFolders = folderDao.getAllFoldersSnapshot()
            val foldersArr = json.optJSONArray("folders") ?: JSONArray()
            for (i in 0 until foldersArr.length()) {
                val f = foldersArr.getJSONObject(i)
                val oldId = f.getLong("id")
                val name = f.getString("name")
                val match = existingFolders.firstOrNull { it.name.equals(name, ignoreCase = true) }
                if (match != null) {
                    folderIdMap[oldId] = match.id
                } else {
                    val newId = folderDao.insertFolder(
                        FolderEntity(
                            name = name,
                            iconName = f.optString("iconName", "FOLDER"),
                            sortOrder = f.optInt("sortOrder", i),
                            isPinned = f.optBoolean("isPinned", false),
                            isLocked = f.optBoolean("isLocked", false),
                            createdAt = f.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = f.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                    folderIdMap[oldId] = newId
                    foldersImported++
                }
            }

            val tagIdMap = mutableMapOf<Long, Long>()
            var tagsImported = 0
            val tagsArr = json.optJSONArray("tags") ?: JSONArray()
            for (i in 0 until tagsArr.length()) {
                val t = tagsArr.getJSONObject(i)
                val oldId = t.getLong("id")
                val name = t.getString("name").trim().lowercase()
                val existing = tagDao.getTagByName(name)
                if (existing != null) {
                    tagIdMap[oldId] = existing.id
                } else {
                    val newId = tagDao.insertTag(TagEntity(name = name, createdAt = t.optLong("createdAt", System.currentTimeMillis())))
                    if (newId > 0) {
                        tagIdMap[oldId] = newId
                        tagsImported++
                    }
                }
            }

            val noteIdMap = mutableMapOf<Long, Long>()
            var notesImported = 0
            var duplicatesSkipped = 0
            val attachDir = File(context.filesDir, "attachments").apply { mkdirs() }

            val notesArr = json.optJSONArray("notes") ?: JSONArray()
            for (i in 0 until notesArr.length()) {
                val n = notesArr.getJSONObject(i)
                val oldId = n.getLong("id")
                val title = n.optString("title", "")
                val content = n.optString("content", "")
                val createdAt = n.optLong("createdAt", System.currentTimeMillis())
                val dedupeKey = "${createdAt}_$title"
                if (existingKeys.contains(dedupeKey)) {
                    duplicatesSkipped++
                    continue
                }
                existingKeys.add(dedupeKey)

                val isLocked = n.optBoolean("isLocked", false)
                val checklistArr = n.optJSONArray("checklist") ?: JSONArray()
                val checklistEntries = buildList {
                    for (j in 0 until checklistArr.length()) {
                        val c = checklistArr.getJSONObject(j)
                        add(
                            ChecklistItemEntity(
                                noteId = 0,
                                text = c.optString("text", ""),
                                isChecked = c.optBoolean("isChecked", false),
                                position = c.optInt("position", j),
                                indentLevel = c.optInt("indentLevel", 0)
                            )
                        )
                    }
                }

                val oldFolderId = if (n.isNull("folderId")) null else n.optLong("folderId")
                val mappedFolderId = oldFolderId?.let { folderIdMap[it] }

                val encryptedBlob = if (isLocked) {
                    CryptoManager.encryptPayload(
                        com.example.security.LockedNotePayload(
                            title = title,
                            content = content,
                            checklistItems = checklistEntries.map {
                                com.example.security.LockedChecklistEntry(it.text, it.isChecked, it.position, it.indentLevel)
                            }
                        )
                    )
                } else null

                val newNoteId = noteDao.insertNote(
                    NoteEntity(
                        title = if (isLocked) "" else title,
                        content = if (isLocked) "" else content,
                        noteType = n.optString("noteType", NoteType.TEXT.name),
                        folderId = mappedFolderId,
                        isPinned = n.optBoolean("isPinned", false),
                        isArchived = n.optBoolean("isArchived", false),
                        isTrashed = n.optBoolean("isTrashed", false),
                        trashedAt = if (n.isNull("trashedAt")) null else n.optLong("trashedAt"),
                        isLocked = isLocked,
                        encryptedBlob = encryptedBlob,
                        cardColorHex = n.optLong("cardColorHex", 0L),
                        isMarkdownMode = n.optBoolean("isMarkdownMode", false),
                        textAlignment = n.optString("textAlignment", "START"),
                        createdAt = createdAt,
                        updatedAt = n.optLong("updatedAt", createdAt)
                    )
                )
                noteIdMap[oldId] = newNoteId
                notesImported++

                if (!isLocked && checklistEntries.isNotEmpty()) {
                    noteDao.insertChecklistItems(checklistEntries.map { it.copy(noteId = newNoteId) })
                }

                val attArr = n.optJSONArray("attachments") ?: JSONArray()
                for (a in 0 until attArr.length()) {
                    val attObj = attArr.getJSONObject(a)
                    val entryName = attObj.optString("archiveEntry", "")
                    val attBytes = attachmentFiles[entryName] ?: continue
                    val safeFileName = "${System.currentTimeMillis()}_${File(entryName).name}"
                    val destFile = File(attachDir, safeFileName)
                    val finalBytes = if (isLocked) CryptoManager.encryptBytes(attBytes) else attBytes
                    destFile.writeBytes(finalBytes)
                    val extText = attObj.optString("extractedText", "")
                    val drawingJson = attObj.optString("drawingDataJson", "")
                    noteDao.insertAttachment(
                        AttachmentEntity(
                            noteId = newNoteId,
                            type = attObj.optString("type", "DOCUMENT"),
                            filePath = destFile.absolutePath,
                            displayName = attObj.optString("displayName", safeFileName),
                            mimeType = attObj.optString("mimeType", "application/octet-stream"),
                            sizeBytes = destFile.length(),
                            durationMs = attObj.optLong("durationMs", 0L),
                            waveformJson = attObj.optString("waveformJson", ""),
                            extractedText = if (isLocked && extText.isNotBlank()) CryptoManager.encryptString(extText) else extText,
                            drawingDataJson = if (isLocked && drawingJson.isNotBlank()) CryptoManager.encryptString(drawingJson) else drawingJson,
                            isEncrypted = isLocked,
                            createdAt = attObj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val refsArr = json.optJSONArray("noteTags") ?: JSONArray()
            for (i in 0 until refsArr.length()) {
                val r = refsArr.getJSONObject(i)
                val newNoteId = noteIdMap[r.getLong("noteId")]
                val newTagId = tagIdMap[r.getLong("tagId")]
                if (newNoteId != null && newTagId != null) {
                    tagDao.insertNoteTagRef(NoteTagCrossRef(newNoteId, newTagId))
                }
            }

            val remArr = json.optJSONArray("reminders") ?: JSONArray()
            for (i in 0 until remArr.length()) {
                val rem = remArr.getJSONObject(i)
                val newNoteId = noteIdMap[rem.getLong("noteId")] ?: continue
                reminderDao.insertReminder(
                    ReminderEntity(
                        noteId = newNoteId,
                        title = rem.optString("title", ""),
                        triggerAtMillis = rem.optLong("triggerAtMillis", System.currentTimeMillis()),
                        repeatInterval = rem.optString("repeatInterval", "NONE"),
                        customRepeatDays = rem.optInt("customRepeatDays", 1),
                        isCompleted = rem.optBoolean("isCompleted", false),
                        createdAt = rem.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            Result.success(ImportResult(notesImported, duplicatesSkipped, foldersImported, tagsImported))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importGoogleKeepOrText(fileName: String, bytes: ByteArray): Result<ImportResult> {
        return try {
            val lower = fileName.lowercase()
            var imported = 0
            var skipped = 0
            var tagsAdded = 0
            val existingTitles = noteDao.getAllNotesSnapshot().map { "${it.note.createdAt}_${it.note.title}" }.toMutableSet()

            suspend fun importKeepJson(jsonText: String) {
                val obj = JSONObject(jsonText)
                val title = obj.optString("title", "")
                val textContent = obj.optString("textContent", "")
                val editedUsec = obj.optLong("userEditedTimestampUsec", System.currentTimeMillis() * 1000L)
                val updatedAt = (editedUsec / 1000L).coerceAtLeast(1L)
                val dedupeKey = "${updatedAt}_$title"
                if (existingTitles.contains(dedupeKey)) {
                    skipped++
                    return
                }
                existingTitles.add(dedupeKey)

                val listArr = obj.optJSONArray("listContent")
                val hasChecklist = listArr != null && listArr.length() > 0
                val noteId = noteDao.insertNote(
                    NoteEntity(
                        title = title,
                        content = textContent,
                        noteType = if (hasChecklist) NoteType.CHECKLIST.name else NoteType.TEXT.name,
                        isPinned = obj.optBoolean("isPinned", false),
                        isArchived = obj.optBoolean("isArchived", false),
                        isTrashed = obj.optBoolean("isTrashed", false),
                        trashedAt = if (obj.optBoolean("isTrashed", false)) System.currentTimeMillis() else null,
                        createdAt = updatedAt,
                        updatedAt = updatedAt
                    )
                )
                if (hasChecklist && listArr != null) {
                    val items = buildList {
                        for (i in 0 until listArr.length()) {
                            val item = listArr.getJSONObject(i)
                            add(
                                ChecklistItemEntity(
                                    noteId = noteId,
                                    text = item.optString("text", ""),
                                    isChecked = item.optBoolean("isChecked", false),
                                    position = i
                                )
                            )
                        }
                    }
                    noteDao.insertChecklistItems(items)
                }
                val labels = obj.optJSONArray("labels")
                if (labels != null) {
                    for (i in 0 until labels.length()) {
                        val labelName = labels.getJSONObject(i).optString("name", "").trim().lowercase()
                        if (labelName.isNotBlank()) {
                            val existing = tagDao.getTagByName(labelName)
                            val tagId = existing?.id ?: tagDao.insertTag(TagEntity(name = labelName)).also {
                                if (it > 0) tagsAdded++
                            }
                            if (tagId > 0) {
                                tagDao.insertNoteTagRef(NoteTagCrossRef(noteId, tagId))
                            }
                        }
                    }
                }
                imported++
            }

            when {
                lower.endsWith(".zip") -> {
                    ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory && entry.name.endsWith(".json", ignoreCase = true) && !entry.name.contains("..")) {
                                runCatching {
                                    importKeepJson(zis.readBytes().toString(Charsets.UTF_8))
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
                lower.endsWith(".json") -> {
                    importKeepJson(bytes.toString(Charsets.UTF_8))
                }
                else -> {
                    // Plain text or Markdown file import
                    val raw = bytes.toString(Charsets.UTF_8)
                    val lines = raw.lines()
                    val firstLine = lines.firstOrNull()?.trim().orEmpty()
                    val noteTitle = if (firstLine.startsWith("# ")) firstLine.removePrefix("# ").trim() else fileName.substringBeforeLast('.')
                    val body = if (firstLine.startsWith("# ")) lines.drop(1).joinToString("\n").trimStart() else raw
                    val now = System.currentTimeMillis()
                    noteDao.insertNote(
                        NoteEntity(
                            title = noteTitle,
                            content = body,
                            noteType = NoteType.TEXT.name,
                            isMarkdownMode = lower.endsWith(".md"),
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                    imported++
                }
            }
            Result.success(ImportResult(imported, skipped, 0, tagsAdded))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolvePlainContent(details: NoteWithDetails): Triple<String, String, List<ChecklistItemEntity>> {
        if (!details.note.isLocked) {
            return Triple(details.note.title, details.note.content, details.checklistItems)
        }
        val payload = details.note.encryptedBlob?.let { CryptoManager.decryptPayload(it) }
        return if (payload != null) {
            Triple(
                payload.title,
                payload.content,
                payload.checklistItems.map {
                    ChecklistItemEntity(
                        noteId = details.note.id,
                        text = it.text,
                        isChecked = it.isChecked,
                        position = it.position,
                        indentLevel = it.indentLevel
                    )
                }
            )
        } else {
            Triple("Locked Note", "", emptyList())
        }
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }
}
