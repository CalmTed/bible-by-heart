package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.json.JsonArray
import com.calmted.biblebyheart.json.JsonBoolean
import com.calmted.biblebyheart.json.JsonDecimal
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonObject
import com.calmted.biblebyheart.json.JsonString
import com.calmted.biblebyheart.json.JsonValue
import com.calmted.biblebyheart.stats.shownDuration
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Writes the cases of the rules both apps share into `fixtures/` at the repo root, where the
 * iPhone app's tests read them. A file that no longer matches what the rules give here is
 * rewritten and the test fails, so a rule changed on Android reaches the Swift tests and the
 * change shows in the diff.
 */
class SharedFixturesTest {
    private val folder = File("../../fixtures")

    @Test
    fun everyFixtureFileHoldsWhatTheRulesGiveNow() {
        val stale = fixtures().filter { (name, cases) -> FixtureFile(folder, name).writeIfChanged(cases) }.keys
        assertTrue("rewritten, run the tests again and commit them: $stale", stale.isEmpty())
    }

    private fun fixtures(): Map<String, List<JsonValue>> = mapOf(
        "random" to randomCases(),
        "durations" to durationCases(),
    )

    /** Kotlin's seeded random, call by call, so the Swift twin draws the same numbers from a seed. */
    private fun randomCases(): List<JsonValue> {
        val intSeeds = listOf(0, 1, 3, 5, 7, 42, 12345, -1, -7, Int.MAX_VALUE, Int.MIN_VALUE)
        val longSeeds = listOf(0L, 2L, -3L, 1L shl 40, Long.MIN_VALUE, 0x123456789ABCDEFL)
        val ints = intSeeds.map { seed -> randomCase("int", seed.toLong(), Random(seed)) }
        val longs = longSeeds.map { seed -> randomCase("long", seed, Random(seed)) }
        return ints + longs
    }

    private fun randomCase(kind: String, seed: Long, random: Random): JsonValue {
        val bounds = listOf(1, 2, 3, 7, 10, 16, 100, 1000, 1 shl 20, 1_000_000_007, Int.MAX_VALUE)
        return obj(
            "seedKind" to JsonString(kind),
            "seed" to JsonInteger(seed),
            "ints" to ints(List(8) { random.nextInt() }),
            "below" to JsonArray(
                bounds.map { bound -> obj("until" to JsonInteger(bound.toLong()), "value" to JsonInteger(random.nextInt(bound).toLong())) },
            ),
            "between" to JsonArray(
                listOf(-5 to 5, 0 to 1, 3 to 9, Int.MIN_VALUE to Int.MAX_VALUE, -1_000 to 0).map { (from, until) ->
                    obj(
                        "from" to JsonInteger(from.toLong()),
                        "until" to JsonInteger(until.toLong()),
                        "value" to JsonInteger(random.nextInt(from, until).toLong()),
                    )
                },
            ),
            "doubles" to JsonArray(List(5) { JsonDecimal(random.nextDouble()) }),
            "floats" to JsonArray(List(5) { JsonDecimal(random.nextFloat().toDouble()) }),
            "booleans" to JsonArray(List(8) { JsonBoolean(random.nextBoolean()) }),
            "shuffled" to ints((0 until 10).toList().shuffled(random)),
            "picked" to JsonInteger(listOf(10, 20, 30, 40, 50).random(random).toLong()),
        )
    }

    /** How a duration is split for display: under a minute seconds, then minutes, from an hour on hours. */
    private fun durationCases(): List<JsonValue> = listOf(
        0L, -5_000L, 44_400L, 44_500L, 59_499L, 59_500L, 65_000L, 730_000L, 3_599_499L, 3_599_500L,
        3_725_000L, 7_529_000L, 7_530_000L, 7_180_000L, 451_800_000L,
    ).map { ms ->
        val shown = shownDuration(ms)
        obj(
            "ms" to JsonInteger(ms),
            "hours" to JsonInteger(shown.hours),
            "minutes" to JsonInteger(shown.minutes),
            "seconds" to JsonInteger(shown.seconds),
        )
    }

    private fun obj(vararg members: Pair<String, JsonValue>) = JsonObject(linkedMapOf(*members))

    private fun ints(values: List<Int>) = JsonArray(values.map { JsonInteger(it.toLong()) })
}
