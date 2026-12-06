package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingRunTest {
    private fun asked(id: String, right: Int = 1) =
        AskedTest(PlannedTest(id, TestLevel.L10, TestQuestion()), "text of $id", listOf("A", "B", "C", "D"), right, LevelStanding(GeneratorFixtures.passage(id, Address(43, 3, 16)), perfectRun = 0))

    private val run = TrainingRun(listOf(asked("first"), asked("second")))

    @Test
    fun aRightPickMovesOnToTheNextTest() {
        val picked = run.pick(1)
        assertTrue(picked.pickedRight)
        val next = picked.next()
        assertEquals("second", next.test?.planned?.passageId)
        assertNull(next.picked)
    }

    @Test
    fun aWrongPickAsksTheSameTestAgain() {
        val picked = run.pick(0)
        assertTrue(picked.pickedWrong)
        assertFalse(picked.pickedRight)
        val again = picked.next()
        assertEquals(0, again.current)
        assertNull(again.picked)
    }

    @Test
    fun anAnsweredTestKeepsItsAnswer() {
        assertEquals(0, run.pick(0).pick(1).picked)
    }

    @Test
    fun withoutAPickNextChangesNothing() {
        assertEquals(run, run.next())
    }

    @Test
    fun anOptionThatIsNotThereIsNotPicked() {
        assertNull(run.pick(4).picked)
        assertNull(run.pick(-1).picked)
    }

    @Test
    fun finishesAfterTheLastRightPick() {
        val done = run.pick(1).next().pick(1).next()
        assertTrue(done.finished)
        assertNull(done.test)
        assertEquals(done, done.pick(1))
    }

    @Test
    fun aSessionWithNoTestsIsFinishedAtOnce() {
        assertTrue(TrainingRun(emptyList()).finished)
    }
}
