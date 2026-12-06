package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupExportManager
import com.example.data.local.AttachmentEntity
import com.example.data.local.AttachmentType
import com.example.data.local.NoteNodeDatabase
import com.example.data.repository.NoteNodeRepository
import com.example.drawing.CanvasPattern
import com.example.drawing.CanvasSurface
import com.example.drawing.DrawStroke
import com.example.drawing.DrawTool
import com.example.drawing.DrawingBitmapExporter
import com.example.drawing.DrawingDocument
import com.example.drawing.DrawingDraftManager
import com.example.drawing.DrawingGeometry
import com.example.drawing.DrawingSerializer
import com.example.drawing.StrokePoint
import com.example.ui.screens.DrawingCanvasScreen
import com.example.ui.screens.ImageViewerDialog
import com.example.ui.theme.NoteNodeTheme
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DrawingWorkflowTest {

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
    fun `white drawing on dark surface exports visible strokes and valid png`() {
        val doc = DrawingDocument(
            canvasWidth = 400f,
            canvasHeight = 400f,
            surface = CanvasSurface.DARK,
            pattern = CanvasPattern.BLANK,
            strokes = listOf(
                DrawStroke(
                    id = 1L,
                    points = listOf(StrokePoint(80f, 200f), StrokePoint(200f, 200f), StrokePoint(320f, 200f)),
                    tool = DrawTool.PEN,
                    colorArgb = Color.White.toArgb(),
                    widthPx = 16f,
                    alpha = 1f,
                    isEraser = false
                )
            )
        )
        val outFile = DrawingBitmapExporter.exportAndValidatePng(context, doc).getOrThrow()
        assertTrue(outFile.exists())
        assertTrue(outFile.length() > 0L)

        val bmp = BitmapFactory.decodeFile(outFile.absolutePath)!!
        assertTrue(bmp.width >= 256 && bmp.height >= 256)
        // Center pixel on horizontal line should be bright white
        val centerPixel = bmp.getPixel(bmp.width / 2, bmp.height / 2)
        assertTrue(AndroidColor.red(centerPixel) > 220)
        assertTrue(AndroidColor.green(centerPixel) > 220)
        assertTrue(AndroidColor.blue(centerPixel) > 220)
        // Corner pixel should be dark background
        val cornerPixel = bmp.getPixel(10, 10)
        assertTrue(AndroidColor.red(cornerPixel) < 30)
        bmp.recycle()
        outFile.delete()
    }

    @Test
    fun `black drawing on light surface exports dark ink on light canvas`() {
        val doc = DrawingDocument(
            canvasWidth = 400f,
            canvasHeight = 400f,
            surface = CanvasSurface.LIGHT,
            pattern = CanvasPattern.DOTTED,
            strokes = listOf(
                DrawStroke(
                    id = 1L,
                    points = listOf(StrokePoint(200f, 60f), StrokePoint(200f, 200f), StrokePoint(200f, 340f)),
                    tool = DrawTool.MARKER,
                    colorArgb = 0xFF111111.toInt(),
                    widthPx = 20f,
                    alpha = 1f,
                    isEraser = false
                )
            )
        )
        val outFile = DrawingBitmapExporter.exportAndValidatePng(context, doc).getOrThrow()
        val bmp = BitmapFactory.decodeFile(outFile.absolutePath)!!
        val strokePixel = bmp.getPixel(bmp.width / 2, bmp.height / 2)
        assertTrue(AndroidColor.red(strokePixel) < 40)
        val bgPixel = bmp.getPixel(12, 12)
        assertTrue(AndroidColor.red(bgPixel) > 220)
        bmp.recycle()
        outFile.delete()
    }

    @Test
    fun `transparent drawing preserves alpha channel outside strokes and eraser clears ink cleanly`() {
        val doc = DrawingDocument(
            canvasWidth = 400f,
            canvasHeight = 400f,
            surface = CanvasSurface.TRANSPARENT,
            pattern = CanvasPattern.GRID,
            strokes = listOf(
                DrawStroke(
                    id = 1L,
                    points = listOf(StrokePoint(60f, 200f), StrokePoint(200f, 200f), StrokePoint(340f, 200f)),
                    tool = DrawTool.PEN,
                    colorArgb = Color(0xFFE31B23).toArgb(),
                    widthPx = 24f,
                    alpha = 1f,
                    isEraser = false
                ),
                DrawStroke(
                    id = 2L,
                    points = listOf(StrokePoint(200f, 160f), StrokePoint(200f, 240f)),
                    tool = DrawTool.ERASER,
                    colorArgb = 0,
                    widthPx = 32f,
                    alpha = 1f,
                    isEraser = true
                )
            )
        )
        val bmp = DrawingBitmapExporter.renderDrawingToBitmap(doc, 400, 400)
        // Corner should be completely transparent
        assertEquals(0, AndroidColor.alpha(bmp.getPixel(10, 10)))
        // Left part of red stroke should be opaque red
        val leftInk = bmp.getPixel(100, 200)
        assertEquals(255, AndroidColor.alpha(leftInk))
        assertTrue(AndroidColor.red(leftInk) > 200)
        // Center intersection erased by ERASER should be transparent again!
        assertEquals(0, AndroidColor.alpha(bmp.getPixel(200, 200)))
        bmp.recycle()
    }

    @Test
    fun `zoom and pan inverse coordinate mapping matches canvas center transform`() {
        val boxW = 1000f
        val boxH = 1000f
        val scale = 2f
        val pan = Offset(100f, -50f)
        // Logical canvas point (500, 500) -> screen point (600, 450)
        val mapped = DrawingGeometry.viewportToCanvas(
            pointer = Offset(600f, 450f),
            viewportWidth = boxW,
            viewportHeight = boxH,
            scale = scale,
            pan = pan
        )
        assertEquals(500f, mapped.x, 0.01f)
        assertEquals(500f, mapped.y, 0.01f)

        // Logical point (600, 550) -> screen point: (600-500)*2 + 500 + 100 = 800, (550-500)*2 + 500 - 50 = 550
        val mapped2 = DrawingGeometry.viewportToCanvas(
            pointer = Offset(800f, 550f),
            viewportWidth = boxW,
            viewportHeight = boxH,
            scale = scale,
            pan = pan
        )
        assertEquals(600f, mapped2.x, 0.01f)
        assertEquals(550f, mapped2.y, 0.01f)
    }

    @Test
    fun `drawing serializer roundtrip preserves all stroke metadata and surfaces`() {
        val original = DrawingDocument(
            version = 1,
            canvasWidth = 1080f,
            canvasHeight = 1440f,
            surface = CanvasSurface.LIGHT,
            pattern = CanvasPattern.LINED,
            strokes = listOf(
                DrawStroke(
                    id = 42L,
                    points = listOf(
                        StrokePoint(10f, 20f, 0.4f),
                        StrokePoint(45f, 80f, 0.85f),
                        StrokePoint(90f, 120f, 1.1f)
                    ),
                    tool = DrawTool.HIGHLIGHTER,
                    colorArgb = Color(0xFFFFB300).toArgb(),
                    widthPx = 22f,
                    alpha = 0.36f,
                    isEraser = false
                )
            )
        )
        val json = DrawingSerializer.serialize(original)
        val decoded = DrawingSerializer.deserialize(json)
        assertNotNull(decoded)
        assertEquals(CanvasSurface.LIGHT, decoded!!.surface)
        assertEquals(CanvasPattern.LINED, decoded.pattern)
        assertEquals(1, decoded.strokes.size)
        val s = decoded.strokes.first()
        assertEquals(DrawTool.HIGHLIGHTER, s.tool)
        assertEquals(22f, s.widthPx, 0.01f)
        assertEquals(0.36f, s.alpha, 0.01f)
        assertEquals(3, s.points.size)
        assertEquals(0.85f, s.points[1].pressure, 0.01f)
    }

    @Test
    fun `editing existing drawing updates attachment without duplicates and survives lock and backup`() = runTest {
        val noteId = repository.createNote("Sketch Note", "With editable sketch")
        val docV1 = DrawingDocument(
            canvasWidth = 400f,
            canvasHeight = 400f,
            surface = CanvasSurface.DARK,
            pattern = CanvasPattern.DOTTED,
            strokes = listOf(
                DrawStroke(1L, listOf(StrokePoint(50f, 50f), StrokePoint(150f, 150f)), DrawTool.PEN, Color.White.toArgb(), 8f, 1f, false)
            )
        )
        val png1 = DrawingBitmapExporter.exportAndValidatePng(context, docV1).getOrThrow()
        val json1 = DrawingSerializer.serialize(docV1)
        val attId = repository.addAttachment(
            AttachmentEntity(
                noteId = noteId,
                type = AttachmentType.DRAWING.name,
                filePath = png1.absolutePath,
                displayName = "Sketch_1.png",
                mimeType = "image/png",
                sizeBytes = png1.length(),
                drawingDataJson = json1
            )
        )

        var note = repository.getNoteById(noteId)!!
        assertEquals(1, note.attachments.size)
        val savedAtt = note.attachments.first()
        assertEquals(attId, savedAtt.id)
        assertEquals(json1, repository.getDecryptedDrawingJson(savedAtt))

        // Edit existing drawing in place — must NOT create a duplicate attachment
        val docV2 = docV1.copy(
            surface = CanvasSurface.TRANSPARENT,
            strokes = docV1.strokes + DrawStroke(
                2L,
                listOf(StrokePoint(200f, 200f), StrokePoint(300f, 300f)),
                DrawTool.MARKER,
                Color(0xFFE31B23).toArgb(),
                14f,
                0.92f,
                false
            )
        )
        val tempPng2 = DrawingBitmapExporter.exportAndValidatePng(context, docV2).getOrThrow()
        val json2 = DrawingSerializer.serialize(docV2)
        repository.updateDrawingAttachment(savedAtt, tempPng2, json2)

        note = repository.getNoteById(noteId)!!
        assertEquals(1, note.attachments.size)
        val updatedAtt = note.attachments.first()
        assertEquals(attId, updatedAtt.id)
        assertEquals(2, DrawingSerializer.deserialize(updatedAtt.drawingDataJson)!!.strokes.size)

        // Lock note encrypts both PNG and drawingDataJson, Unlock restores both
        repository.setNoteLocked(noteId, true)
        val lockedAtt = repository.getNoteById(noteId)!!.attachments.first()
        assertTrue(lockedAtt.isEncrypted)
        assertFalse(lockedAtt.drawingDataJson == json2)
        assertEquals(json2, repository.getDecryptedDrawingJson(lockedAtt))
        val decTemp = repository.getDecryptedAttachmentTempFile(lockedAtt)!!
        val decBmp = BitmapFactory.decodeFile(decTemp.absolutePath)
        assertNotNull(decBmp)
        decBmp!!.recycle()

        // Full backup & restore preserves editable drawingDataJson even when locked
        val backup = backupManager.createFullBackupBytes("pass999")
        db.clearAllTables()
        val restoreRes = backupManager.restoreBackupFromBytes(backup, "pass999")
        assertTrue(restoreRes.isSuccess)
        val restoredNote = db.noteDao().getAllNotesSnapshot().first()
        assertEquals(1, restoredNote.attachments.size)
        val restoredAtt = restoredNote.attachments.first()
        val decryptedRestoredJson = repository.getDecryptedDrawingJson(restoredAtt)
        assertEquals(2, DrawingSerializer.deserialize(decryptedRestoredJson)!!.strokes.size)

        runCatching { File(updatedAtt.filePath).delete() }
        runCatching { File(restoredAtt.filePath).delete() }
    }

    @Test
    fun `draft manager saves loads and clears unsaved drawing drafts`() {
        val doc = DrawingDocument(
            canvasWidth = 500f,
            canvasHeight = 700f,
            surface = CanvasSurface.DARK,
            pattern = CanvasPattern.GRID,
            strokes = listOf(
                DrawStroke(1L, listOf(StrokePoint(10f, 10f), StrokePoint(80f, 90f)), DrawTool.PENCIL, Color.White.toArgb(), 5f, 0.72f, false)
            )
        )
        DrawingDraftManager.saveDraft(context, noteId = 77L, attachmentId = null, doc = doc)
        val loaded = DrawingDraftManager.loadDraft(context, noteId = 77L, attachmentId = null)
        assertNotNull(loaded)
        assertEquals(1, loaded!!.strokes.size)
        assertEquals(CanvasPattern.GRID, loaded.pattern)

        DrawingDraftManager.clearDraft(context, noteId = 77L, attachmentId = null)
        assertNull(DrawingDraftManager.loadDraft(context, noteId = 77L, attachmentId = null))
    }

    @Test
    fun `drawing screen renders all toolbar controls without crash on compact screen`() {
        composeRule.setContent {
            NoteNodeTheme {
                DrawingCanvasScreen(
                    noteId = 1L,
                    onBack = {},
                    onSaveDrawing = { _, _ -> Result.success(Unit) }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawing_back_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("drawing_undo_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawing_redo_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawing_clear_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawing_zoom_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("drawing_save_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("draw_tool_PEN").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("draw_tool_ERASER").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("draw_surface_TRANSPARENT").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("draw_pattern_DOTTED").performScrollTo().assertIsDisplayed().performClick()
    }

    @Test
    fun `image viewer shows meaningful error with retry button when attachment file is missing`() {
        val missingFile = File(context.cacheDir, "does_not_exist_${System.currentTimeMillis()}.png")
        val att = AttachmentEntity(
            id = 5L,
            noteId = 1L,
            type = AttachmentType.DRAWING.name,
            filePath = missingFile.absolutePath,
            displayName = "Very_Long_Drawing_Attachment_File_Name_For_Ellipsis_Verification_2026.png",
            mimeType = "image/png"
        )
        var editClicked = false
        composeRule.setContent {
            NoteNodeTheme {
                ImageViewerDialog(
                    attachment = att,
                    displayFile = missingFile,
                    onDismiss = {},
                    onEditDrawing = { editClicked = true },
                    onImageModified = {},
                    onTextExtracted = {},
                    onRename = {},
                    onDelete = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("viewer_title_text").assertIsDisplayed()
        composeRule.onNodeWithText("Attachment file is missing or empty.").assertIsDisplayed()
        composeRule.onNodeWithText("RETRY").assertIsDisplayed()
        composeRule.onNodeWithTag("viewer_edit_drawing_btn").assertIsDisplayed().performClick()
        assertTrue(editClicked)
    }
}
