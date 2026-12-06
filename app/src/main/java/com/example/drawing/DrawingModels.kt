package com.example.drawing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class DrawTool(val label: String) {
    PEN("Pen"),
    PENCIL("Pencil"),
    MARKER("Marker"),
    HIGHLIGHTER("Highlighter"),
    ERASER("Eraser")
}

enum class CanvasPattern(val label: String) {
    BLANK("Blank"),
    LINED("Lined"),
    GRID("Grid"),
    DOTTED("Dotted")
}

enum class CanvasSurface(val label: String, val backgroundColorArgb: Int?) {
    DARK("Dark", 0xFF0A0A0A.toInt()),
    LIGHT("Light", 0xFFF5F5F2.toInt()),
    TRANSPARENT("Transp", null)
}

data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f
) {
    fun toOffset(): Offset = Offset(x, y)
}

data class DrawStroke(
    val id: Long,
    val points: List<StrokePoint>,
    val tool: DrawTool,
    val colorArgb: Int,
    val widthPx: Float,
    val alpha: Float,
    val isEraser: Boolean
) {
    val composeColor: Color get() = Color(colorArgb)
}

data class DrawingDocument(
    val version: Int = 1,
    val canvasWidth: Float = 1080f,
    val canvasHeight: Float = 1440f,
    val surface: CanvasSurface = CanvasSurface.DARK,
    val pattern: CanvasPattern = CanvasPattern.DOTTED,
    val strokes: List<DrawStroke> = emptyList()
)

object DrawingGeometry {
    /**
     * Converts a viewport-space touch Offset inside the drawing Box into logical canvas coordinates
     * matching Modifier.graphicsLayer(scaleX = scale, scaleY = scale, translationX = pan.x, translationY = pan.y)
     * with default TransformOrigin.Center.
     */
    fun viewportToCanvas(
        pointer: Offset,
        viewportWidth: Float,
        viewportHeight: Float,
        scale: Float,
        pan: Offset
    ): Offset {
        if (viewportWidth <= 0f || viewportHeight <= 0f || scale <= 0f) return pointer
        val halfW = viewportWidth / 2f
        val halfH = viewportHeight / 2f
        val cx = (pointer.x - halfW - pan.x) / scale + halfW
        val cy = (pointer.y - halfH - pan.y) / scale + halfH
        return Offset(cx, cy)
    }

    fun buildSmoothComposePath(points: List<StrokePoint>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points.first().x, points.first().y)
        if (points.size == 2) {
            path.lineTo(points[1].x, points[1].y)
            return path
        }
        for (i in 1 until points.size - 1) {
            val prev = points[i]
            val next = points[i + 1]
            val midX = (prev.x + next.x) / 2f
            val midY = (prev.y + next.y) / 2f
            path.quadraticTo(prev.x, prev.y, midX, midY)
        }
        val last = points.last()
        path.lineTo(last.x, last.y)
        return path
    }

    fun buildSmoothAndroidPath(points: List<StrokePoint>, scaleX: Float, scaleY: Float): AndroidPath {
        val path = AndroidPath()
        if (points.isEmpty()) return path
        path.moveTo(points.first().x * scaleX, points.first().y * scaleY)
        if (points.size == 2) {
            path.lineTo(points[1].x * scaleX, points[1].y * scaleY)
            return path
        }
        for (i in 1 until points.size - 1) {
            val prev = points[i]
            val next = points[i + 1]
            val midX = ((prev.x + next.x) / 2f) * scaleX
            val midY = ((prev.y + next.y) / 2f) * scaleY
            path.quadTo(prev.x * scaleX, prev.y * scaleY, midX, midY)
        }
        val last = points.last()
        path.lineTo(last.x * scaleX, last.y * scaleY)
        return path
    }

    fun effectiveWidthForTool(tool: DrawTool, baseWidth: Float): Float = when (tool) {
        DrawTool.PEN -> baseWidth
        DrawTool.PENCIL -> (baseWidth * 0.65f).coerceAtLeast(2f)
        DrawTool.MARKER -> baseWidth * 1.9f
        DrawTool.HIGHLIGHTER -> baseWidth * 3.2f
        DrawTool.ERASER -> baseWidth * 2.8f
    }

    fun effectiveAlphaForTool(tool: DrawTool, userOpacity: Float): Float {
        val clamped = userOpacity.coerceIn(0.1f, 1f)
        return when (tool) {
            DrawTool.PEN -> clamped
            DrawTool.PENCIL -> (clamped * 0.72f).coerceIn(0.1f, 1f)
            DrawTool.MARKER -> (clamped * 0.92f).coerceIn(0.1f, 1f)
            DrawTool.HIGHLIGHTER -> (clamped * 0.36f).coerceIn(0.08f, 0.55f)
            DrawTool.ERASER -> 1f
        }
    }

    fun hasMeaningfulPressureVariation(points: List<StrokePoint>): Boolean {
        if (points.size < 3) return false
        var minP = Float.MAX_VALUE
        var maxP = Float.MIN_VALUE
        for (p in points) {
            val cp = p.pressure.coerceIn(0.1f, 2f)
            if (cp < minP) minP = cp
            if (cp > maxP) maxP = cp
        }
        return (maxP - minP) > 0.08f
    }

    fun pressureMultiplier(pressure: Float): Float {
        val p = if (pressure <= 0f || pressure.isNaN()) 1f else pressure
        return (0.45f + p * 0.75f).coerceIn(0.45f, 1.85f)
    }
}

