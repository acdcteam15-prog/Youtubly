package com.youtubly.app.look.prayer

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/** Hijri date (Umm al-Qura calendar from the platform), with a day adjustment the user can set. Same as Booky. */
object PrayerHijri {
    class Hijri(val year: Int, val month: Int, val day: Int)

    fun of(date: LocalDate, shift: Int = 0): Hijri {
        val h = HijrahDate.from(date.plusDays(shift.toLong()))
        return Hijri(h.get(ChronoField.YEAR), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.DAY_OF_MONTH))
    }
}
