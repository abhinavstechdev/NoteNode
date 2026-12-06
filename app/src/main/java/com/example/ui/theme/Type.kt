package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val DotMatrixFontFamily = FontFamily(
    Font(R.font.doto, FontWeight.Normal),
    Font(R.font.doto, FontWeight.Medium),
    Font(R.font.doto, FontWeight.Bold)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

enum class AppFontStyle(val label: String) {
    DEFAULT("Modern Sans"),
    MONO("Monospace"),
    EDITORIAL("Compact Clean")
}

enum class AppFontSizeScale(val label: String, val multiplier: Float) {
    SMALL("Small", 0.90f),
    MEDIUM("Medium", 1.00f),
    LARGE("Large", 1.15f)
}

fun buildNoteNodeTypography(
    fontStyle: AppFontStyle = AppFontStyle.DEFAULT,
    sizeScale: AppFontSizeScale = AppFontSizeScale.MEDIUM
): Typography {
    val bodyFamily = when (fontStyle) {
        AppFontStyle.DEFAULT -> InterFontFamily
        AppFontStyle.MONO -> JetBrainsMonoFontFamily
        AppFontStyle.EDITORIAL -> InterFontFamily
    }
    val s = sizeScale.multiplier
    return Typography(
        displayLarge = TextStyle(
            fontFamily = DotMatrixFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (36 * s).sp,
            lineHeight = (42 * s).sp,
            letterSpacing = 2.sp
        ),
        displayMedium = TextStyle(
            fontFamily = DotMatrixFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (28 * s).sp,
            lineHeight = (34 * s).sp,
            letterSpacing = 1.5.sp
        ),
        headlineLarge = TextStyle(
            fontFamily = DotMatrixFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (24 * s).sp,
            lineHeight = (30 * s).sp,
            letterSpacing = 1.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20 * s).sp,
            lineHeight = (26 * s).sp
        ),
        titleLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18 * s).sp,
            lineHeight = (24 * s).sp
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (15 * s).sp,
            lineHeight = (21 * s).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15 * s).sp,
            lineHeight = (22 * s).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13.5f * s).sp,
            lineHeight = (19 * s).sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (12 * s).sp,
            lineHeight = (17 * s).sp
        ),
        labelLarge = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (12 * s).sp,
            lineHeight = (16 * s).sp,
            letterSpacing = 1.2.sp
        ),
        labelMedium = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (11 * s).sp,
            lineHeight = (14 * s).sp,
            letterSpacing = 1.1.sp
        ),
        labelSmall = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (10 * s).sp,
            lineHeight = (13 * s).sp,
            letterSpacing = 1.sp
        )
    )
}
