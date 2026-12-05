package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.address.Address

/**
 * One finished test, with what was asked and every error made. History is only appended: an
 * entry is never changed or deleted, so [createdAt] is all the time it needs, and a sync sends
 * only the entries the other side has not got. A passage's deletion leaves its entries in place.
 *
 * The errors are kept in full for scheduling, hard words and test difficulty. They are never
 * shown to the person as a count.
 */
data class HistoryEntry(
    val id: String,
    val createdAt: Long,
    /** The training session the test was part of. */
    val sessionId: String,
    val passageId: String,
    val level: TestLevel,
    /** Each try at the test, the last one the try that finished it. */
    val tries: List<TestTry>,
    val question: TestQuestion,
    val errorCount: Int,
    val errorKinds: List<TestErrorKind> = emptyList(),
    val wrongAddresses: List<Address> = emptyList(),
    val wrongPassageIds: List<String> = emptyList(),
    val wrongWords: List<WrongWord> = emptyList(),
)

/** One try at a test, in epoch milliseconds. */
data class TestTry(val startedAt: Long, val finishedAt: Long)

/** What a test asked, as its generator made it. Each level uses only some of the parts. */
data class TestQuestion(
    val addressOptions: List<Address> = emptyList(),
    val passageOptionIds: List<String> = emptyList(),
    /** Indexes of the words the person had to fill in. */
    val missingWords: List<Int> = emptyList(),
    /** The test showed the address, not the first words. */
    val showsAddress: Boolean? = null,
    /** The sentences the test covered, first and last index; null for the whole passage. */
    val sentences: IntRange? = null,
)

/** A word typed or picked wrong: its index in the passage and what was given. */
data class WrongWord(val index: Int, val given: String)

/** The kinds of error a test records. [code] is what is stored. */
enum class TestErrorKind(val code: String) {
    WRONG_ADDRESS_FOR_TEXT("wrong-address-for-text"),
    WRONG_TEXT_FOR_ADDRESS("wrong-text-for-address"),
    WRONG_WORD("wrong-word"),
    WRONG_FIRST_WORD("wrong-first-word"),
    MORE_THAN_ONE_CHARACTER("more-than-one-character"),
    LEVEL_DOWN("level-down"),
    OTHER("other");

    companion object {
        fun of(code: String): TestErrorKind? = entries.firstOrNull { it.code == code }
    }
}
