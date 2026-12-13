package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RepeatEveryTest {
    private val day = 24 * 60 * 60 * 1000L

    private fun passage(every: Int?, reminderOn: Boolean = every != null) = Passage(
        id = "p", updatedAt = 1L, createdAt = 1L, translationId = "kjv", address = Address(42, 3, 16), text = "For God",
        repeatEveryDays = every, repeatReminderOn = reminderOn,
    )

    @Test
    fun aPassageIsDueOnceItsDayHasBegunAndOnlyWhileItIsRepeated() {
        val every = passage(3)
        assertFalse(RepeatEvery.due(every, 0L, 3 * day))
        assertTrue(RepeatEvery.due(every, 0L, 3 * day + 1))
        assertTrue(RepeatEvery.due(every, null, 4 * day))
        assertFalse(RepeatEvery.due(passage(3, reminderOn = false), 0L, 10 * day))
        assertFalse(RepeatEvery.due(passage(null), 0L, 10 * day))
    }

    @Test
    fun aRepeatStoredWithItsReminderOffIsNotRepeated() {
        assertNull(RepeatEvery.days(passage(7, reminderOn = false)))
        assertEquals(7, RepeatEvery.days(passage(7)))
    }

    @Test
    fun theNextDayIsTheDayItIsDueOnAndTodayOnceThatHasCome() {
        val trained = LocalDate.of(2026, 12, 10).toEpochDay() * day + 15 * 60 * 60 * 1000L
        val today = LocalDate.of(2026, 12, 10)
        assertEquals(LocalDate.of(2026, 12, 17), RepeatEvery.nextDay(7, trained, today))
        assertEquals(LocalDate.of(2026, 12, 11), RepeatEvery.nextDay(1, trained, today))
        val later = LocalDate.of(2026, 12, 20)
        assertEquals(later, RepeatEvery.nextDay(7, trained, later))
        assertEquals(today, RepeatEvery.nextDay(7, null, today))
    }

    @Test
    fun theNextDayAgreesWithWhenItIsDue() {
        val trained = 20_000 * day + 5
        val next = RepeatEvery.nextDay(3, trained, LocalDate.ofEpochDay(20_000))
        assertFalse(RepeatEvery.due(passage(3), trained, next.toEpochDay() * day))
        assertTrue(RepeatEvery.due(passage(3), trained, next.toEpochDay() * day + 1))
    }

    @Test
    fun moreAndFewerStepByADayFromNotRepeatedUpToTheMost() {
        assertEquals(1, RepeatEvery.more(null))
        assertEquals(8, RepeatEvery.more(7))
        assertEquals(RepeatEvery.MOST, RepeatEvery.more(RepeatEvery.MOST))
        assertEquals(6, RepeatEvery.fewer(7))
        assertNull(RepeatEvery.fewer(1))
        assertNull(RepeatEvery.fewer(null))
        assertEquals(RepeatEvery.MOST, RepeatEvery.fewer(RepeatEvery.MOST + 50))
    }

    @Test
    fun settingTheDaysTurnsTheRepeatOnAndNullTurnsItOff() {
        val on = RepeatEvery.set(passage(null), 5)
        assertEquals(5, RepeatEvery.days(on))
        val off = RepeatEvery.set(on, null)
        assertNull(off.repeatEveryDays)
        assertFalse(off.repeatReminderOn)
    }
}
