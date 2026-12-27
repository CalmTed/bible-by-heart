package com.calmted.biblebyheart.stats

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A day as "14 November", with the year after it when [day] is not in the year of [today]. */
internal fun dayLabel(day: LocalDate, today: LocalDate, locale: Locale): String {
    val pattern = if (day.year == today.year) "d MMMM" else "d MMMM yyyy"
    return day.format(DateTimeFormatter.ofPattern(pattern, locale))
}

/** The moment [at] as "14 Nov, 09:30", with the year in it when it is not the year of [now]. */
internal fun momentLabel(at: Long, now: Long, zone: ZoneId, locale: Locale): String {
    val moment = Instant.ofEpochMilli(at).atZone(zone)
    val pattern = if (moment.year == Instant.ofEpochMilli(now).atZone(zone).year) "d MMM, HH:mm" else "d MMM yyyy, HH:mm"
    return moment.format(DateTimeFormatter.ofPattern(pattern, locale))
}
