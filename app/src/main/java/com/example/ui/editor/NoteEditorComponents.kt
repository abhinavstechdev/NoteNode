package com.example.ui.editor

import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AttachmentEntity
import com.example.ui.components.MonochromeWaveform
import com.example.ui.components.NothingCheckbox
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors
import com.example.util.DateTimeUtils
import com.example.util.FileAttachmentHelper
import kotlinx.coroutines.delay
import java.io.File

data class EditableChecklistRow(
    val localKey: Long,
    val text: String,
    val isChecked: Boolean,
    val indentLevel: Int = 0
)

@Composable
fun ChecklistRowItem(
    item: EditableChecklistRow,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onTextChange: (String) -> Unit,
    onIndentChange: (Int) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (item.indentLevel * 20).dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.DragIndicator,
            contentDescription = "Reorder handle",
            tint = colors.textMuted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        NothingCheckbox(
            checked = item.isChecked,
            onCheckedChange = onToggle
        )
        Spacer(Modifier.width(12.dp))
        BasicTextField(
            value = item.text,
            onValueChange = onTextChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = if (item.isChecked) colors.textMuted else colors.textPrimary,
                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
            ),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (item.text.isEmpty()) {
                    Text(
                        text = "List item",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textMuted
                    )
                }
                inner()
            }
        )
        if (canMoveUp) {
            IconButton(onClick = onMoveUp, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up", tint = colors.textMuted, modifier = Modifier.size(14.dp))
            }
        }
        if (canMoveDown) {
            IconButton(onClick = onMoveDown, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down", tint = colors.textMuted, modifier = Modifier.size(14.dp))
            }
        }
        IconButton(
            onClick = { onIndentChange(if (item.indentLevel == 0) 1 else 0) },
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                if (item.indentLevel == 0) Icons.AutoMirrored.Outlined.FormatIndentIncrease else Icons.AutoMirrored.Outlined.FormatIndentDecrease,
                contentDescription = "Toggle indent",
                tint = colors.textMuted,
                modifier = Modifier.size(14.dp)
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Outlined.Close, contentDescription = "Remove item", tint = colors.textMuted, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
fun AudioAttachmentCard(
    attachment: AttachmentEntity,
    audioFile: File,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onUpdateTranscript: (String) -> Unit
) {
    val colors = LocalNoteNodeColors.current
    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var durationMs by remember { mutableIntStateOf(attachment.durationMs.toInt().coerceAtLeast(1000)) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var showRename by remember { mutableStateOf(false) }
    var showTranscript by remember { mutableStateOf(false) }

    val amplitudes = remember(attachment.waveformJson) {
        attachment.waveformJson.split(",").mapNotNull { it.toFloatOrNull() }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val mp = player
            if (mp != null && mp.isPlaying) {
                val total = mp.duration.coerceAtLeast(1)
                durationMs = total
                progress = (mp.currentPosition.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            }
            delay(100L)
        }
    }

    DisposableEffect(audioFile.absolutePath) {
        onDispose {
            runCatching { player?.release() }
            player = null
        }
    }

    fun togglePlay() {
        val current = player
        if (current != null && isPlaying) {
            runCatching { current.pause() }
            isPlaying = false
            return
        }
        if (current != null) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    current.playbackParams = PlaybackParams().setSpeed(speed)
                }
                current.start()
                isPlaying = true
            }
            return
        }
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(audioFile.absolutePath)
                prepare()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    playbackParams = PlaybackParams().setSpeed(speed)
                }
                setOnCompletionListener {
                    isPlaying = false
                    progress = 0f
                }
                start()
            }
            durationMs = mp.duration.coerceAtLeast(1000)
            player = mp
            isPlaying = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.cardSurface)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .clickable { togglePlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (isPlaying) "Pause audio" else "Play audio",
                    tint = colors.onAccent
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.displayName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                MonochromeWaveform(
                    amplitudes = amplitudes,
                    progress = progress,
                    onSeek = { ratio ->
                        progress = ratio
                        player?.let { mp ->
                            runCatching { mp.seekTo((mp.duration * ratio).toInt()) }
                        }
                    }
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${speed}x",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = colors.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                        .clickable {
                            val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                            val next = speeds[(speeds.indexOf(speed) + 1) % speeds.size]
                            speed = next
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && isPlaying) {
                                runCatching { player?.playbackParams = PlaybackParams().setSpeed(next) }
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = DateTimeUtils.formatDurationMs(durationMs.toLong()),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = colors.textMuted
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { showTranscript = !showTranscript }) {
                Text(
                    if (attachment.extractedText.isBlank()) "ADD TRANSCRIPT" else if (showTranscript) "HIDE TRANSCRIPT" else "VIEW TRANSCRIPT",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = colors.textSecondary
                )
            }
            Row {
                IconButton(onClick = { showRename = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Rename recording", tint = colors.textMuted, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = {
                    runCatching { player?.release() }
                    player = null
                    onDelete()
                }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete recording", tint = colors.accent, modifier = Modifier.size(16.dp))
                }
            }
        }
        if (showTranscript) {
            var draft by remember(attachment.extractedText) { mutableStateOf(attachment.extractedText) }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Voice transcript") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { onUpdateTranscript(draft) }) { Text("SAVE TRANSCRIPT") }
            }
        }
    }

    if (showRename) {
        var name by remember { mutableStateOf(attachment.displayName) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("RENAME RECORDING") },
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
fun DocumentAttachmentCard(
    attachment: AttachmentEntity,
    file: File,
    onRename: (String) -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalNoteNodeColors.current
    var showRename by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardSurface)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .clickable { FileAttachmentHelper.openFileExternal(context, file, attachment.mimeType) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.AttachFile, contentDescription = "Document", tint = colors.accent)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(attachment.displayName, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, maxLines = 1)
            Text(
                text = "${attachment.mimeType.substringAfterLast('/').uppercase()} • ${DateTimeUtils.formatBytes(attachment.sizeBytes)}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = colors.textMuted
            )
        }
        IconButton(onClick = { showRename = true }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Outlined.Edit, contentDescription = "Rename", tint = colors.textMuted, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = {
            FileAttachmentHelper.shareFile(context, file, attachment.mimeType, attachment.displayName)
        }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Outlined.Share, contentDescription = "Share", tint = colors.textMuted, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Outlined.Delete, contentDescription = "Remove", tint = colors.accent, modifier = Modifier.size(16.dp))
        }
    }

    if (showRename) {
        var name by remember { mutableStateOf(attachment.displayName) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("RENAME DOCUMENT") },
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
fun RichFormattingToolbar(
    currentAlignment: String,
    isMarkdownMode: Boolean,
    onInsertSyntax: (prefix: String, suffix: String) -> Unit,
    onInsertBlock: (String) -> Unit,
    onAlignmentChange: (String) -> Unit,
    onToggleMarkdown: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.elevatedSurface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FormatChip("B", FontWeight.Bold) { onInsertSyntax("**", "**") }
        FormatChip("I", FontWeight.Normal) { onInsertSyntax("*", "*") }
        FormatChip("U") { onInsertSyntax("<u>", "</u>") }
        FormatChip("S") { onInsertSyntax("~~", "~~") }
        FormatChip("HI") { onInsertSyntax("==", "==") }
        FormatChip("H1") { onInsertBlock("# ") }
        FormatChip("H2") { onInsertBlock("## ") }
        FormatChip("• LIST") { onInsertBlock("• ") }
        FormatChip("1. LIST") { onInsertBlock("1. ") }
        FormatChip("QUOTE") { onInsertBlock("> ") }
        FormatChip("CODE") { onInsertSyntax("```\n", "\n```") }
        FormatChip("HR") { onInsertBlock("\n---\n") }
        FormatChip("TABLE") { onInsertBlock("\n| Column 1 | Column 2 |\n| --- | --- |\n| Item | Value |\n") }
        FormatChip("LINK") { onInsertSyntax("[", "](https://)") }
        FormatChip(if (currentAlignment == "START") "ALIGN:L" else if (currentAlignment == "CENTER") "ALIGN:C" else "ALIGN:R") {
            val next = when (currentAlignment) {
                "START" -> "CENTER"
                "CENTER" -> "END"
                else -> "START"
            }
            onAlignmentChange(next)
        }
        FormatChip(if (isMarkdownMode) "MD:ON" else "MD:OFF", isAccent = isMarkdownMode) {
            onToggleMarkdown()
        }
    }
}

