package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TrainingRunTest {
    private fun asked(id: String, right: Int = 1) =
        AskedTest(PlannedTest(id, TestLevel.L10, TestQuestion()), "text of $id", listOf("A", "B", "C", "D"), right, LevelStanding(GeneratorFixtures.passage(id, Address(43, 3, 16)), perfectRun = 0), WholeText.of("text of $id", null))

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
    fun aTestIsDoneOnceItIsAnsweredRightAndStaysSo() {
        assertFalse(run.isDone(0))
        assertFalse(run.pick(0).isDone(0))
        val right = run.pick(1)
        assertTrue(right.isDone(0))
        assertFalse(right.isDone(1))
        val next = right.next()
        assertTrue(next.isDone(0))
        assertTrue(next.lookAt(0).isDone(0))
        assertFalse(next.lookAt(0).isDone(1))
    }

    private fun ids(run: TrainingRun) = run.tests.map { it.planned.passageId }

    /** Picks the right option of the test being asked, wherever it stands now. */
    private fun TrainingRun.pickRight() = pick(test?.right ?: -1)

    /** Picks a wrong option of the test being asked, the first that is not right. */
    private fun TrainingRun.pickWrong() = pick(if (test?.right == 0) 1 else 0)

    private val four = TrainingRun(listOf(asked("a"), asked("b"), asked("c"), asked("d")))

    @Test
    fun aWrongPickAsksTheNextTestAndTheMissedOneTwoTestsLater() {
        val picked = four.pick(0)
        assertTrue(picked.pickedWrong)
        assertFalse(picked.pickedRight)
        val next = picked.next()
        assertEquals(0, next.current)
        assertEquals("b", next.test?.planned?.passageId)
        assertNull(next.picked)
        assertEquals(0, next.missed)
        assertEquals(listOf("b", "c", "a", "d"), ids(next))
    }

    @Test
    fun aMissedTestWithOneTestLeftAfterItGoesToTheEnd() {
        assertEquals(listOf("second", "first"), ids(run.pick(0).next()))
    }

    @Test
    fun theLastTestLeftIsAskedAgainAtOnce() {
        val again = second.pick(0).next()
        assertEquals(1, again.current)
        assertEquals("second", again.test?.planned?.passageId)
        assertNull(again.picked)
        assertEquals(1, again.missed)
        assertTrue(again.waiting.isEmpty())
    }

    @Test
    fun aMissedTestComesBackWithItsMissesTriesAndTime() {
        val tries = listOf(TestTry(10L, 20L))
        val moved = four.pick(0).next(tries, spent = 3_000L)
        val back = moved.pick(1).next().pick(1).next()
        assertEquals("a", back.test?.planned?.passageId)
        assertEquals(listOf("A"), back.wrongs.map { back.test?.options?.get((it as Answer.Option).index) })
        assertEquals(tries, back.waiting[back.current]?.tries)
        assertEquals(3_000L, back.waiting[back.current]?.spent)
        val secondWrong = back.test?.options?.indexOf("C") ?: -1
        val againLater = back.pick(secondWrong).next(tries + TestTry(30L, 40L), spent = 5_000L)
        assertEquals(listOf("b", "c", "d", "a"), ids(againLater))
        val waitingA = againLater.tests[3]
        assertEquals(listOf("A", "C"), againLater.waiting[3]?.wrongs?.map { waitingA.options[(it as Answer.Option).index] })
        assertEquals(2, againLater.waiting[3]?.tries?.size)
        val done = back.pickRight().next()
        assertEquals("d", done.test?.planned?.passageId)
        assertEquals(0, done.missed)
        assertTrue(done.waiting.isEmpty())
    }

    @Test
    fun aMissedTestComesBackWithItsOptionsInANewOrderAndTheRightOneElsewhere() {
        repeat(50) { seed ->
            val moved = four.pick(0).next(random = Random(seed))
            val a = moved.tests[2]
            assertEquals("B", a.rightOption)
            assertTrue(a.right != 1)
            assertEquals(setOf("A", "B", "C", "D"), a.options.toSet())
            assertEquals("A", a.options[(moved.waiting[2]?.wrongs?.single() as Answer.Option).index])
        }
    }

    @Test
    fun theLastTestAskedAgainHasItsOptionsInANewOrder() {
        val again = second.pickWrong().next(random = Random(3))
        assertEquals("B", again.test?.rightOption)
        assertTrue(again.test?.right != 1)
        assertTrue(again.test?.options != listOf("A", "B", "C", "D"))
        assertEquals(1, again.missed)
        assertFalse(again.test?.isRight(again.wrongs.single()) ?: true)
    }

    @Test
    fun aReorderedTestPlansItsQuestionInTheSameOrder() {
        val addresses = listOf(Address(43, 3, 16), Address(1, 1, 1), Address(19, 23, 1))
        val test = AskedTest(PlannedTest("a", TestLevel.L10, TestQuestion(addressOptions = addresses)), "", listOf("J", "G", "P"), 0, LevelStanding(GeneratorFixtures.passage("a", addresses[0]), perfectRun = 0), WholeText.of("", null))
        val reordered = test.reordered(listOf(2, 0, 1))
        assertEquals(listOf("P", "J", "G"), reordered.options)
        assertEquals(1, reordered.right)
        assertEquals(listOf(addresses[2], addresses[0], addresses[1]), reordered.planned.question.addressOptions)
    }

    @Test
    fun aNewOrderIsNeverTheOldOne() {
        val test = asked("a")
        repeat(100) { seed ->
            val order = TrainingRun.newOrder(test, Random(seed))
            assertTrue(order != listOf(0, 1, 2, 3))
            assertTrue(order.indexOf(test.right) != test.right)
        }
    }

    @Test
    fun aTestWaitingFurtherOnMovesUpWhenAnotherIsMovedPastIt() {
        val five = TrainingRun(listOf(asked("a"), asked("b"), asked("c"), asked("d"), asked("e")))
        val twice = five.pick(0).next().pick(0).next()
        assertEquals(listOf("c", "a", "b", "d", "e"), ids(twice))
        assertEquals(setOf(1, 2), twice.waiting.keys)
        val a = twice.pick(1).next()
        assertEquals("a", a.test?.planned?.passageId)
        assertEquals(1, a.missed)
    }

    @Test
    fun aReplacedTestNoLongerWaits() {
        val back = four.pick(0).next().pick(1).next().pick(1).next()
        val replaced = back.replace(asked("a"))
        assertEquals(0, replaced.missed)
        assertNull(replaced.waiting[replaced.current])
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

    private fun partAsked(id: String) = asked(id).copy(whole = WholeText("One is here.", "Two follows.", ""))

    @Test
    fun aRightAnswerToAPartWaitsForContinueAndOneToTheWholeTextMovesOn() {
        val part = TrainingRun(listOf(partAsked("a"), asked("b")))
        assertFalse(part.waits)
        val missed = part.pick(if (part.tests[0].right == 0) 1 else 0)
        assertFalse(missed.waits || missed.movesOn)
        val waiting = part.pick(part.tests[0].right)
        assertTrue(waiting.waits)
        assertFalse(waiting.movesOn)
        val next = waiting.next()
        assertEquals(1, next.current)
        val whole = next.pick(next.tests[1].right)
        assertTrue(whole.movesOn)
        assertFalse(whole.waits)
    }

    @Test
    fun leavingWhileAPartWaitsCountsItsPassageAsTrained() {
        val run = TrainingRun(listOf(asked("a"), partAsked("b"), asked("c")))
        assertEquals(emptySet<String>(), run.trained)
        val second = run.pick(1).next()
        assertEquals(setOf("a"), second.trained)
        assertEquals(setOf("a"), second.pick(0).trained)
        assertEquals(setOf("a", "b"), second.pick(1).trained)
    }

    @Test
    fun whileAPartWaitsTheTestsBeforeItCanBeLookedBackAt() {
        val run = TrainingRun(listOf(asked("a"), partAsked("b"))).pick(1).next()
        val waiting = run.pick(run.tests[1].right)
        val looking = waiting.lookAt(0)
        assertEquals(0, looking.shown)
        assertEquals(looking, looking.next())
        assertEquals(waiting, looking.lookAt(1))
    }

    @Test
    fun aRightAnswerOnItsWayIsNotInterruptedByLookingBack() {
        val right = second.pick(1)
        assertEquals(right, right.lookAt(0))
    }

    private fun level(id: String, level: PassageLevel) = TrainingRun(listOf(
        AskedTest.placeOf(
            PlannedTest(id, if (level == PassageLevel.ONE) TestLevel.L10 else TestLevel.L20, TestQuestion()), GeneratorFixtures.passage(id, john316),
            "For God so loved the world.", BookNameLanguage.ENGLISH, LevelStanding(GeneratorFixtures.passage(id, john316), perfectRun = 0),
        ),
    ))

    private fun TrainingRun.miss(times: Int): TrainingRun =
        (1..times).fold(this) { run, i -> (if (i == 1) run else run.next()).pick(Answer.At(Address(42, 3, 17))) }

    @Test
    fun theThirdMissOffersTheLevelBelow() {
        val atTwo = level("john", PassageLevel.TWO)
        assertNull(atTwo.miss(2).stepBack(0))
        assertEquals(2, atTwo.miss(2).missed)
        assertEquals(PassageLevel.ONE, atTwo.miss(3).stepBack(0))
        assertEquals(PassageLevel.ONE, atTwo.miss(4).stepBack(0))
        assertNull(atTwo.miss(3).next().stepBack(0))
    }

    @Test
    fun theLevelBelowIsNeverAboveTheLevelEarned() {
        val earnedOne = TrainingRun(listOf(
            AskedTest.placeOf(
                PlannedTest("john", TestLevel.L40, TestQuestion()), GeneratorFixtures.passage("john", john316),
                "For God so loved the world.", BookNameLanguage.ENGLISH, LevelStanding(GeneratorFixtures.passage("john", john316), perfectRun = 0),
            ),
        ))
        assertEquals(PassageLevel.ONE, earnedOne.stepBack(5 * 60_000L))
    }

    @Test
    fun timeOffersNoLevelBelowBeforeLevelFour() {
        assertNull(level("john", PassageLevel.TWO).stepBack(60 * 60_000L))
    }

    @Test
    fun theFirstLevelOffersNoLevelBelow() {
        assertNull(level("john", PassageLevel.ONE).miss(3).stepBack(0))
    }

    @Test
    fun aRightAnswerStartsTheNextTestWithNoMisses() {
        val missed = four.pick(0).next().pick(1).next().pick(1).next().pickRight()
        assertEquals(1, missed.missed)
        assertEquals(0, missed.next().missed)
    }

    @Test
    fun anotherTestTakesThePlaceOfTheOneAskedUnansweredAndNotMissed() {
        val missed = level("john", PassageLevel.TWO).miss(3)
        val other = asked("john")
        val replaced = missed.replace(other)
        assertEquals(other, replaced.test)
        assertNull(replaced.picked)
        assertEquals(0, replaced.missed)
        assertEquals(0, replaced.current)
        assertTrue(replaced.pick(1).pickedRight)
    }

    @Test
    fun aRightAnswerOnItsWayOrALookBackIsNotReplaced() {
        val right = run.pick(1)
        assertEquals(right, right.replace(asked("other")))
        val looking = second.lookAt(0)
        assertEquals(looking, looking.replace(asked("other")))
    }
}

class TrainingRunGapsTest {
    private val john316 = Address(42, 3, 16)
    private val john = GeneratorFixtures.passage("john", john316, text = "For God so loved the world.")

    // Missing: "For" (0), "so" (2) and "the" (4), banked alphabetically.
    private val run = TrainingRun(listOf(
        AskedTest.gapsOf(
            PlannedTest("john", TestLevel.L30, TestQuestion(missingWords = listOf(0, 2, 4))), john, john.text,
            BookNameLanguage.ENGLISH, LevelStanding(john, perfectRun = 0),
        ),
    ))

    @Test
    fun rightWordsFillTheGapsInTheirOrderThenTheAddressIsAsked() {
        assertTrue(run.filling)
        val first = run.pick(Answer.Word(0, 0))
        assertEquals(listOf(0), first.putBack)
        assertNull(first.picked)
        val second = first.pick(Answer.Word(1, 2)).pick(Answer.Word(2, 4))
        assertFalse(second.filling)
        assertTrue(second.pick(Answer.At(john316)).pickedRight)
        assertTrue(second.pick(Answer.At(john316)).next().finished)
    }

    @Test
    fun aMissedWordBringsTheBankBackInANewOrderWithTheWordsPutBack() {
        val missed = run.pick(Answer.Word(0, 0)).pick(Answer.Word(1, 4)).next(random = Random(5))
        assertEquals(listOf(0), missed.putBack)
        val test = missed.test
        assertTrue(test?.gaps?.missing != listOf(0, 2, 4))
        assertEquals(setOf(0, 2, 4), test?.gaps?.missing?.toSet())
        assertEquals(test?.gaps?.missing, test?.planned?.question?.missingWords)
        assertTrue(missed.pick(Answer.Word(1, 2)).pick(Answer.Word(2, 4)).pick(Answer.At(john316)).pickedRight)
    }

    @Test
    fun theAddressIsNotTakenWhileGapsAreLeftNorAWordAfter() {
        assertEquals(run, run.pick(Answer.At(john316)))
        val filled = run.pick(Answer.Word(0, 0)).pick(Answer.Word(1, 2)).pick(Answer.Word(2, 4))
        assertEquals(filled, filled.pick(Answer.Word(2, 4)))
    }

    @Test
    fun aWordForAnotherGapOrUsedAlreadyIsNotTaken() {
        assertEquals(run, run.pick(Answer.Word(1, 2)))
        val first = run.pick(Answer.Word(0, 0))
        assertEquals(first, first.pick(Answer.Word(1, 0)))
        assertEquals(run, run.pick(Answer.Word(0, 1)))
    }

    @Test
    fun aWrongWordIsMissedAndTheWordsPutBackStay() {
        val wrong = run.pick(Answer.Word(0, 2))
        assertTrue(wrong.pickedWrong)
        assertEquals(1, wrong.missed)
        assertEquals(wrong, wrong.pick(Answer.Word(0, 0)))
        val later = run.pick(Answer.Word(0, 0)).pick(Answer.Word(1, 4))
        assertTrue(later.pickedWrong)
        assertEquals(Answer.Word(1, 4), later.picked)
        val again = later.next()
        assertNull(again.picked)
        assertEquals(listOf(0), again.putBack)
        assertTrue(again.filling)
        assertEquals(listOf(0, 2), again.pick(Answer.Word(1, 2)).putBack)
    }

    @Test
    fun aWrongAddressKeepsEveryWordInItsGap() {
        val wrong = run.pick(Answer.Word(0, 0)).pick(Answer.Word(1, 2)).pick(Answer.Word(2, 4)).pick(Answer.At(Address(42, 3, 17)))
        assertTrue(wrong.pickedWrong)
        val again = wrong.next()
        assertEquals(listOf(0, 2, 4), again.putBack)
        assertFalse(again.filling)
    }

    @Test
    fun theNextTestOrAReplacedOneStartsWithEmptyGaps() {
        val filled = run.pick(Answer.Word(0, 0)).pick(Answer.Word(1, 2)).pick(Answer.Word(2, 4))
        assertEquals(emptyList<Int>(), filled.pick(Answer.At(john316)).next().putBack)
        assertEquals(emptyList<Int>(), run.pick(Answer.Word(0, 0)).replace(run.tests.first()).putBack)
    }

    @Test
    fun aTestWithNoGapsAsksTheAddressAtOnce() {
        val none = TrainingRun(listOf(run.tests.first().let { it.copy(gaps = it.gaps?.copy(missing = emptyList())) }))
        assertFalse(none.filling)
        assertTrue(none.pick(Answer.At(john316)).pickedRight)
    }
}

class TrainingRunTypingTest {
    private val john316 = Address(42, 3, 16)
    private val john = GeneratorFixtures.passage("john", john316, text = "For God so loved the world, that he gave his Son.", maxLevel = PassageLevel.FIVE)
    private val standing = LevelStanding(john, perfectRun = 0)

    private fun run(showsAddress: Boolean) = TrainingRun(listOf(
        AskedTest.typingOf(
            PlannedTest("john", TestLevel.L40, TestQuestion(showsAddress = showsAddress)), john, john.text,
            BookNameLanguage.ENGLISH, standing,
        ),
    ))

    @Test
    fun underTheAddressTheTestEndsByItselfOnTheLastRightWord() {
        val typing = run(showsAddress = true)
        assertEquals("", typing.typedText)
        val almost = typing.type("For God so loved the world, that he gave his S")
        assertNull(almost.picked)
        assertTrue(almost.filling)
        val done = almost.pick(Answer.Taken("For God so loved the world, that he gave his S", "Son."))
        assertTrue(done.pickedRight)
        assertEquals("For God so loved the world, that he gave his Son. ", done.typedText)
        assertNull(done.next().typed)
    }

    @Test
    fun typingTheWholeTextByHandAnswersTooButALoneTypedAnswerDoesNot() {
        val typing = run(showsAddress = true)
        assertEquals(typing, typing.pick(Answer.Typed("For God so loved the world that he gave his Son")))
        assertTrue(typing.type("For God so loved the world that he gave his Son").pickedRight)
    }

    @Test
    fun aRightWordTakenOnlyGoesIntoTheText() {
        val typing = run(showsAddress = true)
        assertEquals(typing, typing.pick(Answer.Taken("For G", "God")))
        val taken = typing.type("For G").pick(Answer.Taken("For G", "God"))
        assertNull(taken.picked)
        assertEquals("For God ", taken.typedText)
        assertEquals(taken, taken.pick(Answer.Taken("For G", "God")))
    }

    @Test
    fun aWrongWordTakenIsMissedAndContinueStartsTheTypingAgain() {
        val wrong = run(showsAddress = true).type("For God so loved t").pick(Answer.Taken("For God so loved t", "that"))
        assertTrue(wrong.pickedWrong)
        assertEquals(1, wrong.missed)
        assertEquals(wrong, wrong.type("For God so loved the"))
        val again = wrong.next()
        assertNull(again.picked)
        assertEquals("", again.typedText)
    }

    @Test
    fun fromTheFirstWordsTheAddressIsAskedOnceTheTextIsWhole() {
        val typing = run(showsAddress = false)
        assertEquals("For God so loved ", typing.typedText)
        val typed = typing.type("For God so loved the world, that he gave his Son.")
        assertNull(typed.picked)
        assertFalse(typed.filling)
        assertEquals(typed, typed.type("For"))
        assertTrue(typed.pick(Answer.At(john316)).pickedRight)
    }

    @Test
    fun aWrongAddressKeepsTheTypedText() {
        val text = "For God so loved the world, that he gave his Son."
        val wrong = run(showsAddress = false).type(text).pick(Answer.At(Address(42, 3, 17)))
        assertTrue(wrong.pickedWrong)
        assertEquals(text, wrong.next().typedText)
    }

    @Test
    fun aTestMissedByItsAddressComesBackWithItsTextTyped() {
        val text = "For God so loved the world, that he gave his Son."
        val typing = run(showsAddress = false)
        val two = typing.copy(tests = typing.tests + typing.tests)
        val wrong = two.type(text).pick(Answer.At(Address(42, 3, 17)))
        val other = wrong.next()
        assertEquals("For God so loved ", other.typedText)
        val back = other.type(text).pick(Answer.At(john316)).next()
        assertEquals(1, back.missed)
        assertEquals(text, back.typedText)
        assertFalse(back.filling)
    }

    @Test
    fun anAddressIsNotTakenWhileTheTextIsTyped() {
        val typing = run(showsAddress = false)
        assertEquals(typing, typing.pick(Answer.At(john316)))
    }

    @Test
    fun aReplacedTestStartsItsTypingAgain() {
        val typing = run(showsAddress = true).type("For God")
        assertNull(typing.replace(typing.tests.first()).typed)
    }

    private val text = "For God so loved the world, that he gave his Son."

    private fun checked(showsAddress: Boolean) = TrainingRun(listOf(
        AskedTest.typingOf(
            PlannedTest("john", TestLevel.L50, TestQuestion(showsAddress = showsAddress)), john, john.text,
            BookNameLanguage.ENGLISH, standing,
        ),
    ))

    private fun TrainingRun.checkTimes(times: Int): TrainingRun = (1..times).fold(this) { run, _ -> run.type("For God so loved the word").check() }

    @Test
    fun atLevelFiveTheWholeTextAnswersOnlyWhenChecked() {
        val typed = checked(showsAddress = true).type(text)
        assertNull(typed.picked)
        assertTrue(typed.filling)
        assertTrue(typed.check().pickedRight)
    }

    @Test
    fun aCheckThatMissesCutsTheTextBackWithTheNextLetterAndCountsNoMiss() {
        val cut = checked(showsAddress = true).type("For God so loved the word").check()
        assertNull(cut.picked)
        assertEquals("For God so loved the worl", cut.typedText)
        assertEquals(24, cut.hint)
        assertEquals(1, cut.cuts)
        assertEquals(0, cut.missed)
    }

    @Test
    fun theHintStaysWhileTypingOnAndGoesWhenTheTextBeforeItChanges() {
        val cut = checked(showsAddress = true).type("For God so loved the word").check()
        assertEquals(24, cut.type("For God so loved the world").hint)
        assertNull(cut.type("For God so loved the wor").hint)
        assertNull(cut.type("For Gad so loved the worl").hint)
    }

    @Test
    fun theMissAfterTheLastCutIsAWrongAnswerAndContinueStartsAgain() {
        val last = checked(showsAddress = true).checkTimes(TestRules.CHECK_CUTS)
        assertNull(last.picked)
        val wrong = last.type("For God so loved the word").check()
        assertTrue(wrong.pickedWrong)
        assertEquals(1, wrong.missed)
        assertEquals(wrong, wrong.check())
        val again = wrong.next()
        assertEquals("", again.typedText)
        assertEquals(0, again.cuts)
        assertNull(again.hint)
        assertNull(again.type("For God so loved the word").check().picked)
    }

    @Test
    fun atLevelFiveFromTheFirstWordsARightCheckAsksTheAddressAndAWrongAddressKeepsTheText() {
        val typed = checked(showsAddress = false).type(text)
        assertTrue(typed.filling)
        assertEquals(typed, typed.pick(Answer.At(john316)))
        val checkedText = typed.check()
        assertNull(checkedText.picked)
        assertFalse(checkedText.filling)
        val wrong = checkedText.pick(Answer.At(Address(42, 3, 17)))
        assertTrue(wrong.pickedWrong)
        val again = wrong.next()
        assertEquals(text, again.typedText)
        assertFalse(again.filling)
        assertTrue(again.pick(Answer.At(john316)).pickedRight)
    }

    @Test
    fun aCutOfTheWholeTextGivesNoHintLetter() {
        val cut = checked(showsAddress = true).type(text + "x").check()
        assertEquals(text, cut.typedText)
        assertNull(cut.hint)
        assertTrue(cut.check().pickedRight)
    }

    @Test
    fun atLevelFiveNoWordIsTaken() {
        val typing = checked(showsAddress = true).type("For G")
        assertEquals(typing, typing.pick(Answer.Taken("For G", "God")))
    }

    @Test
    fun aLevelFourTestIsNotChecked() {
        val typing = run(showsAddress = true).type("For God so loved the word")
        assertEquals(typing, typing.check())
    }

    /** Keys [text] in a letter at a time, as a keyboard types it. */
    private fun TrainingRun.keyLetters(text: String): TrainingRun =
        text.indices.fold(this) { run, i -> run.keyIn(run.typedText + text[i]) }

    @Test
    fun lettersKeyedInOneAtATimeAreTyped() {
        val typing = run(showsAddress = true).keyLetters("For God")
        assertEquals("For God", typing.typedText)
        assertFalse(typing.warned)
    }

    @Test
    fun textPutInAtOnceIsRefusedWithAWarningFirstThenMissed() {
        val typing = run(showsAddress = true).keyLetters("For G")
        val warned = typing.keyIn("For God ")
        assertEquals("For G", warned.typedText)
        assertTrue(warned.warned)
        assertNull(warned.picked)
        val slipped = warned.keyIn("For God so loved the world, that he gave his Son.")
        assertTrue(slipped.pickedWrong)
        assertEquals(Answer.Pasted("For G"), slipped.picked)
        assertEquals(1, slipped.missed)
        val again = slipped.next()
        assertEquals("", again.typedText)
        assertTrue(again.warned)
    }

    @Test
    fun deletingSeveralLettersAtOnceAndReplacingOneAreTyped() {
        val typing = run(showsAddress = true).keyLetters("For God so")
        assertEquals("For God ", typing.keyIn("For God ").typedText)
        assertEquals("For Gad ", typing.keyIn("For God ").keyIn("For Gad ").typedText)
        assertFalse(typing.keyIn("For God ").keyIn("For Gad ").warned)
    }

    @Test
    fun aNewTestStartsWithoutTheWarning() {
        val warned = run(showsAddress = true).keyIn("For God")
        assertTrue(warned.warned)
        assertFalse(warned.replace(warned.tests.first()).warned)
    }

    @Test
    fun levelFiveRefusesPastingToo() {
        val typing = checked(showsAddress = true).keyIn(text)
        assertEquals("", typing.typedText)
        assertTrue(typing.warned)
    }

    @Test
    fun insertedAtOnceCountsOnlyWhatCameIn() {
        assertEquals(1, TrainingRun.insertedAtOnce("For G", "For Go"))
        assertEquals(0, TrainingRun.insertedAtOnce("For God", "For"))
        assertEquals(1, TrainingRun.insertedAtOnce("For God", "For Gad"))
        assertEquals(2, TrainingRun.insertedAtOnce("teh", "the"))
        assertEquals(3, TrainingRun.insertedAtOnce("so so", "so so so"))
    }

    @Test
    fun aLongTestAtLevelFourOffersTheLevelBelowAfterFiveMinutes() {
        val typing = run(showsAddress = true)
        assertNull(typing.stepBack(5 * 60_000L - 1))
        assertEquals(PassageLevel.THREE, typing.stepBack(5 * 60_000L))
    }

    @Test
    fun aLongTestAtLevelFiveOffersTheLevelBelowAfterTenMinutes() {
        val typing = checked(showsAddress = true)
        assertNull(typing.stepBack(10 * 60_000L - 1))
        assertEquals(PassageLevel.FOUR, typing.stepBack(10 * 60_000L))
    }

    @Test
    fun timeOffersNoLevelBelowOnceAnsweredRight() {
        assertNull(run(showsAddress = true).type("For God so loved the world, that he gave his Son.").stepBack(60 * 60_000L))
    }
}
