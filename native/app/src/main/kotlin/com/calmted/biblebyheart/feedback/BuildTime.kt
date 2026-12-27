package com.calmted.biblebyheart.feedback

import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * When a build was made, read from its number: the build time in UTC as yyMMddHH and the tens digit
 * of the minute, on both phones and in both stores.
 */
object BuildTime {
    /** The time [buildNumber] says, in milliseconds, to ten minutes; null for a number that is no such time. */
    fun of(buildNumber: Long): Long? {
        val digits = buildNumber.toString()
        if (digits.length != DIGITS) return null
        val (year, month, day, hour) = digits.chunked(2).map(String::toInt)
        val minute = digits.last().digitToInt() * 10
        return runCatching { LocalDateTime.of(2000 + year, month, day, hour, minute) }.getOrNull()
            ?.toInstant(ZoneOffset.UTC)?.toEpochMilli()
    }

    private const val DIGITS = 9
}
