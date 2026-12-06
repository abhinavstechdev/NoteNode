package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Highlight
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.components.DotMatrixHeading
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors
import com.example.ui.theme.NothingRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DrawingCanvasScreen(
    noteId: Long = 0L,
    existingAttachmentId: Long? = null,
    initialDrawingJson: String = "",
    onBack: () -> Unit,
    onSaveDrawing: suspend (renderedFile: File, drawingJson: String) -> Result<Unit>
) {
    val context = LocalContext.current
    val colors = LocalNoteNodeColors.current
    val scope = rememberCoroutineScope()

    val initialDoc = remember(initialDrawingJson) {
        DrawingSerializer.deserialize(initialDrawingJson)
    }

    var selectedTool by remember { mutableStateOf(DrawTool.PEN) }
    var selectedColor by remember { mutableStateOf(Color.White) }
    var baseWidth by remember { mutableFloatStateOf(6f) }
    var userOpacity by remember { mutableFloatStateOf(1f) }
    var surfaceMode by remember(initialDoc) { mutableStateOf(initialDoc?.surface ?: CanvasSurface.DARK) }
    var patternMode by remember(initialDoc) { mutableStateOf(initialDoc?.pattern ?: CanvasPattern.DOTTED) }
    var zoomPanMode by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val strokes = remember(initialDoc) {
        mutableStateListOf<DrawStroke>().apply {
            if (initialDoc != null) addAll(initialDoc.strokes)
        }
    }
    val redoStack = remember { mutableStateListOf<DrawStroke>() }
    val pathCache = remember { mutableMapOf<Long, Path>() }
    var nextStrokeId by remember(initialDoc) {
        mutableLongStateOf((initialDoc?.strokes?.maxOfOrNull { it.id } ?: 0L) + 1L)
    }
    var currentPoints by remember { mutableStateOf<List<StrokePoint>>(emptyList()) }
    var viewportWidth by remember { mutableIntStateOf(1080) }
    var viewportHeight by remember { mutableIntStateOf(1440) }

    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingDraftRecovery by remember { mutableStateOf<DrawingDocument?>(null) }
    var draftPromptResolved by remember { mutableStateOf(false) }

    val initialSignature = remember(initialDoc) {
        initialDoc?.let { DrawingSerializer.serialize(it) } ?: ""
    }
    val hasUnsavedChanges = remember(strokes.size, surfaceMode, patternMode, initialSignature) {
        if (initialDoc == null) {
            strokes.isNotEmpty()
        } else {
            strokes.toList() != initialDoc.strokes ||
                surfaceMode != initialDoc.surface ||
                patternMode != initialDoc.pattern
        }
    }

    // Check for unsaved crash/exit draft on open
    LaunchedEffect(noteId, existingAttachmentId) {
        val draft = withContext(Dispatchers.IO) {
            DrawingDraftManager.loadDraft(context, noteId, existingAttachmentId)
        }
        if (draft != null && draft.strokes.isNotEmpty()) {
            val draftSig = DrawingSerializer.serialize(draft)
            if (draftSig != initialSignature) {
                pendingDraftRecovery = draft
            } else {
                draftPromptResolved = true
            }
        } else {
            draftPromptResolved = true
        }
    }

    // Auto-save working draft locally to cacheDir so unexpected closure never loses work
    LaunchedEffect(draftPromptResolved, strokes.size, surfaceMode, patternMode, viewportWidth, viewportHeight) {
        if (!draftPromptResolved) return@LaunchedEffect
        delay(500L)
        if (hasUnsavedChanges) {
            val doc = DrawingDocument(
                canvasWidth = viewportWidth.toFloat().coerceAtLeast(100f),
                canvasHeight = viewportHeight.toFloat().coerceAtLeast(100f),
                surface = surfaceMode,
                pattern = patternMode,
                strokes = strokes.toList()
            )
            withContext(Dispatchers.IO) {
                DrawingDraftManager.saveDraft(context, noteId, existingAttachmentId, doc)
            }
        }
    }

    fun requestClose() {
        if (isSaving) return
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            DrawingDraftManager.clearDraft(context, noteId, existingAttachmentId)
            onBack()
        }
    }

    BackHandler(enabled = !isSaving) { requestClose() }

    val palette = listOf(
        Color.White,
        Color(0xFFA0A0A0),
        NothingRed,
        Color(0xFFFFB300),
        Color(0xFF2979FF),
        Color(0xFF00E676),
        Color(0xFF111111)
    )

    val effectiveAlpha = DrawingGeometry.effectiveAlphaForTool(selectedTool, userOpacity)
    val effectiveWidth = DrawingGeometry.effectiveWidthForTool(selectedTool, baseWidth)

    fun performSave() {
        if (isSaving) return
        isSaving = true
        saveError = null
        val snapshotDoc = DrawingDocument(
            canvasWidth = viewportWidth.toFloat().coerceAtLeast(100f),
            canvasHeight = viewportHeight.toFloat().coerceAtLeast(100f),
            surface = surfaceMode,
            pattern = patternMode,
            strokes = strokes.toList()
        )
        scope.launch {
            val exportResult = withContext(Dispatchers.IO) {
                DrawingBitmapExporter.exportAndValidatePng(context, snapshotDoc)
            }
            exportResult.fold(
                onSuccess = { pngFile ->
                    val serializedJson = DrawingSerializer.serialize(snapshotDoc)
                    val persistResult = onSaveDrawing(pngFile, serializedJson)
                    persistResult.fold(
                        onSuccess = {
                            withContext(Dispatchers.IO) {
                                DrawingDraftManager.clearDraft(context, noteId, existingAttachmentId)
                            }
                            isSaving = false
                        },
                        onFailure = { err ->
                            runCatching { pngFile.delete() }
                            saveError = err.message ?: "Unable to save drawing to note"
                            isSaving = false
                        }
                    )
                },
                onFailure = { err ->
                    saveError = err.message ?: "Unable to export drawing image"
                    isSaving = false
                }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050505))
            .systemBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { requestClose() },
                enabled = !isSaving,
                modifier = Modifier.testTag("drawing_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            DotMatrixHeading(text = "DRAW", fontSize = 18.sp)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp)
            ) {
                IconButton(
                    onClick = {
                        if (strokes.isNotEmpty()) {
                            val removed = strokes.removeAt(strokes.lastIndex)
                            pathCache.remove(removed.id)
                            redoStack.add(removed)
                        }
                    },
                    enabled = strokes.isNotEmpty() && !isSaving,
                    modifier = Modifier.testTag("drawing_undo_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = "Undo",
                        tint = if (strokes.isNotEmpty()) Color.White else Color(0xFF444444)
                    )
                }
                IconButton(
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            strokes.add(redoStack.removeAt(redoStack.lastIndex))
                        }
                    },
                    enabled = redoStack.isNotEmpty() && !isSaving,
                    modifier = Modifier.testTag("drawing_redo_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Redo,
                        contentDescription = "Redo",
                        tint = if (redoStack.isNotEmpty()) Color.White else Color(0xFF444444)
                    )
                }
                IconButton(
                    onClick = { showClearConfirm = true },
                    enabled = strokes.isNotEmpty() && !isSaving,
                    modifier = Modifier.testTag("drawing_clear_btn")
                ) {
                    Icon(
                        Icons.Outlined.DeleteSweep,
                        contentDescription = "Clear canvas",
                        tint = if (strokes.isNotEmpty()) Color.White else Color(0xFF444444)
                    )
                }
                IconButton(
                    onClick = { zoomPanMode = !zoomPanMode },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("drawing_zoom_btn")
                ) {
                    Icon(
                        Icons.Outlined.ZoomIn,
                        contentDescription = "Zoom and pan",
                        tint = if (zoomPanMode) NothingRed else Color.White
                    )
                }
            }

            Button(
                onClick = { performSave() },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = NothingRed, contentColor = Color.White),
                modifier = Modifier.testTag("drawing_save_btn")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("SAVING", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                } else {
                    Icon(Icons.Outlined.Check, contentDescription = "Save drawing", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SAVE", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            }
        }

        if (saveError != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF2B0B0D))
                    .border(1.dp, NothingRed, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = saveError!!,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { performSave() }) {
                    Text("RETRY", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = NothingRed)
                }
            }
        }

        // Drawing Canvas Container
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                .background(
                    when (surfaceMode) {
                        CanvasSurface.DARK -> Color(0xFF0A0A0A)
                        CanvasSurface.LIGHT -> Color(0xFFF5F5F2)
                        CanvasSurface.TRANSPARENT -> Color(0xFF141414)
                    }
                )
                .onSizeChanged { size ->
                    if (size.width > 0 && size.height > 0) {
                        viewportWidth = size.width
                        viewportHeight = size.height
                    }
                }
                .then(
                    if (zoomPanMode) {
                        Modifier.pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                panOffset += pan
                            }
                        }
                    } else {
                        Modifier.pointerInput(selectedTool, selectedColor, baseWidth, userOpacity, scale, panOffset, viewportWidth, viewportHeight) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = true)
                                down.consume()
                                redoStack.clear()
                                val firstCanvasPt = DrawingGeometry.viewportToCanvas(
                                    pointer = down.position,
                                    viewportWidth = viewportWidth.toFloat(),
                                    viewportHeight = viewportHeight.toFloat(),
                                    scale = scale,
                                    pan = panOffset
                                )
                                val activePts = mutableListOf(
                                    StrokePoint(firstCanvasPt.x, firstCanvasPt.y, down.pressure)
                                )
                                currentPoints = activePts.toList()

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    // Capture batched historical pointer samples for smooth fast strokes
                                    change.historical.forEach { hist ->
                                        val canvasPt = DrawingGeometry.viewportToCanvas(
                                            pointer = hist.position,
                                            viewportWidth = viewportWidth.toFloat(),
                                            viewportHeight = viewportHeight.toFloat(),
                                            scale = scale,
                                            pan = panOffset
                                        )
                                        activePts.add(StrokePoint(canvasPt.x, canvasPt.y, change.pressure))
                                    }
                                    val currCanvasPt = DrawingGeometry.viewportToCanvas(
                                        pointer = change.position,
                                        viewportWidth = viewportWidth.toFloat(),
                                        viewportHeight = viewportHeight.toFloat(),
                                        scale = scale,
                                        pan = panOffset
                                    )
                                    val last = activePts.lastOrNull()
                                    if (last == null || (currCanvasPt.x - last.x) * (currCanvasPt.x - last.x) +
                                        (currCanvasPt.y - last.y) * (currCanvasPt.y - last.y) >= 1.5f
                                    ) {
                                        activePts.add(StrokePoint(currCanvasPt.x, currCanvasPt.y, change.pressure))
                                    }
                                    change.consume()
                                    currentPoints = activePts.toList()
                                }

                                if (activePts.isNotEmpty()) {
                                    val strokeId = nextStrokeId++
                                    strokes.add(
                                        DrawStroke(
                                            id = strokeId,
                                            points = activePts.toList(),
                                            tool = selectedTool,
                                            colorArgb = if (selectedTool == DrawTool.ERASER) 0 else selectedColor.toArgb(),
                                            widthPx = effectiveWidth,
                                            alpha = effectiveAlpha,
                                            isEraser = selectedTool == DrawTool.ERASER
                                        )
                                    )
                                }
                                currentPoints = emptyList()
                            }
                        }
                    }
                )
        ) {
            // Background Surface + Guides Layer
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = panOffset.x,
                        translationY = panOffset.y
                    )
            ) {
                if (surfaceMode == CanvasSurface.TRANSPARENT) {
                    drawTransparentCheckerboard()
                }
                drawCanvasPatternGuides(surfaceMode, patternMode)
            }

            // Ink Strokes Layer with Offscreen Compositing so BlendMode.Clear erases cleanly to surface
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = panOffset.x,
                        translationY = panOffset.y,
                        compositingStrategy = CompositingStrategy.Offscreen
                    )
            ) {
                strokes.forEach { stroke ->
                    val cached = pathCache.getOrPut(stroke.id) {
                        DrawingGeometry.buildSmoothComposePath(stroke.points)
                    }
                    drawSmoothComposeStroke(stroke, cached)
                }
                if (currentPoints.isNotEmpty()) {
                    val liveStroke = DrawStroke(
                        id = -1L,
                        points = currentPoints,
                        tool = selectedTool,
                        colorArgb = if (selectedTool == DrawTool.ERASER) 0 else selectedColor.toArgb(),
                        widthPx = effectiveWidth,
                        alpha = effectiveAlpha,
                        isEraser = selectedTool == DrawTool.ERASER
                    )
                    val livePath = DrawingGeometry.buildSmoothComposePath(currentPoints)
                    drawSmoothComposeStroke(liveStroke, livePath)
                }
            }

            if (scale != 1f || panOffset != Offset.Zero) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .border(1.dp, Color(0xFF333333), RoundedCornerShape(10.dp))
                        .clickable {
                            scale = 1f
                            panOffset = Offset.Zero
                            zoomPanMode = false
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("drawing_zoom_reset_btn")
                ) {
                    Icon(
                        Icons.Outlined.CenterFocusStrong,
                        contentDescription = "Reset zoom",
                        tint = NothingRed,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${(scale * 100).roundToInt()}% RESET",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = Color.White
                    )
                }
            }
        }

        // Bottom Controls — Horizontally scrollable so nothing clips on compact screens
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Drawing Tools
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DrawTool.entries.forEach { tool ->
                    val active = selectedTool == tool && !zoomPanMode
                    val icon = when (tool) {
                        DrawTool.PEN -> Icons.Outlined.Edit
                        DrawTool.PENCIL -> Icons.Outlined.BorderColor
                        DrawTool.MARKER -> Icons.Outlined.Brush
                        DrawTool.HIGHLIGHTER -> Icons.Outlined.Highlight
                        DrawTool.ERASER -> Icons.Outlined.AutoFixHigh
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) NothingRed else Color(0xFF141414))
                            .border(1.dp, if (active) NothingRed else Color(0xFF282828), RoundedCornerShape(12.dp))
                            .clickable {
                                zoomPanMode = false
                                selectedTool = tool
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("draw_tool_${tool.name}")
                    ) {
                        Icon(icon, contentDescription = tool.label, tint = Color.White, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(tool.label.uppercase(), fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = Color.White)
                    }
                }
            }

            // Row 2: Color Swatches + Surface Tone + Guide Pattern (no clipping!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                palette.forEach { c ->
                    val active = selectedColor == c && selectedTool != DrawTool.ERASER
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(
                                width = if (active) 2.5.dp else 1.dp,
                                color = if (active) NothingRed else Color(0xFF555555),
                                shape = CircleShape
                            )
                            .clickable {
                                if (selectedTool == DrawTool.ERASER) selectedTool = DrawTool.PEN
                                selectedColor = c
                            }
                    )
                }

                Spacer(Modifier.width(4.dp))
                Box(modifier = Modifier.width(1.dp).height(20.dp).background(Color(0xFF2C2C2C)))
                Spacer(Modifier.width(4.dp))

                CanvasSurface.entries.forEach { surf ->
                    val active = surfaceMode == surf
                    Text(
                        text = surf.label.uppercase(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = if (active) Color.White else Color(0xFF888888),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) NothingRed.copy(alpha = 0.22f) else Color(0xFF141414))
                            .border(1.dp, if (active) NothingRed else Color(0xFF2A2A2A), RoundedCornerShape(8.dp))
                            .clickable {
                                surfaceMode = surf
                                // Smart ink switch when user switches blank canvas between dark & light
                                if (strokes.isEmpty()) {
                                    if (surf == CanvasSurface.LIGHT && selectedColor == Color.White) {
                                        selectedColor = Color(0xFF111111)
                                    } else if (surf == CanvasSurface.DARK && selectedColor == Color(0xFF111111)) {
                                        selectedColor = Color.White
                                    }
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("draw_surface_${surf.name}")
                    )
                }

                Spacer(Modifier.width(4.dp))
                Box(modifier = Modifier.width(1.dp).height(20.dp).background(Color(0xFF2C2C2C)))
                Spacer(Modifier.width(4.dp))

                CanvasPattern.entries.forEach { pat ->
                    val active = patternMode == pat
                    Text(
                        text = pat.label.uppercase(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = if (active) Color.White else Color(0xFF888888),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) Color(0xFF242424) else Color(0xFF141414))
                            .border(1.dp, if (active) NothingRed else Color(0xFF2A2A2A), RoundedCornerShape(8.dp))
                            .clickable { patternMode = pat }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("draw_pattern_${pat.name}")
                    )
                }
            }

            // Row 3: Size & Opacity Sliders
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "SIZE ${baseWidth.roundToInt()}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = Color(0xFFA0A0A0),
                        modifier = Modifier.width(48.dp)
                    )
                    Slider(
                        value = baseWidth,
                        onValueChange = { baseWidth = it },
                        valueRange = 2f..28f,
                        colors = SliderDefaults.colors(thumbColor = NothingRed, activeTrackColor = NothingRed),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(0.9f)
                ) {
                    Text(
                        text = "ALPHA ${(userOpacity * 100).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = Color(0xFFA0A0A0),
                        modifier = Modifier.width(64.dp)
                    )
                    Slider(
                        value = userOpacity,
                        onValueChange = { userOpacity = it },
                        valueRange = 0.2f..1f,
                        colors = SliderDefaults.colors(thumbColor = NothingRed, activeTrackColor = NothingRed),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (pendingDraftRecovery != null) {
        val draft = pendingDraftRecovery!!
        AlertDialog(
            onDismissRequest = {
                pendingDraftRecovery = null
                draftPromptResolved = true
            },
            title = { Text("RECOVER UNSAVED SKETCH?", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = {
                Text(
                    "An unsaved drawing draft with ${draft.strokes.size} strokes was found. Restore it or discard?",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        strokes.clear()
                        pathCache.clear()
                        strokes.addAll(draft.strokes)
                        surfaceMode = draft.surface
                        patternMode = draft.pattern
                        nextStrokeId = (draft.strokes.maxOfOrNull { it.id } ?: 0L) + 1L
                        pendingDraftRecovery = null
                        draftPromptResolved = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NothingRed, contentColor = Color.White)
                ) { Text("RESTORE") }
            },
            dismissButton = {
                TextButton(onClick = {
                    DrawingDraftManager.clearDraft(context, noteId, existingAttachmentId)
                    pendingDraftRecovery = null
                    draftPromptResolved = true
                }) { Text("DISCARD") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("CLEAR CANVAS?", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = { Text("Remove all strokes from this drawing canvas?", fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        strokes.clear()
                        redoStack.clear()
                        pathCache.clear()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NothingRed, contentColor = Color.White)
                ) { Text("CLEAR") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("CANCEL") }
            }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("UNSAVED CHANGES", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = { Text("Discard changes to this drawing or keep editing?", fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        DrawingDraftManager.clearDraft(context, noteId, existingAttachmentId)
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NothingRed, contentColor = Color.White)
                ) { Text("DISCARD") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("KEEP EDITING") }
            }
        )
    }
}

private fun DrawScope.drawTransparentCheckerboard() {
    val tile = 14.dp.toPx()
    val cols = (size.width / tile).toInt() + 1
    val rows = (size.height / tile).toInt() + 1
    val c1 = Color(0xFF1A1A1A)
    val c2 = Color(0xFF232323)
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

private fun DrawScope.drawCanvasPatternGuides(surface: CanvasSurface, pattern: CanvasPattern) {
    if (pattern == CanvasPattern.BLANK) return
    val step = 28.dp.toPx()
    val guideColor = when (surface) {
        CanvasSurface.DARK -> Color(0xFF242424)
        CanvasSurface.LIGHT -> Color(0xFFD6D6D0)
        CanvasSurface.TRANSPARENT -> Color(0xFF383838)
    }
    when (pattern) {
        CanvasPattern.BLANK -> Unit
        CanvasPattern.LINED -> {
            var y = step
            while (y < size.height) {
                drawLine(guideColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
        CanvasPattern.GRID -> {
            var x = step
            while (x < size.width) {
                drawLine(guideColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(guideColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
        }
        CanvasPattern.DOTTED -> {
            var y = step
            while (y < size.height) {
                var x = step
                while (x < size.width) {
                    drawCircle(guideColor, radius = 1.6.dp.toPx(), center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }
    }
}

private fun DrawScope.drawSmoothComposeStroke(stroke: DrawStroke, cachedPath: Path) {
    if (stroke.points.isEmpty()) return
    val blend = if (stroke.isEraser) BlendMode.Clear else BlendMode.SrcOver
    val drawColor = if (stroke.isEraser) Color.Black else stroke.composeColor.copy(alpha = stroke.alpha)

    if (stroke.points.size == 1) {
        val pt = stroke.points.first()
        val r = (stroke.widthPx * DrawingGeometry.pressureMultiplier(pt.pressure)) / 2f
        drawCircle(
            color = drawColor,
            radius = r,
            center = pt.toOffset(),
            blendMode = blend
        )
        return
    }

    if (!stroke.isEraser && stroke.alpha >= 0.98f && DrawingGeometry.hasMeaningfulPressureVariation(stroke.points)) {
        val pts = stroke.points
        for (i in 0 until pts.size - 1) {
            val p0 = pts[i]
            val p1 = pts[i + 1]
            val segWidth = stroke.widthPx * DrawingGeometry.pressureMultiplier((p0.pressure + p1.pressure) / 2f)
            drawLine(
                color = drawColor,
                start = p0.toOffset(),
                end = p1.toOffset(),
                strokeWidth = segWidth,
                cap = StrokeCap.Round,
                blendMode = blend
            )
        }
    } else {
        drawPath(
            path = cachedPath,
            color = drawColor,
            style = Stroke(width = stroke.widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = blend
        )
    }
}