@Composable
private fun FormatChip(
    label: String,
    weight: FontWeight = FontWeight.Medium,
    isAccent: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalNoteNodeColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isAccent) colors.accent else colors.cardSurface)
            .border(1.dp, if (isAccent) colors.accent else colors.border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = weight,
            fontSize = 11.sp,
            color = if (isAccent) colors.onAccent else colors.textPrimary
        )
    }
}

@Composable
fun MarkdownRichRenderer(
    text: String,
    baseStyle: TextStyle,
    modifier: Modifier = Modifier
) {
    val colors = LocalNoteNodeColors.current
    val lines = text.lines()
    var inCodeBlock = false
    val codeBuffer = mutableListOf<String>()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                if (inCodeBlock) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.elevatedSurface)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = codeBuffer.joinToString("\n"),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            color = colors.textPrimary
                        )
                    }
                    codeBuffer.clear()
                    inCodeBlock = false
                } else {
                    inCodeBlock = true
                }
                return@forEach
            }
            if (inCodeBlock) {
                codeBuffer.add(rawLine)
                return@forEach
            }

            when {
                trimmed == "---" || trimmed == "***" -> {
                    HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 6.dp))
                }
                trimmed.startsWith("# ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("# "), colors.accent, colors.elevatedSurface),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                }
                trimmed.startsWith("## ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("## "), colors.accent, colors.elevatedSurface),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }
                trimmed.startsWith("> ") -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.cardSurface)
                            .padding(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(20.dp)
                                .background(colors.accent)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = parseInlineMarkdown(trimmed.removePrefix("> "), colors.accent, colors.elevatedSurface),
                            style = baseStyle.copy(fontStyle = FontStyle.Italic),
                            color = colors.textSecondary
                        )
                    }
                }
                trimmed.startsWith("|") && trimmed.endsWith("|") -> {
                    val cells = trimmed.trim('|').split("|").map { it.trim() }
                    if (!cells.all { it.all { ch -> ch == '-' || ch == ':' } }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, colors.border)
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            cells.forEach { cell ->
                                Text(
                                    text = cell,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                else -> {
                    Text(
                        text = parseInlineMarkdown(rawLine, colors.accent, colors.elevatedSurface),
                        style = baseStyle,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

private fun parseInlineMarkdown(input: String, accentColor: Color, highlightBg: Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < input.length) {
            when {
                input.startsWith("**", i) -> {
                    val end = input.indexOf("**", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(input.substring(i + 2, end)) }
                        i = end + 2
                    } else { append(input[i]); i++ }
                }
                input.startsWith("~~", i) -> {
                    val end = input.indexOf("~~", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(input.substring(i + 2, end)) }
                        i = end + 2
                    } else { append(input[i]); i++ }
                }
                input.startsWith("==", i) -> {
                    val end = input.indexOf("==", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(background = accentColor.copy(alpha = 0.28f))) { append(input.substring(i + 2, end)) }
                        i = end + 2
                    } else { append(input[i]); i++ }
                }
                input.startsWith("<u>", i) -> {
                    val end = input.indexOf("</u>", i + 3)
                    if (end != -1) {
                        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(input.substring(i + 3, end)) }
                        i = end + 4
                    } else { append(input[i]); i++ }
                }
                input.startsWith("*", i) -> {
                    val end = input.indexOf("*", i + 1)
                    if (end != -1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(input.substring(i + 1, end)) }
                        i = end + 1
                    } else { append(input[i]); i++ }
                }
                input.startsWith("`", i) -> {
                    val end = input.indexOf("`", i + 1)
                    if (end != -1) {
                        withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = highlightBg)) { append(input.substring(i + 1, end)) }
                        i = end + 1
                    } else { append(input[i]); i++ }
                }
                else -> {
                    append(input[i])
                    i++
                }
            }
        }
    }
}
