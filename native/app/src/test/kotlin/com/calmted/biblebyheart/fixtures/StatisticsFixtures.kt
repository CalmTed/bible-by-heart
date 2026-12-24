package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.stats.AnonymousStatistics
import java.time.Instant
import java.time.LocalDate

/**
 * What a phone sends of anonymous statistics: tests by when they finished and in which training,
 * passages by when they first reached each level, and the body that goes to the server for the days
 * from one until another, for each target; and from which day a phone begins again.
 */
internal object StatisticsFixtures {
    private data class Done(val at: String, val session: String)
    private data class Learned(val reached: Map<Int, String>, val deleted: Boolean = false, val joined: Boolean = false)

    private val tests = listOf(
        Done("2026-12-19T23:59:59.999Z", "a"),
        // One training over midnight is one on each of its days.
        Done("2026-12-20T00:00:00Z", "a"),
        Done("2026-12-20T18:00:00Z", "b"),
        Done("2026-12-20T18:01:00Z", "b"),
        Done("2026-12-22T09:00:00Z", "c"),
        Done("2026-12-23T00:00:00Z", "d"),
    )
    private val passages = listOf(
        Learned(mapOf(2 to "2026-12-20T18:01:00Z", 4 to "2026-12-22T09:00:00Z")),
        Learned(mapOf(2 to "2026-12-20T18:01:00Z"), deleted = true),
        Learned(mapOf(2 to "2026-12-20T18:01:00Z"), deleted = true, joined = true),
        // Raised by hand on a day without a test: that day is not sent.
        Learned(mapOf(2 to "2026-12-21T10:00:00Z", 5 to "2026-12-23T00:00:00Z")),
        Learned(emptyMap()),
    )

    fun cases(): List<JsonValue> = listOf("2026-12-19" to "2026-12-23", "2026-12-20" to "2026-12-24", "2026-12-23" to "2026-12-23")
        .flatMap { (from, today) -> listOf(2, 4, 5).map { target -> sent(from, today, target) } } +
        listOf("2026-12-20" to "2026-12-24", "2026-11-24" to "2026-12-24", "2026-11-23" to "2026-12-24", "2026-12-25" to "2026-12-24").map { (from, today) ->
            obj(
                "from" to str(from), "today" to str(today),
                "first" to str(AnonymousStatistics.firstDay(LocalDate.parse(from), LocalDate.parse(today)).toString()),
            )
        }

    private fun sent(from: String, today: String, target: Int): JsonValue {
        val level = requireNotNull(PassageLevel.of(target))
        val days = AnonymousStatistics.days(tests.map(::entry), passages.map(::passage), level, LocalDate.parse(from), LocalDate.parse(today))
        return obj(
            "from" to str(from), "today" to str(today), "target" to JsonInteger(target.toLong()),
            "tests" to JsonArray(tests.map { obj("at" to JsonInteger(ms(it.at)), "session" to str(it.session)) }),
            "passages" to JsonArray(
                passages.map { learned ->
                    obj(
                        "reached" to JsonObject(learned.reached.entries.associate { (number, at) -> number.toString() to JsonInteger(ms(at)) }),
                        "deleted" to bool(learned.deleted), "joined" to bool(learned.joined),
                    )
                },
            ),
            "body" to AnonymousStatistics.body(days),
        )
    }

    private fun ms(at: String): Long = Instant.parse(at).toEpochMilli()

    private fun entry(done: Done) = HistoryEntry(
        id = done.at, createdAt = ms(done.at), sessionId = done.session, passageId = "p", level = TestLevel.L10,
        tries = listOf(TestTry(ms(done.at) - 1, ms(done.at))), question = TestQuestion(), errorCount = 0,
    )

    private fun passage(learned: Learned) = Passage(
        id = "p", updatedAt = 1L, deleted = learned.deleted, joinedInto = if (learned.joined) "q" else null, createdAt = 1L,
        translationId = null, address = Address(42, 3, 16), text = "For God so loved the world",
        levelReachedAt = learned.reached.entries.associate { (number, at) -> requireNotNull(PassageLevel.of(number)) to ms(at) },
    )
}
