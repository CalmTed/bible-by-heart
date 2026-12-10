package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhrasesTest {
    private fun phrases(text: String): List<String> {
        val words = PassageText.words(text)
        return Phrases.of(words).map { range -> range.joinToString(" ") { words[it] } }
    }

    @Test
    fun aPhraseEndsWhereAWordEndsInPunctuation() {
        assertEquals(
            listOf("The Lord is my shepherd;", "I shall not want.", "He maketh me lie down."),
            phrases("The Lord is my shepherd; I shall not want. He maketh me lie down."),
        )
    }

    @Test
    fun aOneWordPieceJoinsTheNextOneAndTheLastJoinsTheOneBefore() {
        assertEquals(
            listOf("Behold, I stand at the door,", "and knock,", "my friend,", "and wait. Amen."),
            phrases("Behold, I stand at the door, and knock, my friend, and wait. Amen."),
        )
    }

    @Test
    fun aLongPieceIsCutIntoNearEqualParts() {
        val text = "In the beginning was the Word and the Word was with God and the Word was God."
        val cut = phrases(text)
        assertEquals(3, cut.size)
        assertTrue(cut.all { PassageText.words(it).size in Phrases.FEWEST_WORDS..Phrases.MOST_WORDS })
        assertEquals(text, cut.joinToString(" "))
    }

    @Test
    fun aShortTextStillGivesThreePhrases() {
        assertEquals(listOf("Jesus", "wept", "today."), phrases("Jesus wept today."))
        assertEquals(listOf("Rejoice", "evermore."), phrases("Rejoice evermore."))
        assertEquals(listOf("Amen."), phrases("Amen."))
        assertEquals(emptyList<String>(), phrases(""))
    }

    @Test
    fun phrasesCoverEveryWordOnceInOrder() {
        val words = PassageText.words(LONG_TEXT)
        val ranges = Phrases.of(words)
        assertEquals(words.indices.toList(), ranges.flatMap { it.toList() })
        assertTrue(ranges.all { it.count() in Phrases.FEWEST_WORDS..Phrases.MOST_WORDS })
    }

    @Test
    fun phrasesWithinAPartAreIndexesIntoTheWholeText() {
        val words = PassageText.words("One two three. Four five, six seven eight.")
        assertEquals(listOf(3..4, 5..5, 6..7), Phrases.within(words, 3, 8))
    }

    @Test
    fun theWordsOfASentenceRange() {
        val text = "One two three. Four five, six. Seven eight."
        assertEquals(0 until 8, Phrases.wordsOf(text, null))
        assertEquals(3 until 6, Phrases.wordsOf(text, 1..1))
        assertEquals(3 until 8, Phrases.wordsOf(text, 1..2))
        // A range past the last sentence covers no word.
        assertTrue(Phrases.wordsOf(text, 5..6).isEmpty())
    }
}
