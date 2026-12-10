package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.StoredDataException
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class SavedTrainingTest {
    private val library = PassageLevel.entries.take(5).mapIndexed { i, level ->
        passage("p$i", Address(43, 3, 16 + i), text = GeneratorFixtures.LONG_TEXT.replace("God", "God$i"), maxLevel = level)
    } + (5..9).map { passage("p$it", Address(43, 4, it)) }

    private fun planned(seed: Int, passages: List<Passage> = library, developerMode: Boolean = false) = TrainingPlan.session(
        passages, emptySet(), { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(seed), TrainingPlan.EVERY_PASSAGE,
        developerMode = developerMode,
    )

    private fun restored(saved: SavedTraining, passages: List<Passage> = library) =
        TrainingPlan.restored(saved, passages, { emptyList() }, { it.text }, { BookNameLanguage.ENGLISH }, Random(12345))

    private fun saved(session: TrainingPlan.Session, run: TrainingRun = TrainingRun(session.tests)) =
        SavedTraining.of(session.id, run, listOf(TestTry(1L, 2L)), tryStartedAt = 3L, spent = 4L, firstWords = "For Go")

    @Test
    fun keepsEveryAnswerKindAndWhereTheRunStands() {
        val session = planned(0)
        val answers = listOf(
            Answer.Option(2),
            Answer.At(Address(43, 3, 17)),
            Answer.Found("p3"),
            Answer.Word(1, 7),
            Answer.Taken("For God", "so"),
            Answer.Typed("For God so"),
            Answer.Pasted("For"),
        )
        val run = TrainingRun(
            session.tests, current = 1, picked = Answer.Pasted("For"), wrongs = answers, looking = 0,
            putBack = listOf(3, 5), typed = "For God", cuts = 1, hint = 6, textChecked = true, warned = true,
            waiting = mapOf(
                1 to TrainingRun.Waiting(answers, listOf(3, 5), "For God", 1, textChecked = true, warned = true, listOf(TestTry(5L, 6L)), spent = 7L),
                2 to TrainingRun.Waiting(emptyList(), emptyList(), null, 0, textChecked = false, warned = false, emptyList(), spent = 0L),
            ),
        )
        val back = SavedTraining.decode(saved(session, run).encode())
        assertEquals(saved(session, run), back)
        assertEquals(run, back.run.copy(tests = session.tests))
        assertEquals(listOf(TestTry(1L, 2L)), back.tries)
        assertEquals("For Go", back.firstWords)
    }

    @Test(expected = StoredDataException::class)
    fun refusesATestWaitingBehindTheOneAsked() {
        val session = planned(2)
        val waiting = TrainingRun.Waiting(emptyList(), emptyList(), null, 0, textChecked = false, warned = false, emptyList(), spent = 0L)
        val text = saved(session, TrainingRun(session.tests, current = 2, waiting = mapOf(1 to waiting))).encode()
        SavedTraining.decode(text)
    }

    @Test
    fun keepsAnUnansweredRunAsNulls() {
        val session = planned(1)
        val back = SavedTraining.decode(saved(session).encode())
        assertEquals(TrainingRun(emptyList()), back.run)
    }

    @Test
    fun buildsTheSameTestsAgainAtEveryLevel() {
        val kinds = HashSet<TestLevel>()
        for (seed in GeneratorFixtures.seeds.take(40)) {
            // Developer mode asks level 3 in its "in order" kind too.
            val session = planned(seed, developerMode = true)
            val again = restored(SavedTraining.decode(saved(session).encode()))
            assertEquals(session.id, again.id)
            assertEquals(session.tests, again.tests)
            session.tests.mapTo(kinds) { it.planned.level }
        }
        assertEquals(TestLevel.entries.toSet(), kinds)
    }

    @Test
    fun keepsATestAskedAgainAtAnotherLevelAndThePerfectRun() {
        val session = planned(2)
        val asked = session.again(session.tests.first(), PassageLevel.THREE).copy(standing = session.tests.first().standing.copy(perfectRun = 2))
        val run = TrainingRun(session.tests).replace(asked)
        val again = restored(SavedTraining.decode(saved(session, run).encode()))
        assertEquals(run.tests, again.tests)
        assertEquals(2, again.tests.first().standing.perfectRun)
    }

    @Test(expected = IllegalArgumentException::class)
    fun failsWhenAPassageIsGone() {
        val session = planned(3)
        restored(saved(session), library.filter { it.id != session.tests.first().planned.passageId })
    }

    @Test(expected = StoredDataException::class)
    fun refusesTextThatIsNotASavedSession() {
        SavedTraining.decode("{\"sessionId\":\"x\"}")
    }
}
