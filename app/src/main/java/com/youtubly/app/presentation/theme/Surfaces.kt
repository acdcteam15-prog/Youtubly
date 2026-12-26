package com.youtubly.app.presentation.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.youtubly.app.look.Flow
import com.youtubly.app.look.GradientMath
import com.youtubly.app.look.Pattern
import kotlin.math.cos
import kotlin.math.sin

/** The ends of a gradient over [s], for an Android gradient direction. */
internal fun Flow.brush(colors: List<Int>, s: Size): Brush {
    val (a, b) = when (this) {
        Flow.TOP_BOTTOM -> Offset.Zero to Offset(0f, s.height)
        Flow.BOTTOM_TOP -> Offset(0f, s.height) to Offset.Zero
        Flow.TL_BR -> Offset.Zero to Offset(s.width, s.height)
        Flow.TR_BL -> Offset(s.width, 0f) to Offset(0f, s.height)
        Flow.BL_TR -> Offset(0f, s.height) to Offset(s.width, 0f)
        Flow.BR_TL -> Offset(s.width, s.height) to Offset.Zero
    }
    return Brush.linearGradient(colors.map { Color(it) }, a, b)
}

/** The page behind everything: flat kBackground, or the theme's gradient, with the chosen pattern over it. */
fun Modifier.pageBackground(): Modifier = composed {
    val shown = Tokens.look; val c = Tokens.c
    drawWithCache {
        val flat = SolidColor(c.kBackground)
        val fill = if (shown.look.gradients) GradientMath.pageFlow(shown.look.theme).brush(GradientMath.page(shown.look.theme, shown.colors), size) else flat
        val pattern = patternPath(shown.look.pattern, size, density)
        onDrawBehind {
            drawRect(fill)
            drawPattern(shown.look.pattern, pattern, c.kAccentDark, GradientMath.isLight(shown.colors.kBackground))
        }
    }
}

/** A card or tile: flat [color], or washed with the theme's colours when gradients are on. Clip it to a shape first. */
fun Modifier.cardFill(color: Color): Modifier = composed {
    val shown = Tokens.look
    if (!shown.look.gradients) return@composed background(color)
    drawWithCache {
        val fill = GradientMath.cardFlow(shown.look.theme).brush(GradientMath.card(shown.look.theme, shown.colors, color.toArgb()), size)
        onDrawBehind { drawRect(fill) }
    }
}

/** The big card of a page. */
fun Modifier.heroFill(): Modifier = composed { background(Brush.horizontalGradient(listOf(Tokens.c.kHeroStart, Tokens.c.kHeroEnd))) }

/** The coloured band behind a page's title and behind the clock. */
fun Modifier.headerBand(): Modifier = composed {
    val shown = Tokens.look
    if (shown.look.gradients) background(Brush.horizontalGradient(GradientMath.header(shown.colors).map { Color(it) }))
    else background(Tokens.c.kPrimary)
}

/** kPrimary behind the clock and battery. */
@Composable
fun StatusBarBand(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).headerBand())
}

/** Title row on the header band; text and icons inside are kOnPrimary. */
@Composable
fun HeaderRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().headerBand().then(modifier), verticalAlignment = Alignment.CenterVertically) {
        CompositionLocalProvider(LocalContentColor provides Tokens.c.kOnPrimary) { content() }
    }
}

/** Title with a line under it, on the header band. */
@Composable
fun HeaderColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().headerBand().then(modifier)) {
        CompositionLocalProvider(LocalContentColor provides Tokens.c.kOnPrimary) { content() }
    }
}

/** The big title of a tab, in the colour of the band it stands on. */
@Composable
fun HeaderTitle(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, style: TextStyle = MaterialTheme.typography.displaySmall) {
    Text(text, modifier = modifier, color = color, style = style)
}

// ---------------- Material components ----------------

/** Text buttons that stand on the header band. */
@Composable
fun headerButtonColors() = Tokens.c.let { ButtonDefaults.textButtonColors(contentColor = it.kOnPrimary, disabledContentColor = it.kOnPrimarySoft) }

