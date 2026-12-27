package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AskedTestTest {
    private val john316 = Address(42, 3, 16)
    private val john = passage("john", john316, text = LONG_TEXT)
    private val standing = LevelStanding(john, perfectRun = 0)

    private fun planned(sentences: IntRange? = null) = PlannedTest(
        "john", TestLevel.L10,
        TestQuestion(addressOptions = listOf(Address(44, 5, 8), john316, Address(61, 4, 9)), sentences = sentences),
    )

    @Test
    fun showsAddressesInThePassageLanguageWithTheRightOneMarked() {
        val asked = AskedTest.addressOf(planned(), john, LONG_TEXT, BookNameLanguage.ENGLISH, standing)
        assertEquals(listOf("Romans 5:8", "John 3:16", "1 John 4:9"), asked.options)
        assertEquals(1, asked.right)
        assertEquals("John 3:16", asked.rightOption)
    }

    @Test
    fun namesBooksInUkrainianForAUkrainianTranslation() {
        val asked = AskedTest.addressOf(planned(), john, LONG_TEXT, BookNameLanguage.UKRAINIAN, standing)
        assertEquals(john316.format(BookNameLanguage.UKRAINIAN), asked.rightOption)
    }

    private val short = passage("romans", Address(44, 5, 8), text = "But God commendeth his love toward us.")
    private val long = passage("isaiah", Address(22, 52, 5), text = "But he was wounded for our transgressions, he was bruised for our iniquities.")

    private fun plannedText(sentences: IntRange? = null) = PlannedTest(
        "john", TestLevel.L11,
        TestQuestion(passageOptionIds = listOf("romans", "john", "isaiah"), sentences = sentences),
    )

    @Test
    fun choosingTextShowsTheAddressAndEachOptionsTextWithTheRightOneMarked() {
        val asked = AskedTest.textFor(plannedText(), john, listOf(long, john, short), { it.text }, BookNameLanguage.ENGLISH, standing)
        assertEquals("John 3:16", asked.prompt)
        assertEquals(1, asked.right)
        assertTrue(asked.choosesText)
        assertEquals("But God commendeth his love toward us.", asked.options[0])
        assertEquals("For God so loved the world, that he gave his onl...", asked.options[1])
        assertEquals("But he was wounded for our transgressions, he wa...", asked.options[2])
    }

    @Test
    fun choosingAnAddressIsNotChoosingText() {
        assertFalse(AskedTest.addressOf(planned(), john, LONG_TEXT, BookNameLanguage.ENGLISH, standing).choosesText)
    }

    @Test
    fun optionTextShowsTheSamePartPulledBackToWhatAShorterTextHas() {
        assertEquals("...That whosoever believeth in him should not per...", AskedTest.optionText(LONG_TEXT, 1..1))
        assertEquals("...But that the world through him might be saved.", AskedTest.optionText(LONG_TEXT, 3..3))
        val two = "First sentence of this one. Second sentence, also long enough."
        assertEquals("...Second sentence, also long enough.", AskedTest.optionText(two, 2..3))
    }

    @Test
    fun optionTextIsTheWholeTextWhenThePartIsTooShort() {
        val text = "Jesus wept. And the Jews said, Behold how he loved him!"
        assertEquals("Jesus wept. And the Jews said, Behold how he love...", AskedTest.optionText(text, 0..0))
        assertEquals("Jesus wept.", AskedTest.optionText("Jesus wept.", 0..0))
    }

    @Test
    fun aChoosingTextOptionMissingFromTheLibraryIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            AskedTest.textFor(plannedText(), john, listOf(john, short), { it.text }, BookNameLanguage.ENGLISH, standing)
        }
    }

    private fun plannedPlace(sentences: IntRange? = null) = PlannedTest("john", TestLevel.L20, TestQuestion(sentences = sentences))

    @Test
    fun placingTheTextShowsItsPartAndTakesOnlyThePassageAddress() {
        val asked = AskedTest.placeOf(plannedPlace(1..1), john, LONG_TEXT, BookNameLanguage.ENGLISH, standing)
        assertEquals("...That whosoever believeth in him should not perish, but have everlasting life....", asked.prompt)
        assertEquals("John 3:16", asked.rightOption)
        assertEquals(AskedTest.Place(john316, ShippedTranslations.KJV, BookNameLanguage.ENGLISH), asked.place)
        assertTrue(asked.isRight(Answer.At(john316)))
        assertFalse(asked.isRight(Answer.At(Address(42, 3, 16, 3, 17))))
        assertFalse(asked.isRight(Answer.At(Address(42, 3, 17))))
        assertTrue(asked.takes(Answer.At(Address(0, 1, 1))))
        assertFalse(asked.takes(Answer.Option(0)))
    }

    @Test
    fun ownTextIsPlacedInTheOwnTextNumbering() {
        val own = passage("own", john316, translationId = null, text = LONG_TEXT)
        val asked = AskedTest.placeOf(plannedPlace(), own, LONG_TEXT, BookNameLanguage.UKRAINIAN, LevelStanding(own, perfectRun = 0))
        assertEquals(OwnText.ID, asked.place?.translationId)
        assertEquals(LONG_TEXT, asked.prompt)
    }

    @Test
    fun aTestWithOptionsTakesOnlyItsOwnOptions() {
        val asked = AskedTest.addressOf(planned(), john, LONG_TEXT, BookNameLanguage.ENGLISH, standing)
        assertTrue(asked.takes(Answer.Option(2)))
        assertFalse(asked.takes(Answer.Option(3)))
        assertFalse(asked.takes(Answer.At(john316)))
        assertTrue(asked.isRight(Answer.Option(1)))
        assertFalse(asked.isRight(Answer.Option(0)))
    }

    @Test
    fun showsTheWholeTextOrTheAskedPartWithDotsWhereItGoesOn() {
        assertEquals(LONG_TEXT, AskedTest.addressOf(planned(), john, LONG_TEXT, BookNameLanguage.ENGLISH, standing).prompt)
        val part = AskedTest.addressOf(planned(1..1), john, LONG_TEXT, BookNameLanguage.ENGLISH, standing).prompt
        assertEquals("...That whosoever believeth in him should not perish, but have everlasting life....", part)
    }

    @Test
    fun aTestThatShowsEsvTextSaysSoAtEveryLevel() {
        val esv = passage("john", john316, translationId = TranslationText.ESV, text = "")
        val other = passage("romans", Address(44, 5, 8))
        val isaiah = passage("isaiah", Address(22, 53, 5))
        val textOf = { p: Passage -> p.text.ifEmpty { LONG_TEXT } }
        fun places(passage: Passage) = listOf(
            AskedTest.addressOf(planned(), passage, LONG_TEXT, BookNameLanguage.ENGLISH, standing),
            AskedTest.placeOf(plannedPlace(), passage, LONG_TEXT, BookNameLanguage.ENGLISH, standing),
            AskedTest.firstWordsOf(plannedPlace(), passage, listOf(passage), textOf, BookNameLanguage.ENGLISH, standing),
            AskedTest.gapsOf(plannedPlace(), passage, LONG_TEXT, BookNameLanguage.ENGLISH, standing),
            AskedTest.typingOf(plannedPlace(), passage, LONG_TEXT, BookNameLanguage.ENGLISH, standing),
            AskedTest.textFor(plannedText(), passage, listOf(other, passage, isaiah), textOf, BookNameLanguage.ENGLISH, standing),
        )
        assertTrue(places(esv).all { it.showsEsv })
        assertTrue(places(john).none { it.showsEsv })
        // An option to choose from may be the ESV's while the passage asked is not.
        val option = passage("romans", Address(44, 5, 8), translationId = TranslationText.ESV, text = "")
        assertTrue(AskedTest.textFor(plannedText(), john, listOf(option, john, isaiah), textOf, BookNameLanguage.ENGLISH, standing).showsEsv)
    }
}

