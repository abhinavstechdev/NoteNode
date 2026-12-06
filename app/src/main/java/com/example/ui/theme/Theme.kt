package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class AppThemeMode(val label: String) {
    AMOLED_BLACK("AMOLED Black"),
    LIGHT("Light"),
    SYSTEM("Follow System")
}

enum class AppAccentColor(val label: String, val color: Color) {
    NOTHING_RED("Nothing Red", NothingRed),
    MONOCHROME("Monochrome", AccentMonochrome),
    AMBER("Amber", AccentAmber),
    SIGNAL_BLUE("Signal Blue", AccentBlue),
    EMERALD("Emerald", AccentEmerald)
}

enum class CardAppearance(val label: String) {
    BORDERED("Thin Border"),
    ELEVATED("Elevated Surface"),
    MINIMAL("Flat Minimal")
}

data class NoteNodeExtendedColors(
    val isDark: Boolean,
    val background: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val cardAppearance: CardAppearance,
    val compactSpacing: Boolean
)

val LocalNoteNodeColors = staticCompositionLocalOf {
    NoteNodeExtendedColors(
        isDark = true,
        background = AmoledBlack,
        cardSurface = SecondaryBlack,
        elevatedSurface = ElevatedDark,
        border = BorderDark,
        textPrimary = TextPrimaryDark,
        textSecondary = TextSecondaryDark,
        textMuted = TextMutedDark,
        accent = NothingRed,
        onAccent = Color.White,
        cardAppearance = CardAppearance.BORDERED,
        compactSpacing = false
    )
}

val NoteNodeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NoteNodeTheme(
    themeMode: AppThemeMode = AppThemeMode.AMOLED_BLACK,
    accentColor: AppAccentColor = AppAccentColor.NOTHING_RED,
    fontStyle: AppFontStyle = AppFontStyle.DEFAULT,
    fontSizeScale: AppFontSizeScale = AppFontSizeScale.MEDIUM,
    cardAppearance: CardAppearance = CardAppearance.BORDERED,
    compactSpacing: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.AMOLED_BLACK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val effectiveAccent = if (!isDark && accentColor == AppAccentColor.MONOCHROME) {
        Color(0xFF111111)
    } else {
        accentColor.color
    }
    val onAccent = if (accentColor == AppAccentColor.MONOCHROME && isDark) {
        Color.Black
    } else {
        Color.White
    }

    val extended = if (isDark) {
        NoteNodeExtendedColors(
            isDark = true,
            background = AmoledBlack,
            cardSurface = SecondaryBlack,
            elevatedSurface = ElevatedDark,
            border = BorderDark,
            textPrimary = TextPrimaryDark,
            textSecondary = TextSecondaryDark,
            textMuted = TextMutedDark,
            accent = effectiveAccent,
            onAccent = onAccent,
            cardAppearance = cardAppearance,
            compactSpacing = compactSpacing
        )
    } else {
        NoteNodeExtendedColors(
            isDark = false,
            background = LightBackground,
            cardSurface = LightSurface,
            elevatedSurface = LightSurfaceElevated,
            border = LightBorder,
            textPrimary = TextPrimaryLight,
            textSecondary = TextSecondaryLight,
            textMuted = TextMutedLight,
            accent = effectiveAccent,
            onAccent = onAccent,
            cardAppearance = cardAppearance,
            compactSpacing = compactSpacing
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = effectiveAccent,
            onPrimary = onAccent,
            secondary = TextSecondaryDark,
            onSecondary = AmoledBlack,
            background = AmoledBlack,
            onBackground = TextPrimaryDark,
            surface = SecondaryBlack,
            onSurface = TextPrimaryDark,
            surfaceVariant = ElevatedDark,
            onSurfaceVariant = TextSecondaryDark,
            outline = BorderDark,
            outlineVariant = BorderDark,
            error = NothingRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = effectiveAccent,
            onPrimary = onAccent,
            secondary = TextSecondaryLight,
            onSecondary = LightSurface,
            background = LightBackground,
            onBackground = TextPrimaryLight,
            surface = LightSurface,
            onSurface = TextPrimaryLight,
            surfaceVariant = LightSurfaceElevated,
            onSurfaceVariant = TextSecondaryLight,
            outline = LightBorder,
            outlineVariant = LightBorder,
            error = NothingRed,
            onError = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.Transparent.toArgb()
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    val typography = buildNoteNodeTypography(fontStyle, fontSizeScale)

    CompositionLocalProvider(LocalNoteNodeColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = NoteNodeShapes,
            content = content
        )
    }
}
