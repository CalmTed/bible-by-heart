package com.calmted.biblebyheart.ui.theme

import java.time.LocalDate

/** Easter by the Western date, and the days around it on which the app looks different. */
object Easter {
    /** Easter Sunday of [year] in the Gregorian calendar, by the anonymous (Meeus) computation. */
    fun sunday(year: Int): LocalDate {
        val golden = year % 19
        val century = year / 100
        val ofCentury = year % 100
        val epact = (19 * golden + century - century / 4 - (century - (century + 8) / 25 + 1) / 3 + 15) % 30
        val toSunday = (32 + 2 * (century % 4) + 2 * (ofCentury / 4) - epact - ofCentury % 4) % 7
        val late = (golden + 11 * epact + 22 * toSunday) / 451
        val march = epact + toSunday - 7 * late + 114
        return LocalDate.of(year, march / 31, march % 31 + 1)
    }

    /** Whether [day] leads to the cross: Palm Sunday to Good Friday. */
    fun isBeforeTomb(day: LocalDate): Boolean = fromSunday(day) in -7..-2

    /** Whether Jesus lies in the tomb on [day]: the Saturday before Easter. */
    fun isInTomb(day: LocalDate): Boolean = fromSunday(day) == -1L

    /** Whether red takes the amber's place on [day]: Good Friday and the Saturday after it. */
    fun isRed(day: LocalDate): Boolean = fromSunday(day) in -2..-1

    /** Whether [day] is in Easter week: Easter Sunday to the Saturday after it. */
    fun isEasterWeek(day: LocalDate): Boolean = fromSunday(day) in 0..6

    /** How many days [day] is after Easter Sunday of its year; negative before it. */
    private fun fromSunday(day: LocalDate): Long = day.toEpochDay() - sunday(day.year).toEpochDay()
}
