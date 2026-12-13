package com.calmted.biblebyheart.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PassageTextTest {
    private val three = "In the beginning was the Word. And the Word was with God! Was the Word God?"
    private val five = "One. Two. Three. Four. Five."

    /** A character by its code, so no lookalike in this file can be misread. */
    private fun chr(code: Int): String = code.toChar().toString()

    @Test
    fun sentencesKeepTheirClosingPunctuation() {
        assertEquals(
            listOf("In the beginning was the Word.", "And the Word was with God!", "Was the Word God?"),
            PassageText.sentences(three),
        )
    }

    @Test
    fun sentencesJoinBackIntoTheSameText() {
        assertEquals(three, PassageText.joinSentences(PassageText.sentences(three)))
    }

    @Test
    fun emptyPiecesAndPunctuationAloneAreNoSentences() {
        assertEquals(emptyList<String>(), PassageText.sentences(""))
        assertEquals(emptyList<String>(), PassageText.sentences("   "))
        assertEquals(emptyList<String>(), PassageText.sentences("..."))
        assertEquals(listOf("A.", "B."), PassageText.sentences("A.  B."))
        assertEquals(listOf("A;", "b."), PassageText.sentences("A; b."))
    }

    @Test
    fun aTextWithNoClosingPunctuationIsOneSentence() {
        assertEquals(listOf("no full stop here"), PassageText.sentences("no full stop here"))
    }

    @Test
    fun rangeTextIsTheSentencesTheRangeCovers() {
        assertEquals("And the Word was with God! Was the Word God?", PassageText.rangeText(three, 1..2))
        assertEquals("And the Word was with God!", PassageText.rangeText(three, 1..1))
    }

    @Test
    fun noRangeMeansTheWholePassage() {
        assertEquals(three, PassageText.rangeText(three, null))
        assertEquals(three, PassageText.rangeDisplayText(three, null))
    }

    @Test
    fun aRangeReachingPastAnEditedTextIsCutToIt() {
        assertEquals("Was the Word God?", PassageText.rangeText(three, 2..6))
        assertEquals("...Was the Word God?", PassageText.rangeDisplayText(three, 2..6))
        assertEquals("", PassageText.rangeText(three, 5..6))
        assertEquals("", PassageText.rangeDisplayText(three, 5..6))
        assertEquals(SentenceContext("A. B.", false), PassageText.contextBefore("A. B.", 5..5, 3))
    }

    @Test
    fun displayTextMarksTheSidesThePassageContinuesOn() {
        assertEquals("...And the Word was with God!...", PassageText.rangeDisplayText(three, 1..1))
        assertEquals("In the beginning was the Word....", PassageText.rangeDisplayText(three, 0..0))
        assertEquals("...Was the Word God?", PassageText.rangeDisplayText(three, 2..2))
    }

    @Test
    fun displayTextMarksNothingWhenTheRangeIsTheWholePassage() {
        assertEquals(three, PassageText.rangeDisplayText(three, 0..2))
    }

    @Test
    fun thereIsNoContextOutsideARange() {
        assertNull(PassageText.contextBefore(five, 0..1, 3))
        assertNull(PassageText.contextAfter(five, 0..4, 3))
        assertNull(PassageText.contextBefore(five, null, 3))
        assertNull(PassageText.contextAfter(five, null, 3))
    }

    @Test
    fun contextIsTheSentencesOnEachSideUntruncatedWhenTheyFit() {
        assertEquals(SentenceContext("One. Two.", false), PassageText.contextBefore(five, 2..2, 3))
        assertEquals(SentenceContext("Four. Five.", false), PassageText.contextAfter(five, 2..2, 3))
    }

    @Test
    fun contextSaysSoWhenItLeftSentencesOut() {
        val six = "A. B. C. D. E. F."
        assertEquals(SentenceContext("B. C. D.", true), PassageText.contextBefore(six, 4..4, 3))
        assertEquals(SentenceContext("B. C. D.", true), PassageText.contextAfter(six, 0..0, 3))
    }

    @Test
    fun contextThatFitsExactlyIsNotTruncated() {
        assertEquals(SentenceContext("One. Two. Three.", false), PassageText.contextBefore(five, 3..3, 3))
        assertEquals(SentenceContext("Three. Four. Five.", false), PassageText.contextAfter(five, 0..1, 3))
    }

    @Test
    fun shownContextPointsAtTheRangeAndMarksWhatWasLeftOut() {
        assertEquals("One. Two. …", SentenceContext("One. Two.", false).shownBefore())
        assertEquals("… B. C. D. …", SentenceContext("B. C. D.", true).shownBefore())
        assertEquals("… Four. Five.", SentenceContext("Four. Five.", false).shownAfter())
        assertEquals("… B. C. D. …", SentenceContext("B. C. D.", true).shownAfter())
    }

    @Test
    fun wordRangesPointAtTheWordsAsWordsCountsThem() {
        val texts = listOf(
            "For God so loved the world,",
            "  For  God\n\nso\tloved ",
            "In the beginning\nwas the Word",
            "Бо так Бог полюбив  світ",
            "one",
            "",
            "   ",
        )
        for (text in texts) {
            assertEquals(text, PassageText.words(text), PassageText.wordRanges(text).map { text.substring(it) })
        }
    }

    @Test
    fun wordsCollapseRunsOfWhitespace() {
        assertEquals(listOf("all", "things", "work", "together"), PassageText.words("all  things   work together"))
        assertEquals(listOf("one", "two"), PassageText.words("one  two"))
    }

    @Test
    fun wordSimilarityWeighsSharedCharactersAndLength() {
        assertEquals(1.0, PassageText.wordSimilarity("world", "world"), 1e-9)
        assertEquals(0.8, PassageText.wordSimilarity("world", "word"), 1e-9)
        assertEquals(1.0 / 6, PassageText.wordSimilarity("a", "xyz"), 1e-9)
        assertEquals(5.0 / 6, PassageText.wordSimilarity("Son", "son"), 1e-9)
    }

    @Test
    fun differentWordsOfTheSameLettersLookEqual() {
        assertEquals(1.0, PassageText.wordSimilarity("evil", "live"), 1e-9)
    }

    @Test
    fun emptyTextHasNoWords() {
        assertEquals(emptyList<String>(), PassageText.words(""))
        assertEquals(emptyList<String>(), PassageText.words("  "))
    }

    @Test
    fun firstWordsKeepTheTrailingSpace() {
        assertEquals("a b c ", PassageText.firstWords("a b c d e f", 3))
        assertEquals("a b c d ", PassageText.firstWords("a b c d e f"))
        assertEquals("a b ", PassageText.firstWords("a b"))
    }

    @Test
    fun sameWordIgnoresThePunctuationHangingOffAWord() {
        assertTrue(PassageText.sameWord("good.", "good"))
        assertTrue(PassageText.sameWord("good,", "good."))
        assertTrue(PassageText.sameWord("\"good\"", "good!"))
        assertTrue(PassageText.sameWord("(good)", "good"))
    }

    @Test
    fun sameWordIgnoresCaseInBothAlphabets() {
        assertTrue(PassageText.sameWord("Good", "good"))
        assertTrue(PassageText.sameWord("Даниїла", "даниїла"))
    }

    @Test
    fun sameWordIsEqualityOfLettersNotSimilarity() {
        assertFalse(PassageText.sameWord("good", "god"))
        assertFalse(PassageText.sameWord("things", "thing"))
        assertFalse(PassageText.sameWord("Даниїла", "Даниила"))
    }

    @Test
    fun sameWordKeepsDigits() {
        assertTrue(PassageText.sameWord("123", "123"))
        assertFalse(PassageText.sameWord("123", "124"))
    }

    @Test
    fun twoPiecesOfPurePunctuationAreNeverTheSameWord() {
        assertFalse(PassageText.sameWord("-", "..."))
        assertFalse(PassageText.sameWord("...", "..."))
        assertFalse(PassageText.sameWord("", ""))
    }

    /** What a stored passage may carry, and what the phone keyboard produces instead. */
    private val pairs: List<Triple<String, Int, String>> = listOf(
        Triple("hyphen", 0x2010, "-"),
        Triple("non-breaking hyphen", 0x2011, "-"),
        Triple("figure dash", 0x2012, "-"),
        Triple("en dash", 0x2013, "-"),
        Triple("em dash", 0x2014, "-"),
        Triple("horizontal bar", 0x2015, "-"),
        Triple("minus sign", 0x2212, "-"),
        Triple("left curly double quote", 0x201C, "\""),
        Triple("right curly double quote", 0x201D, "\""),
        Triple("low double quote", 0x201E, "\""),
        Triple("high-reversed double quote", 0x201F, "\""),
        Triple("opening guillemet", 0x00AB, "\""),
        Triple("closing guillemet", 0x00BB, "\""),
        Triple("double prime", 0x2033, "\""),
        Triple("left curly single quote", 0x2018, "'"),
        Triple("right curly single quote", 0x2019, "'"),
        Triple("low single quote", 0x201A, "'"),
        Triple("high-reversed single quote", 0x201B, "'"),
        Triple("prime", 0x2032, "'"),
        Triple("acute accent", 0x00B4, "'"),
        Triple("backtick", 0x0060, "'"),
        Triple("no-break space", 0x00A0, " "),
        Triple("narrow no-break space", 0x202F, " "),
        Triple("thin space", 0x2009, " "),
        Triple("figure space", 0x2007, " "),
        Triple("tab", 0x0009, " "),
        Triple("Cyrillic a", 0x0430, "a"),
        Triple("Cyrillic A", 0x0410, "A"),
        Triple("Cyrillic es", 0x0441, "c"),
        Triple("Cyrillic Es", 0x0421, "C"),
        Triple("Cyrillic ie", 0x0435, "e"),
        Triple("Cyrillic Ie", 0x0415, "E"),
        Triple("Ukrainian i", 0x0456, "i"),
        Triple("Ukrainian I", 0x0406, "I"),
        Triple("Cyrillic o", 0x043E, "o"),
        Triple("Cyrillic O", 0x041E, "O"),
        Triple("Cyrillic er", 0x0440, "p"),
        Triple("Cyrillic Er", 0x0420, "P"),
        Triple("Cyrillic ha", 0x0445, "x"),
        Triple("Cyrillic Ha", 0x0425, "X"),
        Triple("Cyrillic u", 0x0443, "y"),
        Triple("Cyrillic U", 0x0423, "Y"),
    )

    @Test
    fun typedEqualsForgivesEveryLookalikeBothWays() {
        for ((name, code, typed) in pairs) {
            val stored = chr(code)
            assertTrue(name, PassageText.typedEquals("one${typed}two", "one${stored}two"))
            assertTrue(name, PassageText.typedEquals("one${stored}two", "one${typed}two"))
        }
    }

    @Test
    fun everyLookalikeFoldsToItsKeyboardCharacter() {
        for ((name, code, typed) in pairs) {
            assertEquals(name, typed, PassageText.foldTypeable(chr(code)))
        }
    }

    @Test
    fun typedEqualsForgivesTheEllipsis() {
        assertTrue(PassageText.typedEquals("He said... and left", "He said${chr(0x2026)} and left"))
    }

    @Test
    fun typedEqualsForgivesALetterWrittenAsBasePlusCombiningMark() {
        val precomposed = chr(0x0457)
        val decomposed = chr(0x0456) + chr(0x0308)
        assertTrue(PassageText.typedEquals(decomposed, precomposed))
        assertTrue(PassageText.typedEquals(precomposed, decomposed))
    }

    @Test
    fun typedEqualsDoesNotAskForWhitespaceOrLineBreaks() {
        assertTrue(PassageText.typedEquals("one two", "one\ntwo"))
        assertTrue(PassageText.typedEquals("one two", "one   two"))
        assertTrue(PassageText.typedEquals(" one two ", "one two"))
        assertTrue(PassageText.typedEquals("one two", "one　two"))
    }

    @Test
    fun typedEqualsIgnoresUngradedPunctuation() {
        assertTrue(PassageText.typedEquals("In the beginning", "In the beginning,"))
        assertTrue(PassageText.typedEquals("God said: let", "God said, let"))
        assertTrue(PassageText.typedEquals("word - word", "word word"))
    }

    @Test
    fun typedEqualsIsNotWidenedToMisspellings() {
        assertFalse(PassageText.typedEquals("in the begining", "in the beginning"))
        assertFalse(PassageText.typedEquals("word", "words"))
    }

    @Test
    fun typedEqualsNeverFoldsTwoDifferentUkrainianLettersTogether() {
        assertFalse(PassageText.typedEquals(chr(0x0456), chr(0x0457)))
        assertFalse(PassageText.typedEquals(chr(0x0456), chr(0x0438)))
        assertFalse(PassageText.typedEquals("t", chr(0x0442)))
    }

    @Test
    fun foldingKeepsTheLength() {
        val source = "a${chr(0x2014)}b${chr(0x2019)}c${chr(0x00A0)}d${chr(0x0430)}"
        assertEquals("a-b'c da", PassageText.foldTypeable(source))
    }

    @Test
    fun foldingLeavesOtherCharactersAlone() {
        assertEquals("Book 3:16", PassageText.foldTypeable("Book 3:16"))
        val untouched = chr(0x0436) + chr(0x0442) + chr(0x0432)
        assertEquals(untouched, PassageText.foldTypeable(untouched))
    }

    @Test
    fun aLookalikeCountsAsTypedRight() {
        val stored = "God${chr(0x2019)}s word"
        assertEquals(stored.length, PassageText.typedPrefixLength("God's word", stored))
    }

    @Test
    fun theTypedPrefixIgnoresCase() {
        assertEquals(6, PassageText.typedPrefixLength("in the", "In the"))
    }

    @Test
    fun theTypedPrefixStopsAtTheFirstGenuineDifference() {
        assertEquals(8, PassageText.typedPrefixLength("In the bxginning", "In the beginning"))
        assertEquals(0, PassageText.typedPrefixLength("", "In the beginning"))
        assertEquals(0, PassageText.typedPrefixLength("Xn", "In the beginning"))
    }

    @Test
    fun whatIsTypedSoFarIsTheStartOfThePassage() {
        assertTrue(PassageText.typedStartsWith("In the beginning", "In the"))
        assertTrue(PassageText.typedStartsWith("In the beginning", ""))
        assertTrue(PassageText.typedStartsWith("In the beginning", "In the beginning"))
    }

    @Test
    fun aWrongOrTooLongStartIsRejected() {
        assertFalse(PassageText.typedStartsWith("In the beginning", "On the"))
        assertFalse(PassageText.typedStartsWith("In the", "In the beginning was the Word"))
        assertFalse(PassageText.typedStartsWith("beginning", "bxg"))
    }

    @Test
    fun theStartForgivesWhatAKeyboardCannotProduce() {
        val stored = "God${chr(0x2019)}s word endures"
        assertTrue(PassageText.typedStartsWith(stored, "God's word"))
        assertTrue(PassageText.typedStartsWith("God${chr(0x2019)}s", "god's"))
        assertTrue(PassageText.typedStartsWith("${chr(0x0406)}сус", "I"))
    }

    @Test
    fun aStartTypedWithACombiningMarkStillCounts() {
        val word = "${chr(0x0457)}жа"
        assertTrue(PassageText.typedStartsWith(word, chr(0x0456) + chr(0x0308)))
    }
}
