package com.youtubly.app.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import com.youtubly.app.R

/** Booky's font: Cairo with tighter lines. Regular and bold; the weights in between use the nearer one. */
private val Latin = FontFamily(Font(R.font.booky_ui_regular, FontWeight.Normal), Font(R.font.booky_ui_bold, FontWeight.Bold))

/** The same font with the digits drawn as Arabic ones, for pages shown in Arabic. */
private val Arabic = FontFamily(Font(R.font.booky_ui_ar_regular, FontWeight.Normal), Font(R.font.booky_ui_ar_bold, FontWeight.Bold))

/**
 * Two rules that matter for Arabic:
 *  - letterSpacing stays 0: any other value breaks the joined letters apart on Android.
 *  - the text direction follows the text itself, so an Arabic title lays out right-to-left (punctuation lands on the
 *    correct side) while English text is unchanged.
 */
private fun typography(family: FontFamily): Typography {
    fun style(weight: FontWeight, size: Int, lineHeight: Int) = TextStyle(
        fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = lineHeight.sp,
        letterSpacing = 0.sp, textDirection = TextDirection.Content
    )
    return Typography(
        displayLarge = style(FontWeight.Bold, 44, 52),
        displayMedium = style(FontWeight.Bold, 38, 46),
        displaySmall = style(FontWeight.Bold, 34, 40),
        headlineLarge = style(FontWeight.Bold, 30, 38),
        headlineMedium = style(FontWeight.Bold, 26, 34),
        headlineSmall = style(FontWeight.Bold, 22, 30),
        titleLarge = style(FontWeight.Bold, 20, 28),
        titleMedium = style(FontWeight.Bold, 15, 22),
        titleSmall = style(FontWeight.Bold, 13, 19),
        bodyLarge = style(FontWeight.Normal, 15, 23),
        bodyMedium = style(FontWeight.Normal, 14, 21),
        bodySmall = style(FontWeight.Normal, 12, 18),
        labelLarge = style(FontWeight.Bold, 14, 20),
        labelMedium = style(FontWeight.Normal, 12, 16),
        labelSmall = style(FontWeight.Bold, 10, 14)
    )
}

val YoutublyTypography = typography(Latin)
val ArabicTypography = typography(Arabic)