object DrawingSerializer {
    fun serialize(doc: DrawingDocument): String {
        val root = JSONObject().apply {
            put("version", doc.version)
            put("canvasWidth", doc.canvasWidth.toDouble())
            put("canvasHeight", doc.canvasHeight.toDouble())
            put("surface", doc.surface.name)
            put("pattern", doc.pattern.name)
            put("strokes", JSONArray().apply {
                doc.strokes.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("tool", s.tool.name)
                        put("colorArgb", s.colorArgb)
                        put("widthPx", s.widthPx.toDouble())
                        put("alpha", s.alpha.toDouble())
                        put("isEraser", s.isEraser)
                        put("points", JSONArray().apply {
                            s.points.forEach { pt ->
                                put(JSONArray().apply {
                                    put(pt.x.toDouble())
                                    put(pt.y.toDouble())
                                    put(pt.pressure.toDouble())
                                })
                            }
                        })
                    })
                }
            })
        }
        return root.toString()
    }

    fun deserialize(raw: String?): DrawingDocument? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(raw)
            val surface = runCatching {
                CanvasSurface.valueOf(root.optString("surface", CanvasSurface.DARK.name))
            }.getOrDefault(CanvasSurface.DARK)
            val pattern = runCatching {
                CanvasPattern.valueOf(root.optString("pattern", CanvasPattern.DOTTED.name))
            }.getOrDefault(CanvasPattern.DOTTED)
            val cw = root.optDouble("canvasWidth", 1080.0).toFloat().coerceAtLeast(100f)
            val ch = root.optDouble("canvasHeight", 1440.0).toFloat().coerceAtLeast(100f)
            val strokesArr = root.optJSONArray("strokes") ?: JSONArray()
            val strokes = buildList {
                for (i in 0 until strokesArr.length()) {
                    val obj = strokesArr.optJSONObject(i) ?: continue
                    val tool = runCatching {
                        DrawTool.valueOf(obj.optString("tool", DrawTool.PEN.name))
                    }.getOrDefault(DrawTool.PEN)
                    val ptsArr = obj.optJSONArray("points") ?: JSONArray()
                    val pts = buildList {
                        for (j in 0 until ptsArr.length()) {
                            val pair = ptsArr.optJSONArray(j)
                            if (pair != null && pair.length() >= 2) {
                                add(
                                    StrokePoint(
                                        x = pair.optDouble(0, 0.0).toFloat(),
                                        y = pair.optDouble(1, 0.0).toFloat(),
                                        pressure = pair.optDouble(2, 1.0).toFloat()
                                    )
                                )
                            } else {
                                val ptObj = ptsArr.optJSONObject(j)
                                if (ptObj != null) {
                                    add(
                                        StrokePoint(
                                            x = ptObj.optDouble("x", 0.0).toFloat(),
                                            y = ptObj.optDouble("y", 0.0).toFloat(),
                                            pressure = ptObj.optDouble("pressure", 1.0).toFloat()
                                        )
                                    )
                                }
                            }
                        }
                    }
                    if (pts.isNotEmpty()) {
                        add(
                            DrawStroke(
                                id = obj.optLong("id", i.toLong() + 1L),
                                points = pts,
                                tool = tool,
                                colorArgb = obj.optInt("colorArgb", Color.White.toArgb()),
                                widthPx = obj.optDouble("widthPx", 6.0).toFloat().coerceAtLeast(1f),
                                alpha = obj.optDouble("alpha", 1.0).toFloat().coerceIn(0.05f, 1f),
                                isEraser = obj.optBoolean("isEraser", tool == DrawTool.ERASER)
                            )
                        )
                    }
                }
            }
            DrawingDocument(
                version = root.optInt("version", 1),
                canvasWidth = cw,
                canvasHeight = ch,
                surface = surface,
                pattern = pattern,
                strokes = strokes
            )
        }.getOrNull()
    }
}

