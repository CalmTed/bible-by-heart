package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.translations.ShippedTranslations
import kotlin.random.Random

/** Passages, history and inputs the generator tests share. */
object GeneratorFixtures {
    /** Tells a passage's tests in other sessions from [history], as the history store does. */
    fun testedElsewhere(history: List<HistoryEntry>): TestedElsewhere = { passageId, sessionId, from, until ->
        history.any { it.passageId == passageId && it.sessionId != sessionId && it.createdAt in from..until }
    }

    /** Enough seeds that every branch a generator takes by chance is taken. */
    val seeds = 0 until 300

    const val LONG_TEXT = "For God so loved the world, that he gave his only begotten Son. " +
        "That whosoever believeth in him should not perish, but have everlasting life. " +
        "For God sent not his Son into the world to condemn the world. " +
        "But that the world through him might be saved."

    fun passage(
        id: String,
        address: Address,
        translationId: String? = ShippedTranslations.KJV,
        text: String = "Text of $id. It has two sentences.",
        maxLevel: PassageLevel = PassageLevel.ONE,
        deleted: Boolean = false,
    ) = Passage(
        id = id, updatedAt = 1L, deleted = deleted, createdAt = 1L, translationId = translationId,
        address = address, text = text, level = maxLevel, maxLevel = maxLevel,
    )

    fun entry(
        passageId: String,
        createdAt: Long,
        level: TestLevel = TestLevel.L10,
        errorCount: Int = 0,
        wrongAddresses: List<Address> = emptyList(),
        wrongWords: List<WrongWord> = emptyList(),
    ) = HistoryEntry(
        id = "h$passageId$createdAt", createdAt = createdAt, sessionId = "s", passageId = passageId, level = level,
        tries = listOf(TestTry(createdAt - 1, createdAt)), question = TestQuestion(), errorCount = errorCount,
        wrongAddresses = wrongAddresses, wrongWords = wrongWords,
    )

    /** A perfect run of [length] tests at [level] for [passageId]. */
    fun perfectRun(passageId: String, length: Int = 1, level: TestLevel = TestLevel.L10) =
        (1..length).map { entry(passageId, it.toLong(), level) }

    fun input(passages: List<Passage>, history: List<HistoryEntry> = emptyList(), seed: Int = 0) =
        TestInput(passages, history, { it.text }, Random(seed))
}
