package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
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
        assertEquals(Answer.Option(0), run.pick(0).pick(1).picked)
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

    private val second = run.pick(1).next()

    @Test
    fun looksBackAtADoneTestAndComesBack() {
        val looking = second.lookAt(0)
        assertEquals(0, looking.looking)
        assertEquals(0, looking.shown)
        assertEquals("second", looking.test?.planned?.passageId)
        val back = looking.lookAt(1)
        assertNull(back.looking)
        assertEquals(1, back.shown)
    }

    @Test
    fun onlyDoneTestsCanBeLookedBackAt() {
        assertEquals(run, run.lookAt(0))
        assertEquals(second, second.lookAt(1))
        assertEquals(second, second.lookAt(2))
        assertEquals(second, second.lookAt(-1))
    }

    @Test
    fun nothingIsPickedOrAdvancedWhileLookingBack() {
        val looking = second.lookAt(0)
        assertEquals(looking, looking.pick(1))
        val wrong = second.pick(0).lookAt(0)
        assertEquals(wrong, wrong.next())
        assertEquals(Answer.Option(0), wrong.lookAt(1).picked)
    }

    private val john316 = Address(42, 3, 16)
    private val place = TrainingRun(listOf(
        AskedTest.placeOf(
            PlannedTest("john", TestLevel.L20, TestQuestion()), GeneratorFixtures.passage("john", john316), "For God so loved the world.",
            BookNameLanguage.ENGLISH, LevelStanding(GeneratorFixtures.passage("john", john316), perfectRun = 0),
        ),
    ))

    @Test
    fun theRightAddressMovesOnAndAWrongOneAsksAgain() {
        assertTrue(place.pick(Answer.At(john316)).pickedRight)
        assertTrue(place.pick(Answer.At(john316)).next().finished)
        val wrong = place.pick(Answer.At(Address(42, 3, 17)))
        assertTrue(wrong.pickedWrong)
        assertEquals(Answer.At(Address(42, 3, 17)), wrong.picked)
        assertEquals(0, wrong.next().current)
        assertNull(wrong.next().picked)
    }

    @Test
    fun aTestAnsweredByAnAddressTakesNoOptionAndTheOtherWayRound() {
        assertEquals(place, place.pick(0))
        assertEquals(run, run.pick(Answer.At(john316)))
    }

    @Test
    fun aRightAnswerOnItsWayIsNotInterruptedByLookingBack() {
        val right = second.pick(1)
        assertEquals(right, right.lookAt(0))
    }
}