object DrawingDraftManager {
    private fun getDraftFile(context: Context, noteId: Long, attachmentId: Long?): File {
        val dir = File(context.cacheDir, "drawing_drafts").apply { mkdirs() }
        val key = attachmentId?.toString() ?: "new"
        return File(dir, "draft_${noteId}_$key.json")
    }

    fun saveDraft(context: Context, noteId: Long, attachmentId: Long?, doc: DrawingDocument) {
        runCatching {
            val file = getDraftFile(context, noteId, attachmentId)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(DrawingSerializer.serialize(doc), Charsets.UTF_8)
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }
    }

    fun loadDraft(context: Context, noteId: Long, attachmentId: Long?): DrawingDocument? {
        val file = getDraftFile(context, noteId, attachmentId)
        if (!file.exists() || file.length() == 0L) return null
        return DrawingSerializer.deserialize(runCatching { file.readText(Charsets.UTF_8) }.getOrNull())
    }

    fun clearDraft(context: Context, noteId: Long, attachmentId: Long?) {
        runCatching { getDraftFile(context, noteId, attachmentId).delete() }
    }
}

object DrawingBitmapExporter {
    fun computeExportDimensions(canvasWidth: Float, canvasHeight: Float): Pair<Int, Int> {
        val cw = canvasWidth.coerceAtLeast(1f)
        val ch = canvasHeight.coerceAtLeast(1f)
        val aspect = cw / ch
        val maxEdge = 1440
        val minEdge = 720
        val (w, h) = if (aspect >= 1f) {
            val width = maxEdge
            val height = (width / aspect).roundToInt().coerceIn(minEdge, maxEdge)
            width to height
        } else {
            val height = maxEdge
            val width = (height * aspect).roundToInt().coerceIn(minEdge, maxEdge)
            width to height
        }
        return w.coerceAtLeast(256) to h.coerceAtLeast(256)
    }

    fun renderDrawingToBitmap(
        doc: DrawingDocument,
        targetWidth: Int? = null,
        targetHeight: Int? = null
    ): Bitmap {
        val (defaultW, defaultH) = computeExportDimensions(doc.canvasWidth, doc.canvasHeight)
        val width = (targetWidth ?: defaultW).coerceAtLeast(64)
        val height = (targetHeight ?: defaultH).coerceAtLeast(64)

        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgColor = doc.surface.backgroundColorArgb
        if (bgColor == null) {
            canvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        } else {
            canvas.drawColor(bgColor)
        }

        val scaleX = width.toFloat() / doc.canvasWidth.coerceAtLeast(1f)
        val scaleY = height.toFloat() / doc.canvasHeight.coerceAtLeast(1f)
        val strokeScale = min(scaleX, scaleY)

        // Draw pattern guides onto opaque surfaces (dark/light); keep transparent exports clean alpha outside strokes
        if (doc.pattern != CanvasPattern.BLANK && doc.surface != CanvasSurface.TRANSPARENT) {
            val guideColor = if (doc.surface == CanvasSurface.DARK) {
                0xFF242424.toInt()
            } else {
                0xFFD6D6D0.toInt()
            }
            val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = guideColor
                strokeWidth = max(1.5f, 1.5f * strokeScale)
            }
            val step = (64f * strokeScale).coerceAtLeast(20f)
            when (doc.pattern) {
                CanvasPattern.BLANK -> Unit
                CanvasPattern.LINED -> {
                    var y = step
                    while (y < height) {
                        canvas.drawLine(0f, y, width.toFloat(), y, guidePaint)
                        y += step
                    }
                }
                CanvasPattern.GRID -> {
                    var x = step
                    while (x < width) {
                        canvas.drawLine(x, 0f, x, height.toFloat(), guidePaint)
                        x += step
                    }
                    var y = step
                    while (y < height) {
                        canvas.drawLine(0f, y, width.toFloat(), y, guidePaint)
                        y += step
                    }
                }
                CanvasPattern.DOTTED -> {
                    val dotRadius = max(2.2f, 2.2f * strokeScale)
                    var y = step
                    while (y < height) {
                        var x = step
                        while (x < width) {
                            canvas.drawCircle(x, y, dotRadius, guidePaint)
                            x += step
                        }
                        y += step
                    }
                }
            }
        }

