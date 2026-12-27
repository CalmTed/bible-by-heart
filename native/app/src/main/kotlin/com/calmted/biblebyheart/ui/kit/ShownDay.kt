package com.calmted.biblebyheart.ui.kit

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The calendar day a screen shows as today: its [date] in the phone's time zone, [zone]. */
data class ShownDay(val date: LocalDate, val zone: ZoneId) {
    /** The milliseconds from [now] until the next day begins; at least one. */
    fun endsIn(now: Long): Long =
        (date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - now).coerceAtLeast(1)

    companion object {
        /** The day [now] falls on in [zone]. */
        fun at(now: Long, zone: ZoneId) = ShownDay(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), zone)
    }
}
