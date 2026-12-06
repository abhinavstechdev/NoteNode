package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CardAppearance
import com.example.ui.theme.DotMatrixFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors

@Composable
fun DotMatrixHeading(
    text: String,
    modifier: Modifier = Modifier,
    showRedPeriod: Boolean = true,
    fontSize: TextUnit = 32.sp
) {
    val colors = LocalNoteNodeColors.current
    val annotated = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = colors.textPrimary,
                fontFamily = DotMatrixFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = fontSize,
                letterSpacing = 2.sp
            )
        ) {
            append(text.uppercase())
        }
        if (showRedPeriod) {
            withStyle(
                SpanStyle(
                    color = colors.accent,
                    fontFamily = DotMatrixFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = fontSize
                )
            ) {
                append(".")
            }
        }
    }
    Text(
        text = annotated,
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun DottedFolderIcon(
    modifier: Modifier = Modifier,
    tint: Color = LocalNoteNodeColors.current.textPrimary,
    size: Dp = 24.dp
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Folder icon" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(
            width = w * 0.08f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.06f, w * 0.11f), 0f)
        )
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.10f, h * 0.24f)
            lineTo(w * 0.38f, h * 0.24f)
            lineTo(w * 0.48f, h * 0.34f)
            lineTo(w * 0.90f, h * 0.34f)
            lineTo(w * 0.90f, h * 0.80f)
            lineTo(w * 0.10f, h * 0.80f)
            close()
        }
        drawPath(path = path, color = tint, style = stroke)
    }
}

@Composable
fun DottedTagIcon(
    modifier: Modifier = Modifier,
    tint: Color = LocalNoteNodeColors.current.textPrimary,
    size: Dp = 22.dp
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Tag icon" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(
            width = w * 0.08f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.06f, w * 0.10f), 0f)
        )
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.14f, h * 0.14f)
            lineTo(w * 0.52f, h * 0.14f)
            lineTo(w * 0.88f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.88f)
            lineTo(w * 0.14f, h * 0.52f)
            close()
        }
        drawPath(path = path, color = tint, style = stroke)
        drawCircle(
            color = tint,
            radius = w * 0.065f,
            center = Offset(w * 0.32f, h * 0.32f)
        )
    }
}

@Composable
fun NothingCheckbox(
    checked: Boolean,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false
) {
    val colors = LocalNoteNodeColors.current
    val bgColor by animateColorAsState(
        targetValue = if (checked) colors.accent else Color.Transparent,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "checkbox_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.textSecondary,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "checkbox_border"
    )
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(5.dp))
            .clickable(onClick = onCheckedChange),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Completed",
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NothingCard(
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    customBackgroundColor: Color? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalNoteNodeColors.current
    val containerColor = customBackgroundColor ?: when (colors.cardAppearance) {
        CardAppearance.BORDERED -> colors.cardSurface
        CardAppearance.ELEVATED -> colors.elevatedSurface
        CardAppearance.MINIMAL -> colors.background
    }
    val borderColor = when {
        isSelected -> colors.accent
        colors.cardAppearance == CardAppearance.MINIMAL -> colors.border.copy(alpha = 0.55f)
        else -> colors.border
    }
    val borderStroke = BorderStroke(
        width = if (isSelected) 1.5.dp else 1.dp,
        color = borderColor
    )
    val paddingValue = if (colors.compactSpacing) 12.dp else 16.dp

    val clickModifier = when {
        onClick != null && onLongClick != null -> Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .then(clickModifier),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = borderStroke
    ) {
        Column(
            modifier = Modifier.padding(paddingValue),
            content = content
        )
    }
}

