package com.youtubly.app.look

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every colour of every theme and accent, compared with the tables taken from Booky (test/resources/booky-themes.md). */
class ThemeColorsTest {
    private val doc = javaClass.classLoader!!.getResourceAsStream("booky-themes.md")!!.bufferedReader().readText()

    private fun rows(title: String): List<List<String>> = doc.substringAfter("## $title").substringBefore("\n## ").lines()
        .filter { it.startsWith("|") && !it.startsWith("|--") }.map { l -> l.trim().trim('|').split('|').map { it.trim() } }

    private fun color(hex: String) = hex.removePrefix("#").let { if (it.length == 6) "FF$it" else it }.toLong(16).toInt()

    private fun check(title: String, night: Boolean) {
        var head = emptyList<String>(); var n = 0
        for (r in rows(title)) {
            if (r[0] == "token") { head = r.drop(1); continue }
            head.forEachIndexed { i, theme -> assertEquals("$title $theme ${r[0]}", color(r[i + 1]), ThemeCatalog.colors(theme, night)[r[0]]); n++ }
        }
        assertEquals(20 * 30, n)
    }

    @Test fun lightColoursAreBookys() = check("Light colours", false)
    @Test fun darkColoursAreBookys() = check("Dark colours", true)

    @Test fun everyThemeHasEveryToken() {
        assertEquals(20, ThemeCatalog.themes.size)
        for (t in ThemeCatalog.themes) for (night in listOf(false, true)) {
            assertEquals(ThemeColors.TOKENS.toSet(), ThemeCatalog.colors(t.key, night).tokens)
            assertEquals(color("#FFFFFF"), ThemeCatalog.colors(t.key, night).kTextOnDark)
        }
    }

    @Test fun accentsReplaceFiveTokensAndNothingElse() {
        val table = rows("Accent colours").filter { it[0] != "accent" }
        assertEquals(20, table.size)
        val names = listOf("kAccent", "kAccentDark", "kTextOnAccent", "kBrand", "kOnBrand")
        for (r in table) for (t in ThemeCatalog.themes) {
            val night = r[1] == "dark"
            val c = ThemeCatalog.colors(t.key, night, r[0]); val own = ThemeCatalog.colors(t.key, night)
            names.forEachIndexed { i, k -> assertEquals("${r[0]} ${r[1]} $k", color(r[i + 2]), c[k]) }
            (ThemeColors.TOKENS - names.toSet()).forEach { assertEquals(own[it], c[it]) }
        }
    }

    @Test fun gradientSums() {
        val a = color("#102030"); val b = color("#F0E0D0")
        assertEquals(a, GradientMath.mix(a, b, -1f)); assertEquals(b, GradientMath.mix(a, b, 2f))
        assertEquals(color("#808080"), GradientMath.mix(color("#000000"), color("#FFFFFF"), 0.5020f))
        for (t in ThemeCatalog.themes) for (night in listOf(false, true)) {
            val c = ThemeCatalog.colors(t.key, night)
            assertEquals(3, GradientMath.page(t.key, c).size)
            assertEquals(c.kCardBg, GradientMath.card(t.key, c, c.kCardBg)[1])
            assertTrue((GradientMath.page(t.key, c) + GradientMath.button(t.key, c, c.kBrand)).all { it ushr 24 == 0xFF })
        }
    }

    @Test fun corners() {
        assertEquals(listOf(7, 20, 29), listOf("square", "soft", "round").map(Corners::card))
        assertEquals(listOf(9, 28, 38), listOf("square", "soft", "round").map(Corners::hero))
    }
}
