package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.LevelTarget
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.TaskExecutor
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.settings.SettingsPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.util.concurrent.Executor

/** How far levels rise, through the stored state: a session's end, its finish screen and a choice there. */
class LevelTargetDeviceTest {
    private val inline = TaskExecutor(Executor { it.run() }) { it.run() }

    private fun <T> on(name: String, work: (Storage.Parts) -> T): T {
        var result: Result<T>? = null
        Storage(newFile(name), inline) { 1L }.run(work) { result = it }
        return result!!.getOrThrow()
    }

    private fun Storage.Parts.train(session: String, at: Long, level: TestLevel): FinishSummary {
        repeat(TestRules.PERFECT_RUN_TO_LEVEL_UP) { i ->
            val done = at + i
            val entry = HistoryEntry(
                id = "$session$i", createdAt = done, sessionId = session, passageId = "p", level = level,
                tries = listOf(TestTry(done - 1, done)), question = TestQuestion(), errorCount = 0,
            )
            TrainingResults.store(this, TrainingResults.Done(entry), done)
        }
        TrainingResults.store(this, TrainingResults.Ended(setOf("p")), at + 10)
        return finish(session, at + 11)
    }

    private fun Storage.Parts.finish(session: String, now: Long) =
        FinishSummary.load(this, session, BookNameLanguage.ENGLISH, now, ZoneOffset.UTC)

    private fun Storage.Parts.start() = passages.save(
        Passage(id = "p", updatedAt = 1L, createdAt = 1L, translationId = null, address = Address(42, 3, 16), text = "For God so loved the world"),
    )

    @Test
    fun theFirstRiseAsksOnceAndLeftUnansweredThePassageStaysAtTheSecondLevel() = on("target-unanswered") { parts ->
        parts.start()
        val first = parts.train("s1", 1_000, TestLevel.L10)
        assertEquals(2, first.risen.single().level)
        assertTrue(first.askLevelTarget)
        assertTrue("shown again on the way back", parts.finish("s1", 1_500).askLevelTarget)

        val second = parts.train("s2", 2_000, TestLevel.L20)
        assertFalse(second.askLevelTarget)
        assertEquals(emptyList<FinishedPassage>(), second.offered + second.risen)
        assertEquals(PassageLevel.TWO, parts.passages.get("p")?.level)
    }

    @Test
    fun aHigherTargetChosenRaisesAPassageThatWaited() = on("target-chosen") { parts ->
        parts.start()
        parts.train("s1", 1_000, TestLevel.L10)
        parts.train("s2", 2_000, TestLevel.L20)
        SettingsPage.change(parts) { it.copy(levelTarget = LevelTarget.WORDS) }
        assertEquals(PassageLevel.THREE, parts.passages.get("p")?.level)
        assertEquals(3, parts.finish("s2", 2_500).risen.single().level)
        SettingsPage.change(parts) { it.copy(levelTarget = LevelTarget.ADDRESS) }
        assertEquals("a lower target takes nothing back", PassageLevel.THREE, parts.passages.get("p")?.level)
    }
}
