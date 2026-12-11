package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.HistoryStore
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.PassageOrder
import com.calmted.biblebyheart.data.RecordId
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.translations.TranslationNames
import java.time.ZoneId
import kotlin.random.Random

/**
 * The tests a training session asks: one test for each passage its train mode picks among those
 * that are not archived and have text (see [TrainModePassages.pick]), or a few tests of chosen
 * passages (see [these]). Each is asked at the mode's level, else at the passage's, at most
 * [HIGHEST_ASKED]: level 1 as one of its two kinds, left to chance;
 * level 2 as one of its two kinds, left to chance: placing the text in the address picker, or
 * finding the passage at an address by typing its first words; level 3 by putting missing words back,
 * or, in developer mode and left to chance, its phrases in order;
 * levels 4 and 5 by typing the passage.
 */
object TrainingPlan {
    /** The highest level a session asks at. */
    val HIGHEST_ASKED = PassageLevel.FIVE

    /** The fewest tests a session of chosen passages asks: one passage is asked this many times. */
    const val FEWEST_CHOSEN_TESTS = 3

    /** The mode a session takes when no train mode is turned on: every passage at its own level, oldest trained first. */
    val EVERY_PASSAGE = TrainMode(id = "", updatedAt = 0L, name = "")

    /**
     * A session's [id] and [tests], and the way to ask one of them [again] at another level; in
     * [developerMode] every level can be picked for a test.
     */
    class Session(val id: String, val tests: List<AskedTest>, private val maker: Maker, val developerMode: Boolean = false) {
        /** This session with developer mode [on] or off, as the settings have it. */
        fun inDeveloperMode(on: Boolean): Session = Session(id, tests, maker, on)

        /** A new test for the passage [test] asks, at [level] (at most [HIGHEST_ASKED]); its standing stays. */
        fun again(test: AskedTest, level: PassageLevel): AskedTest = maker.at(test.standing.passage, level, test.standing, developerMode)

        /** A new test for [passage] just stepped back a level, at its level, its perfect run broken by the step. */
        fun steppedBack(passage: Passage): AskedTest = maker.at(passage, passage.level, LevelStanding(passage, perfectRun = 0), developerMode)
    }

    /**
     * Makes a passage's test at a level from the library, text and history a session draws on:
     * [passages] and those of them [withText], as [withText] gives them.
     */
    class Maker(
        passages: List<Passage>,
        withText: List<Passage>,
        history: List<HistoryEntry>,
        private val textOf: (Passage) -> String,
        private val languageOf: (Passage) -> BookNameLanguage,
        private val random: Random,
    ) {
        private val input = TestInput(passages, history, textOf, random)

        // Level 1's and level 2's second kinds offer passages by their text: only passages with text are offered there.
        val withText = TestInput(withText, history, textOf, random)

        /**
         * A test for [passage] at [level], its level [standing]; level 3 asks its "in order" kind,
         * by chance, only in [developerMode].
         */
        fun at(passage: Passage, level: PassageLevel, standing: LevelStanding, developerMode: Boolean = false): AskedTest {
            val asked = minOf(level, HIGHEST_ASKED)
            val planned = when {
                asked == PassageLevel.FIVE -> Level50Generator.create(input, passage)
                asked == PassageLevel.FOUR -> Level40Generator.create(input, passage)
                asked == PassageLevel.THREE ->
                    if (developerMode && random.nextBoolean()) Level32Generator.create(input, passage) else Level30Generator.create(input, passage)
                asked == PassageLevel.TWO ->
                    if (random.nextBoolean()) Level20Generator.create(input, passage) else Level21Generator.create(withText, passage)
                random.nextBoolean() -> Level10Generator.create(input, passage)
                else -> Level11Generator.create(withText, passage)
            }
            return ask(planned, passage, standing)
        }

        /** The test [planned] for [passage] as the screen asks it, the passage's level [standing]. */
        fun ask(planned: PlannedTest, passage: Passage, standing: LevelStanding): AskedTest {
            val language = languageOf(passage)
            return when (planned.level) {
                TestLevel.L40, TestLevel.L50 -> AskedTest.typingOf(planned, passage, textOf(passage), language, standing)
                TestLevel.L30, TestLevel.L32 -> AskedTest.gapsOf(planned, passage, textOf(passage), language, standing)
                TestLevel.L21 -> AskedTest.firstWordsOf(planned, passage, withText.passages, textOf, language, standing)
                TestLevel.L20 -> AskedTest.placeOf(planned, passage, textOf(passage), language, standing)
                TestLevel.L11 -> AskedTest.textFor(planned, passage, withText.passages, textOf, language, standing)
                else -> AskedTest.addressOf(planned, passage, textOf(passage), language, standing)
            }
        }
    }

    /** The live ones of [passages] with text, as [textOf] gives it: the passages a session can ask. */
    fun withText(passages: List<Passage>, textOf: (Passage) -> String): List<Passage> =
        passages.filter { !it.deleted && textOf(it).isNotEmpty() }

    /**
     * The tests a session of [passages] learns from, oldest first, read from [history]: of each
     * passage its newest tests down to the first that breaks its [PerfectRun], and every test with
     * a wrong word or address. Disk work: run it through [Storage].
     */
    fun historyOf(history: HistoryStore, passages: List<Passage>): List<HistoryEntry> {
        val newest = passages.flatMap { passage -> history.newestUntil(passage.id) { !PerfectRun.counts(it, passage) } }
        return (newest + history.withWrongAnswers(passages.map { it.id })).distinctBy { it.id }.sortedBy { it.createdAt }
    }

