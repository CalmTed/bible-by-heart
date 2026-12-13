package com.calmted.biblebyheart.stats

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.HistoryEntry
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.data.TestTry
import com.calmted.biblebyheart.data.WrongWord
import org.junit.Assert.assertEquals
import org.junit.Test

class PassageTotalsTest {
    private val minute = 60_000L
    private val john316 = Address(42, 3, 16)
    private val john318 = Address(42, 3, 18)
    private val romans828 = Address(44, 8, 28)

    private fun passage(id: String, address: Address = john316, deleted: Boolean = false) = Passage(
        id = id, updatedAt = 1L, deleted = deleted, createdAt = 1L, translationId = "kjv",
        address = address, text = "",
    )

    private val john = passage("john")
    private var count = 0

    private fun test(
        passageId: String = "john",
        level: TestLevel = TestLevel.L10,
        minutes: List<Long> = listOf(1),
        wrongAddresses: List<Address> = emptyList(),
        wrongPassageIds: List<String> = emptyList(),
        wrongWords: List<Int> = emptyList(),
    ): HistoryEntry {
        var start = 1_000_000L
        val tries = minutes.map { m -> TestTry(start, start + m * minute).also { start += m * minute } }
        return HistoryEntry(
            id = "h${count++}", createdAt = start, sessionId = "s", passageId = passageId, level = level,
            tries = tries, question = TestQuestion(), errorCount = 3, wrongAddresses = wrongAddresses,
            wrongPassageIds = wrongPassageIds, wrongWords = wrongWords.map { WrongWord(it, "x") },
        )
    }

    private fun totals(vararg history: HistoryEntry, passages: List<Passage> = listOf(john)) =
        PassageTotals.of(john, history.toList(), passages)

    @Test
    fun a_passage_never_trained_has_nothing() {
        val totals = totals()
        assertEquals(0L, totals.timeMs)
        assertEquals(0, totals.tests)
        assertEquals(0L, totals.averageTestMs)
        assertEquals(PassageLevel.entries.toSet(), totals.byLevel.keys)
        assertEquals(LevelTotal(0, 0), totals.byLevel[PassageLevel.ONE])
        assertEquals(emptyMap<Int, Int>(), totals.hardWords)
        assertEquals(emptyList<Address>(), totals.mixedUpWith)
    }

    @Test
    fun only_this_passages_tests_count() {
        val totals = totals(test(minutes = listOf(2)), test(passageId = "romans", minutes = listOf(5)))
        assertEquals(1, totals.tests)
        assertEquals(2 * minute, totals.timeMs)
    }

    @Test
    fun a_test_takes_the_time_of_all_its_tries() {
        val totals = totals(test(minutes = listOf(1, 2)), test(minutes = listOf(3)))
        assertEquals(6 * minute, totals.timeMs)
        assertEquals(3 * minute, totals.averageTestMs)
    }

    @Test
    fun tests_and_time_are_split_by_passage_level() {
        val totals = totals(
            test(level = TestLevel.L10, minutes = listOf(1)),
            test(level = TestLevel.L11, minutes = listOf(2)),
            test(level = TestLevel.L40, minutes = listOf(4)),
        )
        assertEquals(LevelTotal(2, 3 * minute), totals.byLevel[PassageLevel.ONE])
        assertEquals(LevelTotal(0, 0), totals.byLevel[PassageLevel.TWO])
        assertEquals(LevelTotal(1, 4 * minute), totals.byLevel[PassageLevel.FOUR])
    }

    @Test
    fun hard_words_count_each_slip_by_word_index() {
        val totals = totals(test(wrongWords = listOf(3, 7)), test(wrongWords = listOf(3)))
        assertEquals(mapOf(3 to 2, 7 to 1), totals.hardWords)
    }

    @Test
    fun hard_words_of_other_passages_are_left_out() {
        val totals = totals(test(passageId = "romans", wrongWords = listOf(1)))
        assertEquals(emptyMap<Int, Int>(), totals.hardWords)
    }

    @Test
    fun mixed_up_addresses_are_ranked_most_often_first() {
        val totals = totals(
            test(wrongAddresses = listOf(romans828)),
            test(wrongAddresses = listOf(john318)),
            test(wrongAddresses = listOf(john318)),
        )
        assertEquals(listOf(john318, romans828), totals.mixedUpWith)
    }

    @Test
    fun ties_keep_the_order_first_given() {
        val totals = totals(test(wrongAddresses = listOf(romans828, john318)))
        assertEquals(listOf(romans828, john318), totals.mixedUpWith)
    }

    @Test
    fun a_wrong_passage_counts_by_its_address_together_with_wrong_addresses() {
        val romans = passage("romans", romans828)
        val totals = totals(
            test(wrongAddresses = listOf(john318)),
            test(wrongPassageIds = listOf("romans")),
            test(wrongPassageIds = listOf("romans")),
            passages = listOf(john, romans),
        )
        assertEquals(listOf(romans828, john318), totals.mixedUpWith)
    }

    @Test
    fun a_deleted_passage_still_counts_and_an_unknown_one_adds_nothing() {
        val romans = passage("romans", romans828, deleted = true)
        val totals = totals(
            test(wrongPassageIds = listOf("romans", "gone")),
            passages = listOf(john, romans),
        )
        assertEquals(listOf(romans828), totals.mixedUpWith)
    }

    @Test
    fun addresses_starting_on_the_same_verse_count_as_one_under_the_first_given() {
        val range = Address(42, 3, 18, 3, 20)
        val totals = totals(
            test(wrongAddresses = listOf(romans828)),
            test(wrongAddresses = listOf(range)),
            test(wrongAddresses = listOf(john318)),
        )
        assertEquals(listOf(range, romans828), totals.mixedUpWith)
    }

    @Test
    fun mixed_up_addresses_stop_at_the_limit() {
        val many = (1..PassageTotals.MIXED_UP_LIMIT + 3).map { Address(0, 1, it) }
        val totals = totals(test(wrongAddresses = many))
        assertEquals(many.take(PassageTotals.MIXED_UP_LIMIT), totals.mixedUpWith)
    }

    @Test
    fun the_words_that_slip_most_are_those_that_slipped_more_than_once_at_most_three_earlier_words_first_on_a_tie() {
        val totals = totals(
            test(wrongWords = listOf(9, 4, 2, 6, 8)),
            test(wrongWords = listOf(9, 4, 2, 6)),
            test(wrongWords = listOf(9)),
        )
        assertEquals(setOf(9, 2, 4), totals.slipping())
    }

    @Test
    fun a_word_that_slipped_once_is_not_marked() {
        assertEquals(emptySet<Int>(), totals(test(wrongWords = listOf(1, 2))).slipping())
    }

    @Test
    fun an_address_is_often_mixed_up_once_it_was_given_twice() {
        assertEquals(null, totals(test(wrongAddresses = listOf(john318))).oftenMixedUpWith)
        val twice = totals(test(wrongAddresses = listOf(romans828)), test(wrongAddresses = listOf(john318)), test(wrongAddresses = listOf(john318)))
        assertEquals(john318, twice.oftenMixedUpWith)
    }
}
