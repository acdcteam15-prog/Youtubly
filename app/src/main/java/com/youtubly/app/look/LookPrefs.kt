package com.youtubly.app.look

import com.youtubly.app.look.prayer.Prayer
import com.youtubly.app.look.prayer.PrayerCalc
import com.youtubly.app.look.prayer.PrayerCities
import com.youtubly.app.look.prayer.PrayerCity
import com.youtubly.app.look.prayer.PrayerHijri
import com.youtubly.app.look.prayer.PrayerSetup
import java.time.Instant
import java.time.LocalDate

/** A favourite combination, brought back with one tap. */
data class SavedLook(
    val name: String, val theme: String, val accent: String, val pattern: String,
    val corners: String, val gradients: Boolean, val appearance: String
) {
    companion object {
        const val MAX = 12
        private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').trim()

        fun encode(looks: List<SavedLook>): String = looks.joinToString("\n") {
            listOf(clean(it.name), it.theme, it.accent, it.pattern, it.corners, it.gradients.toString(), it.appearance).joinToString("\t")
        }

        /** Lines that make no sense (an old or edited backup) are left out. */
        fun decode(s: String?): List<SavedLook> = s.orEmpty().split('\n').mapNotNull { line ->
            val p = line.split('\t')
            if (p.size != 7 || p[0].isBlank() || ThemeCatalog.themes.none { it.key == p[1] }) null
            else SavedLook(p[0], p[1], p[2].takeIf(ThemeCatalog::hasAccent).orEmpty(), Pattern.valid(p[3]), Corners.valid(p[4]), p[5] == "true", Appearance.valid(p[6]))
        }
    }
}

object Appearance {
    const val SYSTEM = "system"; const val LIGHT = "light"; const val DARK = "dark"
    fun valid(s: String?) = if (s == LIGHT || s == DARK) s else SYSTEM
}

/** Corner sizes in dp. */
object Corners {
    const val SQUARE = "square"; const val SOFT = "soft"; const val ROUND = "round"
    const val COVER = 10
    fun valid(s: String?) = if (s == SQUARE || s == ROUND) s else SOFT
    fun card(s: String) = when (s) { SQUARE -> 7; ROUND -> 29; else -> 20 }
    fun hero(s: String) = when (s) { SQUARE -> 9; ROUND -> 38; else -> 28 }
}

object Pattern {
    const val NONE = "none"; const val STARS = "stars"; const val LATTICE = "lattice"; const val DOTS = "dots"
    val all = listOf(NONE, STARS, LATTICE, DOTS)
    fun valid(s: String?) = if (s != null && s in all) s else NONE
}

/** Everything the person chose about the look of the app. */
data class LookPrefs(
    val appearance: String = Appearance.SYSTEM,
    val theme: String = ThemeCatalog.DEFAULT,
    /** Empty = the theme's own. */
    val accent: String = "",
    val pattern: String = Pattern.NONE,
    val corners: String = Corners.SOFT,
    val gradients: Boolean = false,
    // ---- a new theme every day ----
    val daily: Boolean = true,
    val specialDays: Boolean = true,
    val morningNote: Boolean = true,
    val excluded: Set<String> = emptySet(),
    val swapDay: Long = Long.MIN_VALUE,
    val swapKey: String = "",
    /** English name of the city whose Fajr starts the day. */
    val city: String = "Abu Dhabi",
    val hijriShift: Int = 0,
    // ---- extras ----
    val iconFollows: Boolean = true,
    /** Language of the theme pages, widgets and the morning note: "system", "en" or "ar". */
    val language: String = "system",
    val saved: List<SavedLook> = emptyList()
)

/** The look on screen at one moment: the only answer to "which theme, accent and pattern are active now". */
data class ActiveLook(
    val theme: String, val accent: String, val pattern: String, val corners: String, val gradients: Boolean,
    val occasion: ThemeRotation.Occasion?
) {
    fun colors(night: Boolean): ThemeColors = ThemeCatalog.colors(theme, night, accent)
}

/** Turns [LookPrefs] and a moment into the active look. Pure Kotlin, so it is unit-tested. */
object LookResolver {
    fun city(p: LookPrefs): PrayerCity = PrayerCities.all.firstOrNull { it.en == p.city } ?: PrayerCities.all[0]

