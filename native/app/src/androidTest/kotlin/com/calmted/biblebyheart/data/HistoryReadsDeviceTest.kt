package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.MigrationHarness.newFile
import com.calmted.biblebyheart.home.HomeSummary
import com.calmted.biblebyheart.stats.DaySummary
import com.calmted.biblebyheart.stats.HistoryDays
import com.calmted.biblebyheart.training.DailyMix
import com.calmted.biblebyheart.training.ErrorWords
import com.calmted.biblebyheart.training.FinishSummary
import com.calmted.biblebyheart.training.PerfectRun
import com.calmted.biblebyheart.training.LevelRise
import com.calmted.biblebyheart.training.SessionLevels
import com.calmted.biblebyheart.training.TestedElsewhere
import com.calmted.biblebyheart.training.TrainingPlan
import com.calmted.biblebyheart.training.textsToLearn
import com.calmted.biblebyheart.translations.TranslationNames
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The history store's narrow reads, and the screens that load through them, against the same
 * rules given every entry: reading only the rows a screen needs changes nothing it shows.
 */
class HistoryReadsDeviceTest {
    private val zone = ZoneId.of("Europe/Kyiv")
    private val start = LocalDate.of(2026, 1, 1)
    private val days = 75
    private val words = "In the beginning was the Word and the Word was with God and the Word was God".split(' ')

    /** [days] days of sample use, several sessions a day, a fifth of the tests with a slip; the time is the last day's evening. */
    private class Lived(val parts: Storage.Parts, val now: Long)

    private fun lived(name: String): Lived {
        val random = Random(11)
        var clock = 0L
        val parts = Storage.Parts(Database.open(newFile(name), AppSchema.schema)) { clock }
        val life = SampleHistory(
            parts, SampleHistory.Profile(sessionsPerDay = 1..3, testsPerSession = 8, trainChance = 0.8, newPassageEveryDays = 4, maxPassages = 30),
            zone, random, "kjv", { i -> Address(43, 1 + i, 1) to words.shuffled(random).joinToString(" ") }, { clock = it },
        )
        for (day in 0 until days) life.live(start.plusDays(day.toLong()), day)
        clock = start.plusDays(days - 1L).atTime(23, 0).atZone(zone).toInstant().toEpochMilli()
        return Lived(parts, clock)
    }

    private fun elsewhere(all: List<HistoryEntry>): TestedElsewhere = { passageId, sessionId, from, until ->
        all.any { it.passageId == passageId && it.sessionId != sessionId && it.createdAt in from..until }
    }

    /** How many of each passage's latest tests slipped, counted from [all] its entries; passages that did not slip left out. */
    private fun slipsOf(all: List<HistoryEntry>): Map<String, Int> = all.groupBy { it.passageId }
        .mapValues { (_, tests) -> tests.asReversed().take(DailyMix.RECENT_TESTS).count { it.errorCount > 0 } }
        .filterValues { it > 0 }

    /** Each passage's tests as scheduling reads them, from [all] its entries. */
    private fun outcomesOf(all: List<HistoryEntry>): Map<String, List<TestOutcome>> =
        all.groupBy { it.passageId }.mapValues { (_, tests) -> tests.map { TestOutcome(it.createdAt, it.errorCount > 0) } }

    /** When each passage was last trained, from [all] its entries. */
    private fun lastTrainedOf(all: List<HistoryEntry>): Map<String, Long> = all.groupBy { it.passageId }.mapValues { (_, tests) -> tests.maxOf { it.createdAt } }

    private fun sessionOf(all: List<HistoryEntry>) = { id: String -> all.filter { it.sessionId == id } }

    @Test
    fun eachNarrowReadGivesTheEntriesReadingEveryOneWouldPick() {
        val parts = lived("reads-narrow").parts
        val all = parts.history.all()
        val random = Random(3)
        repeat(20) {
            val entry = all[random.nextInt(all.size)]
            assertEquals(all.filter { it.sessionId == entry.sessionId }, parts.history.session(entry.sessionId))
            val until = entry.createdAt + random.nextLong(1, 3 * 86_400_000L)
            assertEquals(all.filter { it.createdAt >= entry.createdAt && it.createdAt < until }, parts.history.between(entry.createdAt, until))
            val other = all[random.nextInt(all.size)]
            val (from, to) = listOf(entry.createdAt, other.createdAt).sorted()
            assertEquals(elsewhere(all)(entry.passageId, entry.sessionId, from, to), parts.history.testedInOtherSession(entry.passageId, entry.sessionId, from, to))
        }
        val ids = all.map { it.passageId }.distinct()
        val wrong = all.filter { it.passageId in ids.take(5) && (it.wrongWords.isNotEmpty() || it.wrongAddresses.isNotEmpty()) }
        assertTrue("the sample has tests with wrong words", wrong.isNotEmpty())
        assertEquals(wrong, parts.history.withWrongAnswers(ids.take(5)))
    }

