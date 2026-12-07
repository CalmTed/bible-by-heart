package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Storage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.passages.PassageList
import kotlin.random.Random

/**
 * The tests a training session asks: one test for each passage that is not archived and has text,
 * at most [TrainMode.DEFAULT_SESSION_LENGTH] of them, in an order left to chance. Each is asked at
 * the passage's level, at most [HIGHEST_ASKED]: level 1 as one of its two kinds, left to chance;
 * level 2 as one of its two kinds, left to chance: placing the text in the address picker, or
 * finding the passage at an address by typing its first words; level 3 by putting missing words back;
 * levels 4 and 5 by typing the passage.
 */
object TrainingPlan {
    /** The highest level a session asks at. */
    val HIGHEST_ASKED = PassageLevel.FIVE

    /** A session's [tests], and the way to ask one of them [again] at another level. */
    class Session(val tests: List<AskedTest>, private val maker: Maker) {
        /** A new test for the passage [test] asks, at [level] (at most [HIGHEST_ASKED]); its standing stays. */
        fun again(test: AskedTest, level: PassageLevel): AskedTest = maker.at(test.standing.passage, level, test.standing)
    }

    /** Makes a passage's test at a level from the library, text and history a session draws on. */
    class Maker(
        passages: List<Passage>,
        history: List<HistoryEntry>,
        private val textOf: (Passage) -> String,
        private val languageOf: (Passage) -> BookNameLanguage,
        private val random: Random,
    ) {
        private val input = TestInput(passages, history, textOf, random)

        // Level 1's and level 2's second kinds offer passages by their text: only passages with text are offered there.
        val withText = TestInput(input.passages.filter { textOf(it).isNotEmpty() }, history, textOf, random)

        fun at(passage: Passage, level: PassageLevel, standing: LevelStanding): AskedTest {
            val language = languageOf(passage)
            val asked = minOf(level, HIGHEST_ASKED)
            val planned = when {
                asked == PassageLevel.FIVE -> Level50Generator.create(input, passage)
                asked == PassageLevel.FOUR -> Level40Generator.create(input, passage)
                asked == PassageLevel.THREE -> Level30Generator.create(input, passage)
                asked == PassageLevel.TWO ->
                    if (random.nextBoolean()) Level20Generator.create(input, passage) else Level21Generator.create(withText, passage)
                random.nextBoolean() -> Level10Generator.create(input, passage)
                else -> Level11Generator.create(withText, passage)
            }
            return when (planned.level) {
                TestLevel.L40, TestLevel.L50 -> AskedTest.typingOf(planned, passage, textOf(passage), language, standing)
                TestLevel.L30 -> AskedTest.gapsOf(planned, passage, textOf(passage), language, standing)
                TestLevel.L21 -> AskedTest.firstWordsOf(planned, passage, withText.passages, textOf, language, standing)
                TestLevel.L20 -> AskedTest.placeOf(planned, passage, textOf(passage), language, standing)
                TestLevel.L11 -> AskedTest.textFor(planned, passage, withText.passages, textOf, language, standing)
                else -> AskedTest.addressOf(planned, passage, textOf(passage), language, standing)
            }
        }
    }

    /**
     * The session for [passages], whose text [textOf] gives, the archive tags [archiveTagIds] and
     * the [history] they draw on, with the books named as [languageOf] says.
     */
    fun session(
        passages: List<Passage>,
        archiveTagIds: Set<String>,
        history: List<HistoryEntry>,
        textOf: (Passage) -> String,
        languageOf: (Passage) -> BookNameLanguage,
        random: Random,
    ): Session {
        val maker = Maker(passages, history, textOf, languageOf, random)
        val tests = maker.withText.passages
            .filter { passage -> passage.tagIds.none { it in archiveTagIds } }
            .shuffled(random)
            .take(TrainMode.DEFAULT_SESSION_LENGTH)
            .map { passage -> maker.at(passage, passage.level, LevelStanding.of(passage, history)) }
        return Session(tests, maker)
    }

    /** The [session] for the passages saved in [parts]. Disk work: run it through [Storage]. */
    fun load(parts: Storage.Parts, interfaceLanguage: BookNameLanguage, random: Random = Random.Default): Session {
        val archiveTagIds = parts.tags.all().filter { it.name == Tag.ARCHIVED_NAME }.mapTo(HashSet()) { it.id }
        val namedLanguages = parts.namedTranslations.all().associate { it.id to it.bookNames }
        return session(
            parts.passages.all(),
            archiveTagIds,
            parts.history.all(),
            textOf = { passage ->
                passage.text.ifEmpty { passage.translationId?.let { parts.passageTexts.get(it, passage.address) }.orEmpty() }
            },
            languageOf = { PassageList.languageOf(it.translationId, namedLanguages, interfaceLanguage) },
            random = random,
        )
    }
}