    private fun setup(p: LookPrefs) = city(p).let { PrayerSetup(it.lat, it.lng, it.tz, it.method, hijriShift = p.hijriShift) }

    /** The themes that take turns, in the order of the list. */
    fun pool(p: LookPrefs): List<String> {
        val all = ThemeCatalog.themes.map { it.key }
        return all.filter { it !in p.excluded }.ifEmpty { all }
    }

    /** Takes a theme out of the turns or puts it back. At least two stay in. */
    fun toggle(p: LookPrefs, key: String): LookPrefs = when {
        key in p.excluded -> p.copy(excluded = p.excluded - key)
        pool(p).size <= 2 -> p
        else -> p.copy(excluded = p.excluded + key)
    }

    /** The date whose theme is on screen: until Fajr it is still yesterday's. A minute early counts, for an alarm that is. */
    fun day(p: LookPrefs, now: Long): LocalDate {
        val s = setup(p)
        val date = Instant.ofEpochMilli(now).atZone(s.zone).toLocalDate()
        return if (now + 60_000L < PrayerCalc.day(date, s).millis(Prayer.FAJR)) date.minusDays(1) else date
    }

    fun active(p: LookPrefs, now: Long): ActiveLook {
        if (!p.daily) return ActiveLook(ThemeCatalog.theme(p.theme).key, p.accent, p.pattern, p.corners, p.gradients, null)
        val date = day(p, now)
        // "Surprise me" holds for the rest of that day, also on a special day
        if (p.swapDay == date.toEpochDay() && p.swapKey.isNotEmpty())
            return ActiveLook(ThemeCatalog.theme(p.swapKey).key, p.accent, p.pattern, p.corners, p.gradients, null)
        val o = if (!p.specialDays) null else PrayerHijri.of(date, p.hijriShift).let { ThemeRotation.occasion(date, it.month, it.day, city(p).tz == "Asia/Dubai") }
        return ActiveLook(o?.theme ?: ThemeRotation.pick(date.toEpochDay(), pool(p)), o?.accent ?: p.accent, o?.pattern ?: p.pattern, p.corners, p.gradients, o)
    }

    /** Another theme: for the rest of today when the daily change is on, else for good. Never the one on screen. */
    fun surprise(p: LookPrefs, now: Long, random: kotlin.random.Random = kotlin.random.Random.Default): LookPrefs {
        val shown = active(p, now).theme
        if (!p.daily) return p.copy(theme = ThemeCatalog.themes.map { it.key }.filter { it != shown }.random(random))
        return p.copy(swapDay = day(p, now).toEpochDay(), swapKey = pool(p).filter { it != shown }.random(random))
    }

    fun apply(p: LookPrefs, s: SavedLook): LookPrefs = p.copy(
        daily = false, theme = s.theme, accent = s.accent, pattern = s.pattern, corners = s.corners, gradients = s.gradients, appearance = s.appearance
    )

    /** Fajr and sunrise around [now], in order: Fajr changes the theme, sunrise brings the morning note. */
    class Event(val at: Long, val sunrise: Boolean)

    fun next(p: LookPrefs, now: Long): Event {
        val s = setup(p)
        val date = Instant.ofEpochMilli(now).atZone(s.zone).toLocalDate()
        return (0L..1L).flatMap { d ->
            val t = PrayerCalc.day(date.plusDays(d), s)
            listOf(Event(t.millis(Prayer.FAJR), false), Event(t.millis(Prayer.SUNRISE), true))
        }.first { it.at > now }
    }

    /** Between sunrise and noon: the time in which a morning note still makes sense when its alarm came late. */
    fun isMorning(p: LookPrefs, now: Long): Boolean {
        val s = setup(p)
        val t = PrayerCalc.day(Instant.ofEpochMilli(now).atZone(s.zone).toLocalDate(), s)
        return now + 60_000L >= t.millis(Prayer.SUNRISE) && now < t.millis(Prayer.DHUHR)
    }

    /** Fajr of the day that [now] falls in, "05:43". */
    fun fajr(p: LookPrefs, now: Long): String = setup(p).let { s -> PrayerCalc.day(Instant.ofEpochMilli(now).atZone(s.zone).toLocalDate(), s).clock(Prayer.FAJR) }
}
