package com.youtubly.app.presentation.look

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.youtubly.app.look.Corners
import com.youtubly.app.look.GradientMath
import com.youtubly.app.look.ThemeCatalog
import com.youtubly.app.presentation.theme.CoverShape
import com.youtubly.app.presentation.theme.brush
import com.youtubly.app.presentation.theme.drawPattern
import com.youtubly.app.presentation.theme.patternPath
import com.youtubly.app.presentation.theme.toCompose

/** A small drawing of the app in one theme: title band, a video card, two tiles and the bottom bar. */
@Composable
internal fun ThemePreview(theme: String, night: Boolean, accent: String, pattern: String, corners: String, gradients: Boolean, modifier: Modifier = Modifier) {
    val colors = remember(theme, night, accent) { ThemeCatalog.colors(theme, night, accent) }
    val c = remember(colors, night) { colors.toCompose(night) }
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val round = when (corners) { Corners.SQUARE -> 0.35f; Corners.ROUND -> 1.45f; else -> 1f }
    Canvas(modifier.clip(CoverShape)) {
        scale(if (mirrored) -1f else 1f, 1f) {
            val r = 5f * round
            if (gradients) drawRect(GradientMath.pageFlow(theme).brush(GradientMath.page(theme, colors), size)) else drawRect(c.kBackground)
            drawPattern(pattern, patternPath(pattern, size, density, PATTERN_SCALE), c.kAccentDark, GradientMath.isLight(colors.kBackground), PATTERN_SCALE)
            bar(0f, 0f, 1f, 0.16f, c.kPrimary, 0f)
            bar(0.09f, 0.06f, 0.46f, 0.10f, c.kOnPrimary, 2f)
            // a video: picture with a play sign and progress, title and channel under it
            bar(0.08f, 0.21f, 0.92f, 0.56f, c.kCardBg, r)
            bar(0.13f, 0.245f, 0.87f, 0.44f, c.kSurfaceVariant, r * 0.6f)
            play(0.5f, 0.34f, 0.05f, c.kAccent)
            bar(0.13f, 0.43f, 0.87f, 0.443f, c.kProgressTrack, 0f)
            bar(0.13f, 0.43f, 0.52f, 0.443f, c.kAccent, 0f)
            bar(0.13f, 0.475f, 0.66f, 0.497f, c.kTextPrimary, 2f)
            bar(0.13f, 0.52f, 0.44f, 0.536f, c.kTextSecondary, 2f)
            // a main button and a selected chip
            bar(0.08f, 0.62f, 0.48f, 0.72f, c.kBrand, 8f)
            bar(0.17f, 0.66f, 0.39f, 0.68f, c.kOnBrand, 2f)
            bar(0.52f, 0.62f, 0.92f, 0.72f, c.kAccent, 8f)
            bar(0.61f, 0.66f, 0.83f, 0.68f, c.kTextOnAccent, 2f)
            bar(0.08f, 0.81f, 0.92f, 0.93f, c.kSurface, 8f)
            for (i in 0..3) drawCircle(if (i == 0) c.kAccentDark else c.kTextSecondary.copy(alpha = 0.4f), 0.028f * size.width, Offset((0.20f + i * 0.20f) * size.width, 0.87f * size.height))
        }
    }
}

private const val PATTERN_SCALE = 0.32f

private fun DrawScope.bar(l: Float, t: Float, r: Float, b: Float, color: Color, radius: Float) =
    drawRoundRect(color, Offset(l * size.width, t * size.height), Size((r - l) * size.width, (b - t) * size.height), CornerRadius(radius * density, radius * density))

private fun DrawScope.play(cx: Float, cy: Float, half: Float, color: Color) {
    val x = cx * size.width; val y = cy * size.height; val h = half * size.height
    drawPath(Path().apply { moveTo(x - h * 0.7f, y - h); lineTo(x + h, y); lineTo(x - h * 0.7f, y + h); close() }, color)
}