@Composable
fun MonochromeWaveform(
    amplitudes: List<Float>,
    progress: Float,
    onSeek: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalNoteNodeColors.current
    val bars = amplitudes.ifEmpty {
        listOf(0.25f, 0.5f, 0.7f, 0.35f, 0.85f, 0.6f, 0.4f, 0.9f, 0.55f, 0.3f, 0.75f, 0.45f, 0.65f, 0.8f, 0.4f, 0.5f, 0.3f, 0.6f)
    }
    Canvas(
        modifier = modifier
            .height(34.dp)
            .fillMaxWidth()
            .then(
                if (onSeek != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeek(ratio)
                        }
                    }
                } else Modifier
            )
    ) {
        val count = bars.size
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
        bars.forEachIndexed { index, amp ->
            val fraction = (index + 0.5f) / count.toFloat()
            val barColor = if (fraction <= progress) colors.accent else colors.textMuted
            val barHeight = (size.height * amp.coerceIn(0.15f, 1f))
            val top = (size.height - barHeight) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(index * (barWidth + gap), top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

enum class EmptyStateType {
    NOTES, FOLDERS, TAGS, REMINDERS, ARCHIVE, TRASH, SEARCH
}

@Composable
fun DottedEmptyState(
    type: EmptyStateType,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalNoteNodeColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(88.dp)) {
            val w = size.width
            val h = size.height
            val dotRadius = 2.6.dp.toPx()
            val step = 10.dp.toPx()
            // Subtle dot grid background
            var y = step
            while (y < h) {
                var x = step
                while (x < w) {
                    val distFromCenter = kotlin.math.hypot(x - w / 2f, y - h / 2f)
                    if (distFromCenter < w * 0.44f) {
                        drawCircle(
                            color = colors.border,
                            radius = 1.3.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                    x += step
                }
                y += step
            }
            // Central dotted silhouette
            val stroke = Stroke(
                width = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()), 0f)
            )
            when (type) {
                EmptyStateType.NOTES, EmptyStateType.ARCHIVE, EmptyStateType.TRASH -> {
                    drawRoundRect(
                        color = colors.textSecondary,
                        topLeft = Offset(w * 0.24f, h * 0.16f),
                        size = Size(w * 0.52f, h * 0.68f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = stroke
                    )
                }
                EmptyStateType.FOLDERS -> {
                    drawRoundRect(
                        color = colors.textSecondary,
                        topLeft = Offset(w * 0.15f, h * 0.26f),
                        size = Size(w * 0.70f, h * 0.50f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = stroke
                    )
                }
                EmptyStateType.TAGS, EmptyStateType.REMINDERS, EmptyStateType.SEARCH -> {
                    drawCircle(
                        color = colors.textSecondary,
                        radius = w * 0.30f,
                        center = Offset(w * 0.5f, h * 0.5f),
                        style = stroke
                    )
                }
            }
            // Signature red dot accent
            drawCircle(
                color = colors.accent,
                radius = dotRadius * 1.6f,
                center = Offset(w * 0.70f, h * 0.28f)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = title.uppercase(),
            fontFamily = DotMatrixFontFamily,
            fontSize = 18.sp,
            letterSpacing = 1.5.sp,
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.testTag("empty_state_action")
            ) {
                Text(
                    text = actionLabel.uppercase(),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

enum class MainNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    NOTES("notes", "NOTES", Icons.Outlined.Description),
    FOLDERS("folders", "FOLDERS", Icons.Outlined.Folder),
    REMINDERS("reminders", "REMINDERS", Icons.Outlined.Notifications),
    SETTINGS("settings", "SETTINGS", Icons.Outlined.Settings)
}

@Composable
fun NothingBottomNavBar(
    currentRoute: String?,
    onNavigate: (MainNavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNoteNodeColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.7f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainNavDestination.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                val tint = if (selected) colors.accent else colors.textSecondary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onNavigate(dest) }
                        .padding(vertical = 6.dp)
                        .testTag("nav_${dest.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = dest.label,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.9.sp,
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun NothingNavigationRail(
    currentRoute: String?,
    onNavigate: (MainNavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNoteNodeColors.current
    Row(modifier = modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = colors.background,
            contentColor = colors.textPrimary,
            modifier = Modifier.padding(top = 12.dp)
        ) {
            MainNavDestination.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                NavigationRailItem(
                    selected = selected,
                    onClick = { onNavigate(dest) },
                    icon = {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label
                        )
                    },
                    label = {
                        Text(
                            text = dest.label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.8.sp
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = colors.accent,
                        selectedTextColor = colors.accent,
                        unselectedIconColor = colors.textSecondary,
                        unselectedTextColor = colors.textSecondary,
                        indicatorColor = colors.accent.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.testTag("rail_${dest.route}")
                )
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(colors.border.copy(alpha = 0.7f))
        )
    }
}
