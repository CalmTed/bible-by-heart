package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.api.ApiClient
import com.calmted.biblebyheart.api.ApiEndpoint
import com.calmted.biblebyheart.api.ApiResult
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.sync.SyncChoice
import com.calmted.biblebyheart.training.LevelRise
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Anonymous statistics, off until the person turns them on: once a day the totals of the days that
 * are over go to bbh-api, which adds them to everybody's. No account, id, passage or text goes with
 * them. A phone that syncs sends none, as the account's tests are counted there.
 *
 * Days are UTC days by the time a test finished, as the server counts the synced accounts' days;
 * they are not the days the person sees. The one thing stored is the first day not sent yet, null
 * while the statistics are off: a day is taken off the phone's list before it is sent, so that no
 * day is ever counted twice.
 */
object AnonymousStatistics {
    /** How many days back a phone that was offline still sends; the server takes no older ones. */
    const val DAYS_BACK = 30L

    /** What was done on [day]. */
    data class Day(val day: LocalDate, val tests: Int, val trainings: Int, val reached: Int)

    /** The [days] to send, and where to begin again ([from]) when they could not go. */
    data class Taken(val from: LocalDate, val until: LocalDate, val days: List<Day>)

    fun utcDay(at: Long): LocalDate = Instant.ofEpochMilli(at).atZone(ZoneOffset.UTC).toLocalDate()

    /** The first day whose totals are to go on [today], when none has gone since [from]. */
    fun firstDay(from: LocalDate, today: LocalDate): LocalDate = maxOf(from, today.minusDays(DAYS_BACK))

    /**
     * The totals of each day from [from] until the day before [today], the earliest first; a day
     * without a test is left out. A passage counts on the day it first reached [target], also when
     * it was deleted since; one joined into another does not, as the one it became carries on.
     */
    fun days(tests: List<HistoryEntry>, passages: List<Passage>, target: PassageLevel, from: LocalDate, today: LocalDate): List<Day> {
        val reached = passages.filter { it.joinedInto == null }.mapNotNull { it.levelReachedAt[target] }.groupingBy(::utcDay).eachCount()
        return tests.groupBy { utcDay(it.createdAt) }
            .filterKeys { it >= from && it < today }
            .toSortedMap()
            .map { (day, done) -> Day(day, done.size, done.distinctBy { it.sessionId }.size, reached[day] ?: 0) }
    }

    /** Whether the person turned them on. Disk work: run it through [Storage]. */
    fun isOn(parts: Storage.Parts): Boolean = parts.device.statisticsFrom() != null

    /** Turns them on, beginning with today, or off. Disk work: run it through [Storage]. */
    fun turn(parts: Storage.Parts, on: Boolean, now: Long) = parts.inTransaction {
        if (on != isOn(parts)) parts.device.setStatisticsFrom(if (on) utcDay(now) else null)
    }

    /**
     * Takes the days to send off the phone's list; null when there are none. While the phone syncs
     * the list begins tomorrow, so that no day the account has is sent once sync is off again. Disk
     * work: run it through [Storage].
     */
    fun take(parts: Storage.Parts, now: Long): Taken? = parts.inTransaction {
        val from = parts.device.statisticsFrom() ?: return@inTransaction null
        val today = utcDay(now)
        if (parts.device.syncChoice() == SyncChoice.ON) {
            val tomorrow = today.plusDays(1)
            if (from != tomorrow) parts.device.setStatisticsFrom(tomorrow)
            return@inTransaction null
        }
        if (from >= today) {
            // Only a clock that was ahead leaves a day this far off; waiting for it would send nothing for as long.
            if (from > today.plusDays(1)) parts.device.setStatisticsFrom(today)
            return@inTransaction null
        }
        parts.device.setStatisticsFrom(today)
        val first = firstDay(from, today)
        val tests = parts.history.since(first.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        val target = LevelRise.of(parts.settings.read()).target
        Taken(first, today, days(tests, parts.passages.allWithDeleted(), target, first, today)).takeIf { it.days.isNotEmpty() }
    }

    /** Puts the days of [taken] back on the list, unless it was changed since. Disk work: run it through [Storage]. */
    fun giveBack(parts: Storage.Parts, taken: Taken) = parts.inTransaction {
        if (parts.device.statisticsFrom() == taken.until) parts.device.setStatisticsFrom(taken.from)
    }

    /**
     * Sends [days]; false when they surely were not counted, so they can go another time. The server
     * is asked first whether it answers, so a phone that is offline finds out before anything is
     * sent; after that a lost answer counts as sent. The call blocks: run it on the task executor.
     */
    fun send(api: ApiClient, days: List<Day>): Boolean {
        if (api.call(ApiClient.Method.GET, ApiEndpoint.HEALTHCHECK) !is ApiResult.Ok) return false
        return when (val result = api.call(ApiClient.Method.POST, ApiEndpoint.STATISTICS_ADD, body(days))) {
            is ApiResult.Ok, is ApiResult.NoAnswer -> true
            // Days the server cannot take, as when the phone's clock is wrong, would be refused every time.
            is ApiResult.Refused -> result.status == BAD_REQUEST
            is ApiResult.Incompatible -> false
        }
    }

    fun body(days: List<Day>): JsonValue = JsonObject(
        mapOf(
            "days" to JsonArray(
                days.map {
                    JsonObject(
                        mapOf(
                            "day" to JsonString(it.day.toString()),
                            "tests" to JsonInteger(it.tests.toLong()),
                            "trainings" to JsonInteger(it.trainings.toLong()),
                            "reached" to JsonInteger(it.reached.toLong()),
                        ),
                    )
                },
            ),
        ),
    )

    private const val BAD_REQUEST = 400
}
