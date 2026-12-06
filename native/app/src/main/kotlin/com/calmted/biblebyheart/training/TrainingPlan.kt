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
 * finding the passage at an address by typing its first words.
 */
object TrainingPlan {
    /** The highest level a session asks at; the levels above it have no test screen yet. */
    val HIGHEST_ASKED = PassageLevel.TWO

    /**
     * The tests for [passages], whose text [textOf] gives, the archive tags [archiveTagIds] and
     * the [history] they draw on, with the books named as [languageOf] says.
     */
    fun tests(
        passages: List<Passage>,
        archiveTagIds: Set<String>,
        history: List<HistoryEntry>,
        textOf: (Passage) -> String,
        languageOf: (Passage) -> BookNameLanguage,
        random: Random,
    ): List<AskedTest> {
        val input = TestInput(passages, history, textOf, random)
        // Level 1's and level 2's second kinds offer passages by their text: only passages with text are offered there.
        val withText = TestInput(input.passages.filter { textOf(it).isNotEmpty() }, history, textOf, random)
        return withText.passages
            .filter { passage -> passage.tagIds.none { it in archiveTagIds } }
            .shuffled(random)
            .take(TrainMode.DEFAULT_SESSION_LENGTH)
            .map { passage ->
                val standing = LevelStanding.of(passage, history)
                val language = languageOf(passage)
                val planned = when {
                    minOf(passage.level, HIGHEST_ASKED) == PassageLevel.TWO ->
                        if (random.nextBoolean()) Level20Generator.create(input, passage) else Level21Generator.create(withText, passage)
                    random.nextBoolean() -> Level10Generator.create(input, passage)
                    else -> Level11Generator.create(withText, passage)
                }
                when (planned.level) {
                    TestLevel.L21 -> AskedTest.firstWordsOf(planned, passage, withText.passages, textOf, language, standing)
                    TestLevel.L20 -> AskedTest.placeOf(planned, passage, textOf(passage), language, standing)
                    TestLevel.L11 -> AskedTest.textFor(planned, passage, withText.passages, textOf, language, standing)
                    else -> AskedTest.addressOf(planned, passage, textOf(passage), language, standing)
                }
            }
    }

    /** [tests] for the passages saved in [parts]. Disk work: run it through [Storage]. */
    fun load(parts: Storage.Parts, interfaceLanguage: BookNameLanguage, random: Random = Random.Default): List<AskedTest> {
        val archiveTagIds = parts.tags.all().filter { it.name == Tag.ARCHIVED_NAME }.mapTo(HashSet()) { it.id }
        val namedLanguages = parts.namedTranslations.all().associate { it.id to it.bookNames }
        return tests(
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
