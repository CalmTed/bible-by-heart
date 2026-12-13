package com.calmted.biblebyheart.stats

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A day as "14 November", with the year after it when [day] is not in the year of [today]. */
internal fun dayLabel(day: LocalDate, today: LocalDate, locale: Locale): String {
    val pattern = if (day.year == today.year) "d MMMM" else "d MMMM yyyy"
    return day.format(DateTimeFormatter.ofPattern(pattern, locale))
}
