package com.youtubly.app.look

import com.youtubly.app.look.ThemeRotation.Occasion
import com.youtubly.app.look.prayer.Prayer
import com.youtubly.app.look.prayer.PrayerCalc
import com.youtubly.app.look.prayer.PrayerHijri
import com.youtubly.app.look.prayer.PrayerSetup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DailyThemeTest {
    private val pool = ThemeCatalog.themes.map { it.key }
    private val dubai = ZoneId.of("Asia/Dubai")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(dubai).toInstant().toEpochMilli()

    /** The values Booky gives for these days. */
    @Test fun sameThemesAsBooky() {
        val expected = listOf("paper", "sunset", "ocean", "mint", "turquoise", "olive", "graphite", "coffee", "rose", "forest")
        expected.forEachIndexed { i, theme -> assertEquals(theme, ThemeRotation.pick(20813L + i, pool)) }
        assertEquals(20813L, LocalDate.of(2026, 12, 26).toEpochDay())
    }

    @Test fun everyThemeOncePerRound() {
        for (round in -3L..50L) assertEquals(pool.toSet(), (0 until 20).map { ThemeRotation.pick(round * 20 + it, pool) }.toSet())
    }

    @Test fun neverTwoDaysInARow() {
        for (size in 2..20) for (day in 0L..2000L) assertNotEquals(ThemeRotation.pick(day, pool.take(size)), ThemeRotation.pick(day + 1, pool.take(size)))
    }

    @Test fun specialDays() {
        val friday = LocalDate.of(2027, 1, 1)
        assertEquals(Occasion.FRIDAY, ThemeRotation.occasion(friday, 7, 23, true))
        assertEquals(Occasion.RAMADAN, ThemeRotation.occasion(friday, 9, 5, true))
        assertEquals(Occasion.EID_FITR, ThemeRotation.occasion(friday, 10, 1, true))
        assertEquals(Occasion.EID_ADHA, ThemeRotation.occasion(friday, 12, 10, true))
        assertEquals(Occasion.NATIONAL, ThemeRotation.occasion(LocalDate.of(2026, 12, 2), 6, 22, true))
        assertNull(ThemeRotation.occasion(LocalDate.of(2026, 12, 2), 6, 22, false))
        assertNull(ThemeRotation.occasion(LocalDate.of(2026, 12, 26), 7, 17, true))
    }

    /** The printed UAE table, as in Booky. */
    @Test fun fajrAndSunriseAreBookys() {
        val s = PrayerSetup(24.4539, 54.3773, "Asia/Dubai")
        fun t(y: Int, m: Int, d: Int) = PrayerCalc.day(LocalDate.of(y, m, d), s).let { it.clock(Prayer.FAJR) to it.clock(Prayer.SUNRISE) }
        assertEquals("05:32" to "06:50", t(2026, 12, 7)); assertEquals("05:36" to "06:54", t(2026, 12, 14))
        assertEquals("05:44" to "07:03", t(2027, 1, 1)); assertEquals("04:27" to "05:45", t(2027, 4, 30))
        PrayerHijri.of(LocalDate.of(2026, 12, 7)).let { assertEquals(listOf(27, 6, 1448), listOf(it.day, it.month, it.year)) }
    }

    @Test fun theDayStartsAtFajr() {
        val p = LookPrefs()
        assertEquals("paper", LookResolver.active(p, at("2026-12-27T00:30:00")).theme)
        assertEquals("sunset", LookResolver.active(p, at("2026-12-27T06:30:00")).theme)
        val fajr = LookResolver.next(p, at("2026-12-27T00:30:00"))
        assertTrue(!fajr.sunrise)
        assertEquals("sunset", LookResolver.active(p, fajr.at).theme)
        assertTrue(LookResolver.next(p, fajr.at).sunrise)
    }

    @Test fun aSpecialDayBringsItsOwnAccentAndPattern() {
        val friday = at("2027-01-01T12:00:00")
        LookResolver.active(LookPrefs(pattern = "dots", accent = "blue"), friday).let {
            assertEquals(listOf("emerald", "gold", "dots"), listOf(it.theme, it.accent, it.pattern))
        }
        assertEquals("graphite", LookResolver.active(LookPrefs(specialDays = false), friday).theme)
        LookResolver.active(LookPrefs(), at("2027-02-15T12:00:00")).let { assertEquals(listOf("midnight", "gold", "stars"), listOf(it.theme, it.accent, it.pattern)) }
    }

    @Test fun choosingAndSurprising() {
        val now = at("2026-12-26T12:00:00")
        assertEquals("mint", LookResolver.active(LookPrefs(daily = false, theme = "mint"), now).theme)
        repeat(40) {
            val s = LookResolver.surprise(LookPrefs(), now)
            assertNotEquals("paper", LookResolver.active(s, now).theme)
            assertEquals("sunset", LookResolver.active(s, at("2026-12-27T12:00:00")).theme)       // only until the next change
            assertNotEquals("booky", LookResolver.surprise(LookPrefs(daily = false), now).theme)
        }
    }

    @Test fun atLeastTwoThemesStay() {
        var p = LookPrefs()
        for (k in pool) p = LookResolver.toggle(p, k)
        assertEquals(2, LookResolver.pool(p).size)
        assertEquals(3, LookResolver.pool(LookResolver.toggle(p, p.excluded.first())).size)
    }

    @Test fun savedLooksSurviveAndBadLinesAreDropped() {
        val a = SavedLook("Study\tnight", "ocean", "teal", "lattice", "round", true, "dark")
        assertEquals(listOf(a.copy(name = "Study night")), SavedLook.decode(SavedLook.encode(listOf(a)) + "\nnonsense\nx\tnope\t\tnone\tsoft\tfalse\tdark"))
        val p = LookResolver.apply(LookPrefs(), a)
        assertEquals(listOf<Any>(false, "ocean", "teal", "round", "dark"), listOf(p.daily, p.theme, p.accent, p.corners, p.appearance))
        assertTrue(SavedLook.decode("").isEmpty())
    }
}
