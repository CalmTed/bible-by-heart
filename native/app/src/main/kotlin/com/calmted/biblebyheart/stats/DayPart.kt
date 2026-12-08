package com.calmted.biblebyheart.stats

import java.time.Instant
import java.time.ZoneId

/** The part of the day a training session started in, named on the day screen. */
enum class DayPart {
    MORNING, AFTERNOON, EVENING, NIGHT;

    companion object {
        /** The part of [zone]'s day that [millis] falls in: morning from five, afternoon from twelve, evening from seventeen, night from twenty-two. */
        fun of(millis: Long, zone: ZoneId): DayPart = when (Instant.ofEpochMilli(millis).atZone(zone).hour) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..21 -> EVENING
            else -> NIGHT
        }
    }
}