class AskedFirstWordsTest {
    private val john = passage("john", Address(42, 3, 16), text = GeneratorFixtures.LONG_TEXT)
    private val fear = passage("fear", Address(55, 1, 7), text = "For God hath not given us the spirit of fear.")
    private val textless = passage("textless", Address(1, 1, 1), text = "")
    private val ukrainian = passage("ukrainian", Address(42, 3, 16), translationId = ShippedTranslations.TURKONIAK, text = "Бо Бог так полюбив світ.")
    private val gone = passage("gone", Address(1, 1, 2), text = "For God created the heaven.", deleted = true)
    private val planned = PlannedTest("john", TestLevel.L21, TestQuestion())

    private fun asked() = AskedTest.firstWordsOf(
        planned, john, listOf(fear, john, textless, ukrainian, gone), { it.text }, BookNameLanguage.ENGLISH, LevelStanding(john, perfectRun = 0),
    )

    @Test
    fun showsTheAddressAndTheStartOfTheRightPassage() {
        val asked = asked()
        assertEquals("John 3:16", asked.prompt)
        assertEquals(listOf("For God so loved the world, that he gave his onl..."), asked.options)
        assertFalse(asked.choosesText)
    }

    @Test
    fun findsAmongLivePassagesWithTextInItsOwnTranslation() {
        assertEquals(listOf("fear", "john"), asked().firstWords?.passages?.map { it.passageId })
    }

