package com.ak.launcher.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ak.launcher.R
import com.ak.launcher.core.model.FontPreset

val RajdhaniFontFamily = FontFamily(
    Font(R.font.rajdhani_regular, FontWeight.Normal),
    Font(R.font.rajdhani_medium, FontWeight.Medium),
    Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
    Font(R.font.rajdhani_bold, FontWeight.Bold),
)

val ShareTechMonoFontFamily = FontFamily(
    Font(R.font.share_tech_mono_regular, FontWeight.Normal),
)

@Immutable
data class AkTextStyles(
    val hudNumberLarge: TextStyle = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = 1.5.sp,
    ),
    val hudNumberMedium: TextStyle = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = 1.0.sp,
    ),
    val windowTitle: TextStyle = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 20.sp,
        letterSpacing = 2.0.sp,
    ),
    val menuItem: TextStyle = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.8.sp,
    ),
    val consoleLine: TextStyle = TextStyle(
        fontFamily = ShareTechMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.3.sp,
    ),
    val consoleCaption: TextStyle = TextStyle(
        fontFamily = ShareTechMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp,
    ),
)

fun buildAkTextStyles(fontPreset: FontPreset, textScale: Float): AkTextStyles {
    val scale = textScale.coerceIn(0.85f, 1.25f)
    val displayFamily = when (fontPreset) {
        FontPreset.RAJDHANI_MONO -> RajdhaniFontFamily
        FontPreset.MONO_ONLY -> ShareTechMonoFontFamily
        FontPreset.SANS_MONO -> FontFamily.SansSerif
    }
    val base = AkTextStyles()
    fun TextStyle.scaled(family: FontFamily): TextStyle = copy(
        fontFamily = family,
        fontSize = fontSize * scale,
        lineHeight = lineHeight * scale,
    )
    return AkTextStyles(
        hudNumberLarge = base.hudNumberLarge.scaled(displayFamily),
        hudNumberMedium = base.hudNumberMedium.scaled(displayFamily),
        windowTitle = base.windowTitle.scaled(displayFamily),
        menuItem = base.menuItem.scaled(displayFamily),
        consoleLine = base.consoleLine.scaled(ShareTechMonoFontFamily),
        consoleCaption = base.consoleCaption.scaled(ShareTechMonoFontFamily),
    )
}

val LocalAkTextStyles = staticCompositionLocalOf { AkTextStyles() }

val AkTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 34.sp,
        lineHeight = 38.sp,
        letterSpacing = 1.4.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = 1.6.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = 1.4.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 1.0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = ShareTechMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = ShareTechMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = ShareTechMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp,
    ),
)