    @Test
    fun recentSlipsCountTheErrorsOfEachPassagesLatestTestsAsEveryEntryWould() {
        val parts = lived("reads-slips").parts
        val expected = slipsOf(parts.history.all())
        assertTrue("the sample has passages that slipped lately", expected.isNotEmpty())
        assertTrue("and passages that did not", expected.size < parts.history.lastTrainedAt().size)
        assertEquals(expected, parts.history.recentSlips(DailyMix.RECENT_TESTS))
    }

    @Test
    fun outcomesAreEachPassagesTestsAsEveryEntryGivesThem() {
        val parts = lived("reads-outcomes").parts
        val all = parts.history.all()
        val ids = parts.passages.all().map { it.id }
        val expected = outcomesOf(all).filterKeys { it in ids }
        assertTrue("the sample has slipped and clean tests", expected.values.flatten().map { it.slipped }.toSet().size == 2)
        assertEquals(expected, parts.history.outcomes(ids + "gone"))
    }

    @Test
    fun whatTrainingLearnsFromIsTheSameAsFromEveryEntry() {
        val parts = lived("reads-training").parts
        val all = parts.history.all()
        val rise = LevelRise(automatic = false, target = PassageLevel.FIVE)
        for (passage in parts.passages.all()) {
            val read = TrainingPlan.historyOf(parts.history, listOf(passage))
            assertEquals(passage.id, PerfectRun.of(all, passage), PerfectRun.of(read, passage))
            assertEquals(passage.id, ErrorWords.of(all, passage.id), ErrorWords.of(read, passage.id))
            assertEquals(passage.id, all.filter { it.passageId == passage.id }.flatMap { it.wrongAddresses }, read.flatMap { it.wrongAddresses })
            assertEquals(passage.id, SessionLevels.afterSession(passage, all, rise, now = 1L), SessionLevels.afterSession(passage, read, rise, now = 1L))
        }
    }

    @Test
    fun theTrainingPlanIsTheSameAsFromEveryEntry() {
        val lived = lived("reads-plan")
        val parts = lived.parts
        val textOf = textsToLearn(parts)
        val languageOf = { passage: Passage -> TranslationNames.language(passage.translationId, BookNameLanguage.ENGLISH) }
        val planned = TrainingPlan.load(parts, BookNameLanguage.ENGLISH, lived.now, zone, random = Random(5)).tests
        val all = parts.history.all()
        val expected = TrainingPlan.session(
            parts.passages.all(), emptySet(), { all }, textOf, languageOf, Random(5), TrainingPlan.EVERY_PASSAGE,
            turns = DailyMix.turns(parts.passages.all(), outcomesOf(all), lastTrainedOf(all), slipsOf(all), lived.now, zone),
        ).tests
        assertTrue(planned.isNotEmpty())
        assertEquals(expected, planned)
    }

    @Test
    fun theFinishScreenOfEachRecentSessionIsTheSameAsFromEveryEntry() {
        val lived = lived("reads-finish")
        val parts = lived.parts
        val all = parts.history.all()
        val passages = parts.passages.all()
        val withDeleted = parts.passages.allWithDeleted()
        val streakAt = { tested: HistoryDays, at: Long -> HomeSummary.of(tested, true, null, null, at, zone).streak }
        val everyDay = HistoryDays.of(all, zone)
        val recent = all.filter { it.createdAt > lived.now - 4 * 86_400_000L }.map { it.sessionId }.distinct()
        assertTrue(recent.size > 3)
        val outcomes = outcomesOf(all)
        for (sessionId in recent) {
            val session = all.filter { it.sessionId == sessionId }
            val expected = FinishSummary.of(
                session, passages, streakAt(everyDay, lived.now), elsewhere(all),
                textsToLearn(parts), FinishSummary.nameOf(BookNameLanguage.ENGLISH),
                restGrewTo = { passage ->
                    val tests = outcomes[passage.id].orEmpty()
                    FinishSummary.restGrewTo(passage, tests, session.minOf { it.createdAt }, session.maxOf { it.createdAt }, zone)
                },
            ).copy(milestone = FinishSummary.milestoneOf(everyDay, session, all, sessionOf(all), withDeleted, streakAt, lived.now, zone))
            val loaded = FinishSummary.load(parts, sessionId, BookNameLanguage.ENGLISH, lived.now, zone)
            val asked = loaded.copy(haptics = expected.haptics, askNotifications = expected.askNotifications, askLevelTarget = expected.askLevelTarget)
            assertEquals(sessionId, expected, asked)
        }
    }

    @Test
    fun eachDaysSummaryIsTheSameAsFromEveryEntry() {
        val lived = lived("reads-day")
        val parts = lived.parts
        val all = parts.history.all()
        val everyDay = HistoryDays.of(all, zone)
        val loaded = (0 until days step 2).map { start.plusDays(it.toLong()) }.map { day ->
            val expected = DaySummary.of(
                everyDay, all, sessionOf(all), elsewhere(all), parts.passages.allWithDeleted(), day, zone, lived.now,
                textsToLearn(parts), FinishSummary.nameOf(BookNameLanguage.ENGLISH),
            )
            DaySummary.load(parts, day, BookNameLanguage.ENGLISH, zone, lived.now).also { assertEquals(day.toString(), expected, it) }
        }
        assertTrue("some day has a level risen", loaded.any { it.rose })
    }
}