    @Test
    fun takesAFoundPassageAndIsRightOnlyForItsOwn() {
        val asked = asked()
        assertTrue(asked.takes(Answer.Found("fear")))
        assertFalse(asked.takes(Answer.Found("ukrainian")))
        assertFalse(asked.takes(Answer.Option(0)))
        assertFalse(asked.takes(Answer.At(Address(42, 3, 16))))
        assertTrue(asked.isRight(Answer.Found("john")))
        assertFalse(asked.isRight(Answer.Found("fear")))
    }

    @Test
    fun aPassageWithoutTextCannotBeFound() {
        assertThrows(IllegalArgumentException::class.java) {
            AskedTest.firstWordsOf(planned, textless, listOf(textless, fear), { it.text }, BookNameLanguage.ENGLISH, LevelStanding(textless, perfectRun = 0))
        }
    }
}

class AskedTypingTest {
    private val john316 = Address(42, 3, 16)
    private val john = passage("john", john316, text = LONG_TEXT)
    private val standing = LevelStanding(john, perfectRun = 0)

    private fun asked(showsAddress: Boolean, sentences: IntRange? = null, level: TestLevel = TestLevel.L40) = AskedTest.typingOf(
        PlannedTest("john", level, TestQuestion(showsAddress = showsAddress, sentences = sentences)),
        john, LONG_TEXT, BookNameLanguage.ENGLISH, standing,
    )

    @Test
    fun levelFiveChecksWithMoreCutsForEachSentencePastTwo() {
        assertNull(asked(showsAddress = true).typing?.cuts)
        assertEquals(TestRules.CHECK_CUTS + 2, asked(showsAddress = true, level = TestLevel.L50).typing?.cuts)
        assertEquals(TestRules.CHECK_CUTS, asked(showsAddress = true, sentences = 1..2, level = TestLevel.L50).typing?.cuts)
    }

    @Test
    fun underTheAddressTheWholeTextIsTypedFromNothing() {
        val asked = asked(showsAddress = true)
        assertEquals("John 3:16", asked.prompt)
        assertEquals(LONG_TEXT, asked.typing?.text)
        assertEquals("", asked.typing?.start)
        assertEquals(null, asked.place)
        assertFalse(asked.choosing)
        assertFalse(asked.takes(Answer.Option(0)))
        assertFalse(asked.takes(Answer.At(john316)))
    }

    @Test
    fun fromItsFirstWordsTheAskedPartIsTypedThenPlaced() {
        val asked = asked(showsAddress = false, sentences = 1..1)
        assertEquals("That whosoever believeth in him should not perish, but have everlasting life.", asked.typing?.text)
        assertEquals("That whosoever believeth in ", asked.typing?.start)
        assertEquals(john316, asked.place?.address)
        assertEquals(listOf("John 3:16"), asked.options)
        assertTrue(asked.takes(Answer.At(john316)))
    }

    @Test
    fun aPartOfALongerPassageHasTheSentencesAroundItQuietlyPointingAtIt() {
        val typing = asked(showsAddress = true, sentences = 1..2).typing
        assertEquals("For God so loved the world, that he gave his only begotten Son. …", typing?.before)
        assertEquals("… But that the world through him might be saved.", typing?.after)
    }

    @Test
    fun theWholePassageHasNothingAroundIt() {
        val typing = asked(showsAddress = true).typing
        assertEquals("", typing?.before)
        assertEquals("", typing?.after)
    }

    @Test
    fun aPartAtThePassagesStartHasOnlyTheSentencesAfterIt() {
        val typing = asked(showsAddress = false, sentences = 0..1).typing
        assertEquals("", typing?.before)
        assertEquals("… For God sent not his Son into the world to condemn the world. But that the world through him might be saved.", typing?.after)
    }

    @Test
    fun aPartTooShortToStartFromItsFirstWordsIsAskedUnderTheAddress() {
        val short = passage("short", john316, text = "Jesus wept. And the Jews said, Behold how he loved him!")
        val asked = AskedTest.typingOf(
            PlannedTest("short", TestLevel.L40, TestQuestion(showsAddress = false, sentences = 0..0)),
            short, short.text, BookNameLanguage.ENGLISH, LevelStanding(short, perfectRun = 0),
        )
        assertEquals("", asked.typing?.start)
        assertEquals(null, asked.place)
    }
}
