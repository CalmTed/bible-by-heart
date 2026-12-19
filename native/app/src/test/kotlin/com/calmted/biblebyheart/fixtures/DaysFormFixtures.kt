package com.calmted.biblebyheart.fixtures

import com.calmted.biblebyheart.home.DaysForm
import com.calmted.biblebyheart.json.JsonInteger
import com.calmted.biblebyheart.json.JsonValue
import java.time.LocalDate
import kotlin.random.Random

/**
 * The form home shows the days trained in: a training "1" or none "0" for each day up to today,
 * the oldest first, around where each form comes and goes, and for people who train now and then.
 */
internal object DaysFormFixtures {
    private val today = LocalDate.of(2026, 12, 9)

    fun cases(): List<JsonValue> {
        val fresh = listOf(0, 1, 11, 12, 13, 38, 39, 40, 112, 200).map { days(it, true) }
        val paused = listOf(12, 38, 39, 112).flatMap { trained ->
            listOf(1, 23, 24, 26, 27, 28, 60, 84, 85, 86, 99, 100, 101, 120).map { days(trained, true) + days(it, false) }
        }
        val nowAndThen = (1..40).map { seed ->
            val random = Random(seed)
            List(40 + seed * 5) { random.nextDouble() < 0.15 + seed % 8 * 0.05 }
        }
        return (fresh + paused + nowAndThen).map(::case)
    }

    private fun days(count: Int, trained: Boolean) = List(count) { trained }

    private fun case(trained: List<Boolean>): JsonValue {
        val dates = trained.indices.filter { trained[it] }.map { today.minusDays(trained.lastIndex - it.toLong()) }.toSet()
        return obj(
            "today" to JsonInteger(today.toEpochDay()),
            "trained" to str(trained.joinToString("") { if (it) "1" else "0" }),
            "weeks" to int(DaysForm.of(dates, today).weeks),
        )
    }
}
