package com.youtubly.app.look

import kotlin.math.pow

/** Direction of a gradient, named like Android's GradientDrawable orientations (TL_BR = top left to bottom right). */
enum class Flow { TOP_BOTTOM, BOTTOM_TOP, TL_BR, TR_BL, BL_TR, BR_TL }

/** Booky's gradient recipes and the sums behind them. Only used when the user switches gradients on. Pure Kotlin. */
object GradientMath {
    private enum class Hue { BRAND, PRIMARY_LIGHT, ACCENT }

    /** One look per theme: direction of the page and of the cards, the two colours it is built from, how strong. */
    private class Recipe(val page: Flow, val card: Flow, val c1: Hue, val c2: Hue, val power: Float)

    private val recipes = mapOf(
        "booky" to Recipe(Flow.TOP_BOTTOM, Flow.TL_BR, Hue.BRAND, Hue.ACCENT, 1.00f),
        "classic" to Recipe(Flow.TL_BR, Flow.TR_BL, Hue.BRAND, Hue.ACCENT, 1.00f),
        "paper" to Recipe(Flow.TR_BL, Flow.TL_BR, Hue.ACCENT, Hue.PRIMARY_LIGHT, 0.95f),
        "sky" to Recipe(Flow.TOP_BOTTOM, Flow.TR_BL, Hue.BRAND, Hue.PRIMARY_LIGHT, 1.10f),
        "mint" to Recipe(Flow.BL_TR, Flow.TL_BR, Hue.BRAND, Hue.ACCENT, 1.05f),
        "ocean" to Recipe(Flow.TL_BR, Flow.BL_TR, Hue.BRAND, Hue.PRIMARY_LIGHT, 1.15f),
        "forest" to Recipe(Flow.TR_BL, Flow.TL_BR, Hue.BRAND, Hue.ACCENT, 1.05f),
        "rose" to Recipe(Flow.BR_TL, Flow.TR_BL, Hue.BRAND, Hue.ACCENT, 1.05f),
        "graphite" to Recipe(Flow.TOP_BOTTOM, Flow.BL_TR, Hue.PRIMARY_LIGHT, Hue.BRAND, 1.00f),
        "black" to Recipe(Flow.BOTTOM_TOP, Flow.TL_BR, Hue.BRAND, Hue.PRIMARY_LIGHT, 1.00f),
        "emerald" to Recipe(Flow.TR_BL, Flow.TL_BR, Hue.BRAND, Hue.ACCENT, 1.05f),
        "midnight" to Recipe(Flow.TOP_BOTTOM, Flow.BL_TR, Hue.BRAND, Hue.PRIMARY_LIGHT, 1.05f),
        "lavender" to Recipe(Flow.BR_TL, Flow.TL_BR, Hue.BRAND, Hue.ACCENT, 1.05f),
        "sunset" to Recipe(Flow.TOP_BOTTOM, Flow.TR_BL, Hue.ACCENT, Hue.BRAND, 1.10f),
        "coffee" to Recipe(Flow.TL_BR, Flow.BL_TR, Hue.BRAND, Hue.ACCENT, 0.95f),
        "olive" to Recipe(Flow.BL_TR, Flow.TL_BR, Hue.BRAND, Hue.ACCENT, 1.00f),
        "cherry" to Recipe(Flow.TR_BL, Flow.TR_BL, Hue.BRAND, Hue.ACCENT, 1.00f),
        "arctic" to Recipe(Flow.TOP_BOTTOM, Flow.TL_BR, Hue.BRAND, Hue.ACCENT, 1.00f),
        "turquoise" to Recipe(Flow.TL_BR, Flow.TR_BL, Hue.BRAND, Hue.PRIMARY_LIGHT, 1.10f),
        "coral" to Recipe(Flow.BL_TR, Flow.BL_TR, Hue.BRAND, Hue.ACCENT, 1.00f)
    )

    private fun recipe(theme: String) = recipes[theme] ?: recipes.getValue(ThemeCatalog.DEFAULT)
    private fun ThemeColors.hue(h: Hue) = when (h) { Hue.BRAND -> kBrand; Hue.PRIMARY_LIGHT -> kPrimaryLight; Hue.ACCENT -> kAccent }

    fun pageFlow(theme: String): Flow = recipe(theme).page
    fun cardFlow(theme: String): Flow = recipe(theme).card

    /** The page: the theme's background at one corner, drifting to its own colours at the other. */
    fun page(theme: String, c: ThemeColors): List<Int> {
        val r = recipe(theme); val c1 = c.hue(r.c1); val c2 = c.hue(r.c2); val bg = c.kBackground
        val s = if (isLight(bg)) floatArrayOf(0.07f, 0.22f, 0.42f) else floatArrayOf(0.10f, 0.26f, 0.48f)
        return listOf(mix(bg, c1, s[0] * r.power), mix(bg, c1, s[1] * r.power), mix(bg, mix(c1, c2, 0.45f), s[2] * r.power))
    }

    /** A card or tile whose flat colour is [surface]. */
    fun card(theme: String, c: ThemeColors, surface: Int): List<Int> {
        val r = recipe(theme); val dark = !isLight(surface)
        val a = (if (dark) 0.30f else 0.22f) * r.power
        val b = (if (dark) 0.16f else 0.11f) * r.power
        return listOf(mix(surface, c.hue(r.c1), a), surface, mix(surface, c.hue(r.c2), b))
    }

    /** A filled button whose flat colour is [fill] (always top left to bottom right). */
    fun button(theme: String, c: ThemeColors, fill: Int): List<Int> {
        val light = isLight(fill)
        val end = mix(mix(fill, c.hue(recipe(theme).c2), 0.20f), BLACK, if (light) 0.22f else 0.14f)
        return listOf(mix(fill, WHITE, if (light) 0.18f else 0.30f), end)
    }

    /** The coloured header band, left to right. */
    fun header(c: ThemeColors): List<Int> = listOf(c.kPrimary, mix(c.kPrimary, c.kPrimaryLight, 0.9f))

    private const val WHITE = -1
    private const val BLACK = -0x1000000

    /** Linear blend of [a] toward [b], [t] limited to 0..1, rounded so that a solid colour stays solid. */
    fun mix(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f); val inv = 1f - k
        fun ch(shift: Int) = (((a ushr shift) and 0xFF) * inv + ((b ushr shift) and 0xFF) * k + 0.5f).toInt() shl shift
        return ch(24) or ch(16) or ch(8) or ch(0)
    }

    /** True when text on top of [color] should be dark. */
    fun isLight(color: Int): Boolean {
        fun lin(v: Int): Double { val s = v / 255.0; return if (s < 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * lin((color ushr 16) and 0xFF) + 0.7152 * lin((color ushr 8) and 0xFF) + 0.0722 * lin(color and 0xFF) > 0.5
    }
}
