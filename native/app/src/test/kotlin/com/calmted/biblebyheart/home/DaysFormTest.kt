package com.calmted.biblebyheart.home

import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DaysFormTest {
    private val start = LocalDate.of(2026, 1, 1)

    /** The form on each day, when [trained] says which days from [start] on were trained. */
    private fun forms(trained: List<Boolean>): List<DaysForm> {
        val days = trained.indices.filter { trained[it] }.map { start.plusDays(it.toLong()) }.toSet()
        return trained.indices.map { last ->
            val today = start.plusDays(last.toLong())
            DaysForm.of(days.filter { !it.isAfter(today) }.toSet(), today)
        }
    }

    @Test
    fun withNothingTrainedItIsTheWeek() {
        assertEquals(DaysForm.WEEK, DaysForm.of(emptySet(), start))
    }

    @Test
    fun aBiggerFormComesOnceAThirdOfItsDaysWereTrained() {
        val forms = forms(List(60) { true })
        assertEquals("the 12th of 35 days is the first past 34%", 11, forms.indexOf(DaysForm.MONTH))
        assertEquals("the 39th of 112 days is the first past 34%", 38, forms.indexOf(DaysForm.MONTHS))
    }

    @Test
    fun aPauseOfAWeekKeepsTheForm() {
        val forms = forms(List(30) { true } + List(7) { false })
        assertEquals(DaysForm.MONTH, forms.last())
    }

    @Test
    fun afterALongPauseItIsTheWeekAgain() {
        assertEquals(DaysForm.WEEK, forms(List(60) { true } + List(112) { false }).last())
    }

    @Test
    fun theFormNeverTurnsBackWithinAFewDays() {
        var turns = 0
        for (seed in 1..60) {
            val random = Random(seed)
            val chance = 0.2 + seed % 6 * 0.05
            val forms = forms(List(250) { random.nextDouble() < chance })
            val changes = (1 until forms.size).filter { forms[it] != forms[it - 1] }
            for ((one, two) in changes.zipWithNext()) {
                if (forms[one - 1] != forms[two]) continue
                turns++
                assertTrue("seed $seed: ${forms[one - 1]} to ${forms[one]} and back in ${two - one} days", two - one >= 4)
            }
        }
        assertTrue("the days turned a form back at all", turns > 0)
    }

    @Test
    fun daysAfterTodayAreNotCounted() {
        assertEquals(DaysForm.WEEK, DaysForm.of((1L..40L).map { start.plusDays(it) }.toSet(), start))
    }
}
