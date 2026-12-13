package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.TestTry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The calendar day a test counts for, in the person's own time zone: the day its last try
 * finished. Days are dates, never spans of milliseconds: a day around a daylight-saving change
 * lasts 23 or 25 hours, and a test late in the evening counts for that evening wherever the
 * phone is.
 */
internal fun HistoryEntry.day(zone: ZoneId): LocalDate = testDay(tries, createdAt, zone)

/** The day of a test with [tries], stored at [createdAt], as [day] counts it. */
internal fun testDay(tries: List<TestTry>, createdAt: Long, zone: ZoneId): LocalDate =
    dateOf(tries.lastOrNull()?.finishedAt ?: createdAt, zone)

internal fun dateOf(at: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
