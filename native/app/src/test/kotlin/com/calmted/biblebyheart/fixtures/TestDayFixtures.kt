package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.stats.testDay
import java.time.LocalDateTime
import java.time.ZoneId

/** The day a test counts for by when its training began, around midnight, summer time and in several time zones. */
internal object TestDayFixtures {
    fun cases(): List<JsonValue> {
        val around = listOf("23:54:59", "23:55:00", "23:57:00", "23:59:59").flatMap { start ->
            listOf("2026-12-08T00:00:00", "2026-12-08T00:20:00", "2026-12-08T02:54:59", "2026-12-08T02:55:00", "2026-12-08T08:00:00")
                .map { case("Europe/Kyiv", "2026-12-07T$start", it) }
        }
        return around + listOf(
            case("Europe/Kyiv", "2026-12-07T23:56:00", "2026-12-07T23:58:00"),
            case("Europe/Kyiv", "2026-12-08T00:00:00", "2026-12-08T00:10:00"),
            case("Europe/Kyiv", "2026-12-07T09:00:00", "2026-12-08T00:10:00"),
            case("Europe/Kyiv", "2026-12-31T23:58:00", "2027-01-01T00:03:00"),
            // The nights summer time begins and ends on, an hour short and an hour long.
            case("Europe/Kyiv", "2026-03-28T23:57:00", "2026-03-29T02:30:00"),
            case("Europe/Kyiv", "2026-03-28T23:57:00", "2026-03-29T04:10:00"),
            case("Europe/Kyiv", "2026-10-24T23:57:00", "2026-10-25T02:30:00"),
            case("Europe/Kyiv", "2026-10-24T23:57:00", "2026-10-25T03:30:00"),
            // A day that begins at one in the morning, as midnight is skipped.
            case("Africa/Cairo", "2026-04-23T23:56:00", "2026-04-24T01:02:00"),
            case("Africa/Cairo", "2026-04-23T23:54:00", "2026-04-24T01:02:00"),
            // The same moments read in another zone, where midnight is elsewhere.
            case("Europe/Kyiv", "2026-12-07T23:57:00", "2026-12-08T00:05:00", readIn = "Europe/Lisbon"),
            case("Europe/Kyiv", "2026-12-08T01:57:00", "2026-12-08T02:05:00", readIn = "Europe/Lisbon"),
            case("Europe/Kyiv", "2026-12-07T23:57:00", "2026-12-08T00:05:00", readIn = "Asia/Kolkata"),
        )
    }

    /** A training begun at [start] and a test of it finished at [finish], both in [zone], counted in [readIn]. */
    private fun case(zone: String, start: String, finish: String, readIn: String = zone): JsonValue {
        fun at(text: String) = LocalDateTime.parse(text).atZone(ZoneId.of(zone)).toInstant().toEpochMilli()
        return obj(
            "zone" to str(readIn),
            "sessionStart" to JsonInteger(at(start)),
            "finishedAt" to JsonInteger(at(finish)),
            "day" to JsonInteger(testDay(at(finish), ZoneId.of(readIn)) { at(start) }.toEpochDay()),
        )
    }
}