/** A search box that stands on the header band. */
@Composable
fun fieldColors() = Tokens.c.let {
    OutlinedTextFieldDefaults.colors(focusedContainerColor = it.kSurface, unfocusedContainerColor = it.kSurface, focusedBorderColor = it.kAccent, unfocusedBorderColor = it.kDivider)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun headerBarColors() = Tokens.c.let {
    TopAppBarDefaults.topAppBarColors(
        containerColor = it.kPrimary, scrolledContainerColor = it.kPrimary,
        navigationIconContentColor = it.kOnPrimary, titleContentColor = it.kOnPrimary, actionIconContentColor = it.kOnPrimary
    )
}

@Composable
fun switchColors() = Tokens.c.let {
    SwitchDefaults.colors(
        checkedThumbColor = it.kTextOnAccent, checkedTrackColor = it.kAccent, checkedBorderColor = it.kAccent,
        uncheckedThumbColor = it.kTextSecondary, uncheckedTrackColor = it.kSurfaceVariant, uncheckedBorderColor = it.kTextSecondary
    )
}

@Composable
fun checkboxColors() = Tokens.c.let {
    CheckboxDefaults.colors(checkedColor = it.kAccent, checkmarkColor = it.kTextOnAccent, uncheckedColor = it.kTextSecondary)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun chipColors() = Tokens.c.let {
    FilterChipDefaults.filterChipColors(
        labelColor = it.kTextPrimary, iconColor = it.kTextSecondary,
        selectedContainerColor = it.kAccent, selectedLabelColor = it.kTextOnAccent,
        selectedLeadingIconColor = it.kTextOnAccent, selectedTrailingIconColor = it.kTextOnAccent
    )
}

// ---------------- patterns ----------------

private fun tileDp(pattern: String) = when (pattern) { Pattern.DOTS -> 22f; Pattern.STARS -> 84f; else -> 64f }

/** The pattern over an area of [area], as one path: every line is painted once, so crossing lines do not get darker. */
internal fun patternPath(pattern: String, area: Size, density: Float, scale: Float = 1f): Path {
    val p = Path()
    if (pattern == Pattern.NONE) return p
    val s = tileDp(pattern) * density * scale
    var y = 0f
    while (y < area.height) {
        var x = 0f
        while (x < area.width) { tile(pattern, p, x, y, s, 1.3f * density * lineScale(scale)); x += s }
        y += s
    }
    return p
}

private fun lineScale(scale: Float) = if (scale < 1f) 0.7f else 1f

/** Paints a [patternPath]. [scale] below 1 is for previews. */
internal fun DrawScope.drawPattern(pattern: String, path: Path, accentDark: Color, lightPage: Boolean, scale: Float = 1f) {
    if (pattern == Pattern.NONE) return
    val color = accentDark.copy(alpha = (if (lightPage) 0x24 else 0x1E) / 255f)
    if (pattern == Pattern.DOTS) drawPath(path, color) else drawPath(path, color, style = Stroke(1.1.dp.toPx() * lineScale(scale)))
}

private fun tile(pattern: String, p: Path, x: Float, y: Float, s: Float, dot: Float) {
    val mx = x + s / 2; val my = y + s / 2
    fun line(x0: Float, y0: Float, x1: Float, y1: Float) { p.moveTo(x0, y0); p.lineTo(x1, y1) }
    when (pattern) {
        Pattern.DOTS -> p.addOval(Rect(Offset(mx, my), dot))
        Pattern.STARS -> {
            star(p, mx, my, s * 0.24f)
            star(p, x, y, s * 0.13f)          // each corner star belongs to four tiles: drawn once, by the tile to its lower right
        }
        Pattern.LATTICE -> {
            val r = s * 0.30f; val k = r * 0.7071f
            star(p, mx, my, r)
            line(mx, y, mx, my - r); line(mx, my + r, mx, y + s); line(x, my, mx - r, my); line(mx + r, my, x + s, my)
            line(x, y, mx - k, my - k); line(x + s, y, mx + k, my - k); line(x, y + s, mx - k, my + k); line(x + s, y + s, mx + k, my + k)
        }
    }
}

/** The eight-pointed star: two squares, one turned by 45 degrees. */
private fun star(p: Path, cx: Float, cy: Float, r: Float) {
    for (turn in 0..1) for (i in 0..4) {
        val a = Math.toRadians(turn * 45.0 + (i % 4) * 90.0)
        val px = cx + r * cos(a).toFloat(); val py = cy + r * sin(a).toFloat()
        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
    }
}
