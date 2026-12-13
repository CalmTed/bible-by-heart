package com.calmted.biblebyheart.share

import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals

import org.junit.Test

class TakeSharedTranslationTest {
    private companion object {
        const val OGIENKO = "ukr-ogi"
    }

    private val shipped = ShippedTranslations.ALL.map { KnownTranslation(it.id, it.name, it.language) }

    private fun take(text: String, known: List<KnownTranslation> = shipped): SharedStamp =
        takeSharedTranslation(text, known)

    @Test
    fun readsAndRemovesACodeClosingTheReferenceLine() {
        assertEquals(SharedStamp("John 3:16 ", TranslationText.ESV), take("John 3:16 ESV"))
    }

    @Test
    fun takesTheRegisteredMarkWithTheCode() {
        assertEquals("John 3:16 ", take("John 3:16 ESV®").text)
    }

    @Test
    fun readsACodeOpeningTheTextInFrontOfASeparator() {
        assertEquals(SharedStamp(": In the beginning", TranslationText.ESV), take("ESV: In the beginning"))
        assertEquals(TranslationText.ESV, take("ESV [1] In the beginning").translationId)
    }

    @Test
    fun readsACodeSittingAloneOnItsOwnLine() {
        assertEquals(TranslationText.ESV, take("ESV\nIn the beginning").translationId)
    }

    @Test
    fun readsATranslatorNamedInBracketsWithTheBrackets() {
        assertEquals(
            SharedStamp("Лк 2:22: \"текст\" ", OGIENKO),
            take("Лк 2:22: \"текст\" (Огієнко)"),
        )
    }

    @Test
    fun readsATranslationNamedInFullFromTheCatalogue() {
        assertEquals(
            ShippedTranslations.TURKONIAK,
            take("Пс 23:1 Переклад Турконяка").translationId,
        )
    }

    @Test
    fun recognisesTheSynodal() {
        assertEquals(
            SharedStamp("Иоанна 3:16 ", ShippedTranslations.SYNODAL),
            take("Иоанна 3:16 Синодальный перевод"),
        )
        assertEquals(ShippedTranslations.SYNODAL, take("Иоанна 3:16 (Синодальный)").translationId)
    }

    @Test
    fun removesATranslationTheAppHasNoTextForAndNamesNone() {
        assertEquals(SharedStamp("John 3:16 ", null), take("John 3:16 NIV"))
    }

    @Test
    fun namesNoTranslationWhenThePersonDoesNotHaveThatSource() {
        val withoutEsv = shipped.filter { it.id != TranslationText.ESV }
        assertEquals(SharedStamp("John 3:16 ", null), take("John 3:16 ESV", withoutEsv))
    }

    @Test
    fun keepsAnAllCapsWordThatIsPartOfTheVerse() {
        val verse = "The LORD is my shepherd"
        assertEquals(verse, take(verse).text)
        assertEquals("I AM has sent me", take("I AM has sent me").text)
    }

    @Test
    fun keepsACodeThatIsNotStandingApartFromTheVerse() {
        val verse = "cast the NET on the right side"
        assertEquals(verse, take(verse).text)
    }

    @Test
    fun keepsACodeThatOnlyLooksLikeOneBecauseOfItsCase() {
        val verse = "he cast the net on the right side"
        assertEquals(verse, take(verse).text)
    }

    @Test
    fun doesNotCutInsideALongerWord() {
        assertEquals("WEBSITE", take("WEBSITE").text)
    }

    @Test
    fun takesAnAliasAndTheFullNameItSitsInsideOnlyOnce() {
        assertEquals(
            SharedStamp("Пс 23:1 ", OGIENKO),
            take("Пс 23:1 Переклад Огієнка"),
        )
    }

    @Test
    fun leavesTextThatNamesNothingUntouched() {
        val verse = "Бо так полюбив Бог світ"
        assertEquals(SharedStamp(verse, null), take(verse))
    }
}
