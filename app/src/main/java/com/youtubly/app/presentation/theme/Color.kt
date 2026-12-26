package com.youtubly.app.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.youtubly.app.look.ActiveLook
import com.youtubly.app.look.Corners
import com.youtubly.app.look.GradientMath
import com.youtubly.app.look.Pattern
import com.youtubly.app.look.ThemeCatalog
import com.youtubly.app.look.ThemeColors

/**
 * The colours of the theme on screen, for Compose. The values live in look/ThemeTable.kt; screens read them here:
 * `Tokens.c.kAccentDark`. There are no other colours in the app.
 */
@Immutable
class KColors(
    val kPrimary: Color, val kPrimaryDark: Color, val kPrimaryLight: Color,
    val kBrand: Color, val kOnBrand: Color,
    val kAccent: Color, val kTextOnAccent: Color, val kAccentDark: Color, val kSuccess: Color,
    val kBackground: Color, val kSurface: Color, val kCardBg: Color, val kSurfaceVariant: Color, val kSkeleton: Color,
    val kTextPrimary: Color, val kTextSecondary: Color, val kTextOnDark: Color,
    val kProgressTrack: Color, val kDivider: Color,
    val kOnPrimary: Color, val kOnPrimarySoft: Color, val kOnPrimaryFaint: Color,
    val kHeroStart: Color, val kHeroEnd: Color,
    val kScrim: Color, val kScrimHi: Color, val kScrimMid: Color, val kScrimLo: Color, val kScrimHud: Color, val kScrimSheet: Color, val kScrimClear: Color,
    /** Errors and "delete": Booky's own red accent (it has no separate error colour). */
    val error: Color, val onError: Color
)

fun ThemeColors.toCompose(night: Boolean) = KColors(
    Color(kPrimary), Color(kPrimaryDark), Color(kPrimaryLight), Color(kBrand), Color(kOnBrand),
    Color(kAccent), Color(kTextOnAccent), Color(kAccentDark), Color(kSuccess),
    Color(kBackground), Color(kSurface), Color(kCardBg), Color(kSurfaceVariant), Color(kSkeleton),
    Color(kTextPrimary), Color(kTextSecondary), Color(kTextOnDark), Color(kProgressTrack), Color(kDivider),
    Color(kOnPrimary), Color(kOnPrimarySoft), Color(kOnPrimaryFaint), Color(kHeroStart), Color(kHeroEnd),
    Color(kScrim), Color(kScrimHi), Color(kScrimMid), Color(kScrimLo), Color(kScrimHud), Color(kScrimSheet), Color(kScrimClear),
    Color(ThemeCatalog.error(night)), Color(ThemeCatalog.onError(night))
)

/** Part of the way from [a] to [b], for the cross-fade when the theme changes. */
internal fun blend(a: KColors, b: KColors, t: Float): KColors {
    fun m(x: Color, y: Color) = lerp(x, y, t)
    return KColors(
        m(a.kPrimary, b.kPrimary), m(a.kPrimaryDark, b.kPrimaryDark), m(a.kPrimaryLight, b.kPrimaryLight), m(a.kBrand, b.kBrand), m(a.kOnBrand, b.kOnBrand),
        m(a.kAccent, b.kAccent), m(a.kTextOnAccent, b.kTextOnAccent), m(a.kAccentDark, b.kAccentDark), m(a.kSuccess, b.kSuccess),
        m(a.kBackground, b.kBackground), m(a.kSurface, b.kSurface), m(a.kCardBg, b.kCardBg), m(a.kSurfaceVariant, b.kSurfaceVariant), m(a.kSkeleton, b.kSkeleton),
        m(a.kTextPrimary, b.kTextPrimary), m(a.kTextSecondary, b.kTextSecondary), m(a.kTextOnDark, b.kTextOnDark), m(a.kProgressTrack, b.kProgressTrack), m(a.kDivider, b.kDivider),
        m(a.kOnPrimary, b.kOnPrimary), m(a.kOnPrimarySoft, b.kOnPrimarySoft), m(a.kOnPrimaryFaint, b.kOnPrimaryFaint), m(a.kHeroStart, b.kHeroStart), m(a.kHeroEnd, b.kHeroEnd),
        m(a.kScrim, b.kScrim), m(a.kScrimHi, b.kScrimHi), m(a.kScrimMid, b.kScrimMid), m(a.kScrimLo, b.kScrimLo), m(a.kScrimHud, b.kScrimHud), m(a.kScrimSheet, b.kScrimSheet), m(a.kScrimClear, b.kScrimClear),
        m(a.error, b.error), m(a.onError, b.onError)
    )
}

/** The active look plus whether it is shown in dark. */
@Immutable
data class ShownLook(val look: ActiveLook, val night: Boolean) {
    val colors: ThemeColors get() = look.colors(night)
}

private val firstLook = ShownLook(ActiveLook(ThemeCatalog.DEFAULT, "", Pattern.NONE, Corners.SOFT, false, null), false)

val LocalLook = staticCompositionLocalOf { firstLook }
val LocalKColors = staticCompositionLocalOf { firstLook.colors.toCompose(false) }

object Tokens {
    /** The colours on screen now. */
    val c: KColors @Composable @ReadOnlyComposable get() = LocalKColors.current
    val look: ShownLook @Composable @ReadOnlyComposable get() = LocalLook.current
}

/** The bars around a playing video. Not a theme colour on purpose: a tinted frame would change how the picture looks. */
val VideoFrame = Color.Black

/** The fill of main buttons and brand-coloured items: flat kBrand, or its gradient when gradients are switched on. */
val BrandGradient: Brush
    @Composable @ReadOnlyComposable
    get() = filled(Tokens.c.kBrand)

/** The fill of selected items: flat kAccent, or its gradient. */
val AccentFill: Brush
    @Composable @ReadOnlyComposable
    get() = filled(Tokens.c.kAccent)

@Composable @ReadOnlyComposable
private fun filled(flat: Color): Brush {
    val s = Tokens.look
    if (!s.look.gradients) return SolidColor(flat)
    val argb = flat.toArgb()
    return Brush.linearGradient(GradientMath.button(s.look.theme, s.colors, argb).map { Color(it) })
}
