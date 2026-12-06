package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
