package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.data.local.AttachmentEntity
import com.example.data.local.AttachmentType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors
import com.example.ui.theme.NothingRed
import com.example.util.FileAttachmentHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ImageViewerDialog(
    attachment: AttachmentEntity,
    displayFile: File,
    onDismiss: () -> Unit,
    onEditDrawing: (() -> Unit)? = null,
    onImageModified: () -> Unit,
    onTextExtracted: (String) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalNoteNodeColors.current

    var imageVersion by remember { mutableIntStateOf(0) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var extractedText by remember { mutableStateOf(attachment.extractedText) }
    var isExtracting by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showCropDialog by remember { mutableStateOf(false) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    BackHandler(onBack = onDismiss)

    val saveCopyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(attachment.mimeType.ifBlank { "image/png" })
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        displayFile.inputStream().use { inp -> inp.copyTo(out) }
                    } != null
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    actionFeedback = if (ok) "Copy saved" else "Unable to save copy"
                }
            }
        }
    }

    val fileExists = remember(displayFile.absolutePath, imageVersion, retryNonce) {
        displayFile.exists() && displayFile.length() > 0L
    }

    val imageRequest = remember(displayFile.absolutePath, displayFile.lastModified(), imageVersion, retryNonce) {
        val cacheKey = "${displayFile.absolutePath}_${displayFile.lastModified()}_${imageVersion}_$retryNonce"
        ImageRequest.Builder(context)
            .data(displayFile)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .crossfade(false)
            .build()
    }
    val painter = rememberAsyncImagePainter(model = imageRequest)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                // Consume background clicks so underlying editor doesn't receive stray taps
                detectTapGestures { }
            }
            .systemBarsPadding()
            .testTag("image_viewer_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Top bar with ellipsized filename
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("viewer_close_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close viewer", tint = Color.White)
                }
                Text(
                    text = attachment.displayName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .testTag("viewer_title_text")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showRename = true }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Rename", tint = Color.White)
                    }
                    IconButton(onClick = {
                        FileAttachmentHelper.shareFile(context, displayFile, attachment.mimeType, attachment.displayName)
                    }) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share", tint = Color.White)
                    }
                    IconButton(onClick = {
                        onDelete()
                        onDismiss()
                    }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = NothingRed)
                    }
                }
            }

            if (actionFeedback != null) {
                Text(
                    text = actionFeedback!!,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = NothingRed,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            // Zoomable & Pannable Image Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (zoomScale * zoom).coerceIn(1f, 5f)
                            zoomScale = nextScale
                            panOffset = if (nextScale <= 1.01f) Offset.Zero else panOffset + pan
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (zoomScale > 1.2f) {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                } else {
                                    zoomScale = 2.5f
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (attachment.type == AttachmentType.DRAWING.name) {
                    // Subtle checkerboard behind drawings so transparent PNGs show both white & black ink
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val tile = 16.dp.toPx()
                        val cols = (size.width / tile).toInt() + 1
                        val rows = (size.height / tile).toInt() + 1
                        val c1 = Color(0xFF131313)
                        val c2 = Color(0xFF1B1B1B)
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
                }

                if (!fileExists) {
                    ViewerErrorState(
                        message = "Attachment file is missing or empty.",
                        onRetry = { retryNonce++ }
                    )
                } else {
                    Image(
                        painter = painter,
                        contentDescription = attachment.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = zoomScale,
                                scaleY = zoomScale,
                                translationX = panOffset.x,
                                translationY = panOffset.y
                            )
                            .testTag("viewer_image")
                    )

                    when (painter.state) {
                        is AsyncImagePainter.State.Loading -> {
                            CircularProgressIndicator(color = NothingRed, strokeWidth = 2.dp)
                        }
                        is AsyncImagePainter.State.Error -> {
                            ViewerErrorState(
                                message = "Unable to decode image preview.",
                                onRetry = { retryNonce++ }
                            )
                        }
                        else -> Unit
                    }
                }

                if (zoomScale > 1.05f) {
                    OutlinedButton(
                        onClick = {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        Icon(Icons.Outlined.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("RESET ZOOM", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                    }
                }
            }

            if (extractedText.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF141414))
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Text("EXTRACTED TEXT", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = NothingRed)
                        Spacer(Modifier.height(4.dp))
                        Text(extractedText, style = MaterialTheme.typography.bodySmall, color = Color.White, maxLines = 4)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bottom Action Row — safely padded above system navigation bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 4.dp)
                    .testTag("viewer_bottom_actions"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onEditDrawing != null) {
                    Button(
                        onClick = onEditDrawing,
                        colors = ButtonDefaults.buttonColors(containerColor = NothingRed, contentColor = Color.White),
                        modifier = Modifier.testTag("viewer_edit_drawing_btn")
                    ) {
                        Icon(Icons.Outlined.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("EDIT SKETCH", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                    }
                }
                OutlinedButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            if (FileAttachmentHelper.rotateImageFile90(displayFile)) {
                                withContext(Dispatchers.Main) {
                                    imageVersion++
                                    onImageModified()
                                }
                            }
                        }
                    },
                    enabled = fileExists
                ) {
                    Icon(Icons.Outlined.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ROTATE 90°", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                }
                OutlinedButton(
                    onClick = { showCropDialog = true },
                    enabled = fileExists
                ) {
                    Icon(Icons.Outlined.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("CROP", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                }
                OutlinedButton(
                    onClick = { saveCopyLauncher.launch(attachment.displayName) },
                    enabled = fileExists
                ) {
                    Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SAVE COPY", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                }
                Button(
                    onClick = {
                        isExtracting = true
                        scope.launch {
                            val text = withContext(Dispatchers.IO) {
                                FileAttachmentHelper.extractTextFromImage(context, displayFile)
                            }
                            isExtracting = false
                            extractedText = text.ifBlank { "No recognizable text found in image." }
                            if (text.isNotBlank()) onTextExtracted(text)
                        }
                    },
                    enabled = !isExtracting && fileExists,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (onEditDrawing != null) Color(0xFF1F1F1F) else NothingRed,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Outlined.TextFields, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isExtracting) "SCANNING..." else "EXTRACT TEXT", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                }
            }
        }
    }

    if (showCropDialog) {
        AlertDialog(
            onDismissRequest = { showCropDialog = false },
            title = { Text("CROP IMAGE", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        showCropDialog = false
                        scope.launch(Dispatchers.IO) {
                            if (FileAttachmentHelper.cropImageFileCenterFraction(displayFile, 0.1f, 0.1f, 0.9f, 0.9f)) {
                                withContext(Dispatchers.Main) {
                                    imageVersion++
                                    onImageModified()
                                }
                            }
                        }
                    }) { Text("TRIM MARGINS (10%)") }
                    TextButton(onClick = {
                        showCropDialog = false
                        scope.launch(Dispatchers.IO) {
                            if (FileAttachmentHelper.cropImageFileCenterFraction(displayFile, 0.15f, 0.15f, 0.85f, 0.85f)) {
                                withContext(Dispatchers.Main) {
                                    imageVersion++
                                    onImageModified()
                                }
                            }
                        }
                    }) { Text("CENTER FOCUS (70%)") }
                    TextButton(onClick = {
                        showCropDialog = false
                        scope.launch(Dispatchers.IO) {
                            if (FileAttachmentHelper.cropImageFileCenterFraction(displayFile, 0.2f, 0.2f, 0.8f, 0.8f)) {
                                withContext(Dispatchers.Main) {
                                    imageVersion++
                                    onImageModified()
                                }
                            }
                        }
                    }) { Text("TIGHT CROP (60%)") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCropDialog = false }) { Text("CANCEL") }
            }
        )
    }

    if (showRename) {
        var name by remember { mutableStateOf(attachment.displayName) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("RENAME ATTACHMENT") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) onRename(name)
                    showRename = false
                }) { Text("SAVE") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("CANCEL") } }
        )
    }
}

@Composable
private fun ViewerErrorState(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF141414))
            .border(1.dp, Color(0xFF2B2B2B), RoundedCornerShape(14.dp))
            .padding(20.dp)
    ) {
        Icon(Icons.Outlined.BrokenImage, contentDescription = null, tint = NothingRed, modifier = Modifier.size(32.dp))
        Text(text = message, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = Color.White)
        OutlinedButton(onClick = onRetry) {
            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("RETRY", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
        }
    }
}