    /**
     * The session of [mode] for [passages], whose text [textOf] gives, the archive tags
     * [archiveTagIds] and the tests [historyOf] gives for the passages asked, with the books
     * named as [languageOf] says; the passages as the mode orders them, by their [turns] in the
     * daily session when it trains the oldest trained first.
     */
    fun session(
        passages: List<Passage>,
        archiveTagIds: Set<String>,
        historyOf: (List<Passage>) -> List<HistoryEntry>,
        textOf: (Passage) -> String,
        languageOf: (Passage) -> BookNameLanguage,
        random: Random,
        mode: TrainMode,
        turns: Map<String, Turn> = emptyMap(),
        developerMode: Boolean = false,
    ): Session {
        val withText = withText(passages, textOf)
        val trainable = withText.filter { passage -> passage.tagIds.none { it in archiveTagIds } }
        val picked = TrainModePassages.pick(mode, trainable, developerMode, random, turns)
        val history = historyOf(picked)
        val maker = Maker(passages, withText, history, textOf, languageOf, random)
        val tests = picked.map { passage -> maker.at(passage, mode.testAsLevel ?: passage.level, LevelStanding.of(passage, history), developerMode) }
        return Session(RecordId.random(), tests, maker, developerMode)
    }

    /**
     * The session of the passages [passageIds] alone, archived or not, each at its level: asked in
     * rounds in the order given, one test each a round, until at least [FEWEST_CHOSEN_TESTS] are
     * asked. A passage gone or without text is left out; none left, no tests. [historyOf] gives
     * the tests the passages asked learn from.
     */
    fun these(
        passageIds: List<String>,
        passages: List<Passage>,
        historyOf: (List<Passage>) -> List<HistoryEntry>,
        textOf: (Passage) -> String,
        languageOf: (Passage) -> BookNameLanguage,
        random: Random,
        developerMode: Boolean = false,
    ): Session {
        val withText = withText(passages, textOf)
        val byId = withText.associateBy { it.id }
        val picked = passageIds.distinct().mapNotNull { byId[it] }
        val history = historyOf(picked)
        val maker = Maker(passages, withText, history, textOf, languageOf, random)
        val chosen = picked.map { it to LevelStanding.of(it, history) }
        val rounds = if (chosen.isEmpty()) 0 else (FEWEST_CHOSEN_TESTS + chosen.size - 1) / chosen.size
        val tests = (1..rounds).flatMap { chosen.map { (passage, standing) -> maker.at(passage, passage.level, standing, developerMode) } }
        return Session(RecordId.random(), tests, maker, developerMode)
    }

    /**
     * The session [saved] again, each test asked as it was planned, for the passages as they are
     * now. A test whose passage is gone or has no text fails it with an [IllegalArgumentException].
     * [historyOf] gives the tests the passages asked learn from.
     */
    fun restored(
        saved: SavedTraining,
        passages: List<Passage>,
        historyOf: (List<Passage>) -> List<HistoryEntry>,
        textOf: (Passage) -> String,
        languageOf: (Passage) -> BookNameLanguage,
        random: Random,
    ): Session {
        val withText = withText(passages, textOf)
        val byId = withText.associateBy { it.id }
        val asked = saved.tests.map { test ->
            test to requireNotNull(byId[test.planned.passageId]) { "A saved test's passage is gone or has no text" }
        }
        val maker = Maker(passages, withText, historyOf(asked.map { it.second }.distinct()), textOf, languageOf, random)
        val tests = asked.map { (test, passage) -> maker.ask(test.planned, passage, LevelStanding(passage, test.perfectRun)) }
        return Session(saved.sessionId, tests, maker)
    }

    /**
     * The session for the passages saved in [parts]: the [saved] one again when it can be built
     * again, else of the passages [passageIds] alone when any are given, else of the train mode
     * chosen last, the first one turned on when that one is not, or [EVERY_PASSAGE] when none is.
     * Passages are due as of [now] in [zone]. Disk work: run it through [Storage].
     */
    fun load(
        parts: Storage.Parts,
        interfaceLanguage: BookNameLanguage,
        now: Long,
        zone: ZoneId,
        passageIds: List<String> = emptyList(),
        saved: SavedTraining? = null,
        random: Random = Random.Default,
    ): Session {
        val textOf = { passage: Passage ->
            passage.text.ifEmpty { passage.translationId?.let { parts.passageTexts.get(it, passage.address) }.orEmpty() }
        }
        val languageOf = { passage: Passage -> TranslationNames.language(passage.translationId, interfaceLanguage) }
        val passages = parts.passages.all()
        val history = { asked: List<Passage> -> historyOf(parts.history, asked) }
        val settings = parts.settings.read()
        if (saved != null) {
            // A session whose passages changed under it is planned anew; the screen sees the new id.
            try {
                return restored(saved, passages, history, textOf, languageOf, random).inDeveloperMode(settings.developerMode)
            } catch (_: IllegalArgumentException) {
            }
        }
        if (passageIds.isNotEmpty()) {
            return these(passageIds, passages, history, textOf, languageOf, random, settings.developerMode)
        }
        val modes = parts.trainModes.all().filter { it.enabled }
        val mode = modes.firstOrNull { it.id == settings.activeTrainModeId } ?: modes.firstOrNull() ?: EVERY_PASSAGE
        val archiveTagIds = parts.tags.all().filter { it.name == Tag.ARCHIVED_NAME }.mapTo(HashSet()) { it.id }
        val turns = if (mode.order != PassageOrder.OLDEST_TRAINED) emptyMap() else DailyMix.turns(
            passages,
            parts.history.outcomes(passages.map { it.id }),
            parts.history.lastTrainedAt(),
            parts.history.recentSlips(DailyMix.RECENT_TESTS),
            now,
            zone,
        )
        return session(passages, archiveTagIds, history, textOf, languageOf, random, mode = mode, turns = turns, developerMode = settings.developerMode)
    }
}
