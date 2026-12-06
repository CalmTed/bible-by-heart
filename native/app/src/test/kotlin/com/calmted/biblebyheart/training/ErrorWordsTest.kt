package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.WrongWord
import com.calmted.biblebyheart.training.GeneratorFixtures.entry
import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorWordsTest {
    @Test
    fun eachWrongWordIsCountedOverThePassagesHistoryMostOftenFirst() {
        val history = listOf(
            entry("j", 1, TestLevel.L30, 2, wrongWords = listOf(WrongWord(3, "lovd"), WrongWord(7, "son"))),
            entry("j", 2, TestLevel.L30, 2, wrongWords = listOf(WrongWord(7, "son"), WrongWord(3, "loved."))),
            entry("j", 3, TestLevel.L30, 1, wrongWords = listOf(WrongWord(7, "son"))),
            entry("other", 4, TestLevel.L30, 1, wrongWords = listOf(WrongWord(3, "lovd"))),
        )
        assertEquals(
            listOf(ErrorWord(7, "son", 3), ErrorWord(3, "lovd", 1), ErrorWord(3, "loved.", 1)),
            ErrorWords.of(history, "j"),
        )
    }

    @Test
    fun aPassageNeverWrongHasNone() {
        assertEquals(emptyList<ErrorWord>(), ErrorWords.of(listOf(entry("j", 1, TestLevel.L30)), "j"))
    }
}