        // Render strokes inside an explicit offscreen Bitmap so ERASER clears only ink pixels (revealing surface/transparency)
        val strokeLayer = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val strokeCanvas = Canvas(strokeLayer)
            strokeCanvas.drawColor(android.graphics.Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            doc.strokes.forEach { stroke ->
                drawStrokeOnAndroidCanvas(strokeCanvas, stroke, scaleX, scaleY, strokeScale)
            }
            canvas.drawBitmap(strokeLayer, 0f, 0f, null)
        } finally {
            strokeLayer.recycle()
        }
        return bmp
    }

    private fun drawStrokeOnAndroidCanvas(
        canvas: Canvas,
        stroke: DrawStroke,
        scaleX: Float,
        scaleY: Float,
        strokeScale: Float
    ) {
        if (stroke.points.isEmpty()) return
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isDither = true
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            style = Paint.Style.STROKE
            if (stroke.isEraser) {
                color = android.graphics.Color.TRANSPARENT
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            } else {
                color = Color(stroke.colorArgb).copy(alpha = stroke.alpha).toArgb()
            }
        }

        val scaledWidth = (stroke.widthPx * strokeScale).coerceAtLeast(1f)
        if (stroke.points.size == 1) {
            val pt = stroke.points.first()
            basePaint.style = Paint.Style.FILL
            val r = (scaledWidth * DrawingGeometry.pressureMultiplier(pt.pressure)) / 2f
            canvas.drawCircle(pt.x * scaleX, pt.y * scaleY, r, basePaint)
            return
        }

        if (!stroke.isEraser && stroke.alpha >= 0.98f && DrawingGeometry.hasMeaningfulPressureVariation(stroke.points)) {
            val pts = stroke.points
            for (i in 0 until pts.size - 1) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val segWidth = scaledWidth * DrawingGeometry.pressureMultiplier((p0.pressure + p1.pressure) / 2f)
                basePaint.strokeWidth = segWidth
                canvas.drawLine(p0.x * scaleX, p0.y * scaleY, p1.x * scaleX, p1.y * scaleY, basePaint)
            }
        } else {
            basePaint.strokeWidth = scaledWidth
            val path = DrawingGeometry.buildSmoothAndroidPath(stroke.points, scaleX, scaleY)
            canvas.drawPath(path, basePaint)
        }
    }

    fun exportAndValidatePng(
        context: Context,
        doc: DrawingDocument,
        targetFile: File? = null
    ): Result<File> {
        return runCatching {
            val attachDir = File(context.filesDir, "attachments").apply { mkdirs() }
            val finalFile = targetFile ?: File(attachDir, "draw_${System.currentTimeMillis()}.png")
            finalFile.parentFile?.mkdirs()
            val tempFile = File(finalFile.parentFile, ".tmp_${finalFile.name}_${System.currentTimeMillis()}.png")

            val bmp = renderDrawingToBitmap(doc)
            try {
                FileOutputStream(tempFile).use { fos ->
                    val ok = bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                    if (!ok) error("Bitmap compression failed")
                    fos.flush()
                    fos.fd.sync()
                }
            } finally {
                bmp.recycle()
            }

            if (!tempFile.exists() || tempFile.length() <= 0L) {
                tempFile.delete()
                error("Exported PNG file is empty")
            }

            val decoded = BitmapFactory.decodeFile(tempFile.absolutePath)
            if (decoded == null || decoded.width <= 0 || decoded.height <= 0) {
                decoded?.recycle()
                tempFile.delete()
                error("Saved PNG failed validation")
            }
            decoded.recycle()

            if (finalFile.exists() && !finalFile.delete()) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            } else if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            if (!finalFile.exists() || finalFile.length() <= 0L) {
                error("Final PNG file verification failed")
            }
            finalFile
        }
    }
}
