package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestOutcome
import com.calmted.biblebyheart.translations.ShippedTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.random.Random

class DailyMixTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private val dayMs = 86_400_000L

    private fun passage(id: String, every: Int? = null) = Passage(
        id = id, updatedAt = 1L, createdAt = 1L, translationId = ShippedTranslations.KJV, address = Address(42, 3, 16),
        text = "For God so loved the world.", repeatEveryDays = every, repeatReminderOn = every != null,
    )

    private fun due(restPassed: Double, slips: Int = 0) = Turn(due = true, trained = true, restPassed = restPassed, slips = slips)
    private fun notDue(restPassed: Double) = Turn(due = false, trained = true, restPassed = restPassed, slips = 0)
    private fun ids(passages: List<Passage>) = passages.map { it.id }

    @Test
    fun theDueComeWeakestFirstThenMostOverdueAndNeverTrainedAfterThem() {
        val passages = listOf("new", "late", "slipped", "onTime").map { passage(it) }
        val turns = mapOf("late" to due(3.0), "slipped" to due(1.0, slips = 2), "onTime" to due(1.0))
        assertEquals(listOf("slipped", "late", "onTime", "new"), ids(DailyMix.order(passages, 4, turns)))
    }

    @Test
    fun aThirdOrSoOfTheSessionIsKeptForPassagesNotDueNearestTheirTurnFirst() {
        val dueOnes = (1..20).map { passage("due$it") }
        val rest = listOf(passage("near"), passage("far"), passage("mid"), passage("farthest"))
        val turns = dueOnes.associate { it.id to due(1.0) } +
            mapOf("near" to notDue(0.9), "far" to notDue(0.2), "mid" to notDue(0.5), "farthest" to notDue(0.1))
        val picked = ids(DailyMix.order(dueOnes + rest, 10, turns))
        assertEquals(7, picked.count { it.startsWith("due") })
        assertEquals(listOf("near", "mid", "far"), picked.filterNot { it.startsWith("due") })
    }

    @Test
    fun whenOneSideRunsShortTheOtherFillsTheSession() {
        val few = listOf(passage("due"), passage("a"), passage("b"), passage("c"), passage("d"))
        val turns = mapOf("due" to due(1.0), "a" to notDue(0.9), "b" to notDue(0.8), "c" to notDue(0.7), "d" to notDue(0.6))
        assertEquals(listOf("due", "a", "b", "c"), ids(DailyMix.order(few, 4, turns)))
        val allDue = (1..5).map { passage("p$it") }
        assertEquals(4, DailyMix.order(allDue, 4, allDue.associate { it.id to due(1.0) }).size)
        assertEquals("never more than there are", 5, DailyMix.order(allDue, 10, emptyMap()).size)
    }

    @Test
    fun aPassageRepeatedEverySoManyDaysIsDueByItsOwnDaysNotItsRest() {
        val today = LocalDate.of(2026, 3, 10)
        val now = today.toEpochDay() * dayMs + 12 * 3_600_000L
        val trained = now - 2 * dayMs
        val longRest = SpacedGap.Standing(step = 4, restFrom = today.minusDays(2))
        assertTrue(DailyMix.turn(passage("own", every = 1), longRest, trained, 0, now, today).due)
        assertFalse(DailyMix.turn(passage("spaced"), longRest, trained, 0, now, today).due)
        val shortRest = SpacedGap.Standing(step = 0, restFrom = today.minusDays(2))
        assertFalse(DailyMix.turn(passage("own", every = 5), shortRest, trained, 0, now, today).due)
        assertTrue(DailyMix.turn(passage("spaced"), shortRest, trained, 0, now, today).due)
        assertEquals(Turn.NEVER, DailyMix.turn(passage("new"), null, null, 0, now, today))
    }

    /**
     * Half a year of one ten-test session a day over 40 passages: 20 held well (a slip one test in
     * 50), 12 half known (one in 6) and 8 weak (one in 2).
     */
    private class HalfAYear(seed: Int) {
        val strong = (0 until 20).map { "strong$it" }
        val medium = (0 until 12).map { "medium$it" }
        val weak = (0 until 8).map { "weak$it" }
        private val slipChance = strong.associateWith { 0.02 } + medium.associateWith { 1.0 / 6 } + weak.associateWith { 0.5 }
        val passages = (strong + medium + weak).map { Passage(it, 1L, createdAt = 1L, translationId = null, address = Address(42, 3, 16), text = "Text.") }
        val outcomes = HashMap<String, MutableList<TestOutcome>>()
        val times = HashMap<String, Int>()
        val notDueTaken = ArrayList<Int>()
        val dueLeft = ArrayList<Int>()
        val notDueThere = ArrayList<Int>()
        val first = LocalDate.of(2026, 1, 1)
        val days = 182

        init {
            val random = Random(seed)
            val zone: ZoneId = ZoneOffset.UTC
            for (day in 0 until days) {
                val now = first.plusDays(day.toLong()).toEpochDay() * 86_400_000L + 19 * 3_600_000L
                val last = outcomes.mapValues { (_, tests) -> tests.last().at }
                val slips = outcomes.mapValues { (_, tests) -> tests.takeLast(DailyMix.RECENT_TESTS).count { it.slipped } }
                val turns = DailyMix.turns(passages, outcomes, last, slips, now, zone)
                val picked = TrainModePassages.pick(TrainingPlan.EVERY_PASSAGE, passages, false, random, turns)
                notDueTaken += picked.count { !turns.getValue(it.id).due }
                notDueThere += turns.count { !it.value.due }
                dueLeft += turns.count { (id, turn) -> turn.due && picked.none { it.id == id } }
                picked.forEachIndexed { i, passage ->
                    outcomes.getOrPut(passage.id) { ArrayList() } += TestOutcome(now + i * 60_000L, random.nextDouble() < slipChance.getValue(passage.id))
                    times.merge(passage.id, 1, Int::plus)
                }
            }
        }

        fun rest(id: String): Int = SpacedGap.of(outcomes.getValue(id), ZoneOffset.UTC)?.days ?: 0
        fun timesEach(ids: List<String>): Double = ids.map { times[it] ?: 0 }.average()
    }

    @Test
    fun overHalfAYearWellHeldPassagesRestLongAndWeakOnesComeOftenest() {
        for (seed in 1..5) {
            val year = HalfAYear(seed)
            val strongRests = year.strong.map { year.rest(it) }
            assertTrue("seed $seed: most well held passages rest a month or more: $strongRests", strongRests.count { it >= 30 } >= 15)
            val weakRests = year.weak.map { year.rest(it) }
            assertTrue("seed $seed: weak passages stay near the start: $weakRests", weakRests.average() <= 7)
            val strong = year.timesEach(year.strong)
            val medium = year.timesEach(year.medium)
            val weak = year.timesEach(year.weak)
            assertTrue("seed $seed: weak $weak > medium $medium > strong $strong", weak > medium && medium > strong)
            assertTrue("seed $seed: weak ones come at least three times as often as strong ones", weak >= 3 * strong)
            assertTrue("seed $seed: every passage trained", year.passages.all { (year.times[it.id] ?: 0) > 0 })
        }
    }

    @Test
    fun overHalfAYearSessionsMixInPassagesNotDueWheneverTheDueOnesCouldFillThem() {
        val year = HalfAYear(7)
        val crowded = year.dueLeft.indices.filter { year.dueLeft[it] > 0 && year.notDueThere[it] >= 3 }
        assertTrue("some days have more due than a session takes", crowded.isNotEmpty())
        assertTrue(crowded.all { year.notDueTaken[it] == 3 })
        val settled = year.dueLeft.drop(60)
        assertTrue("after two months the due ones are mostly kept up with: $settled", settled.average() < 2.0)
    }
}
