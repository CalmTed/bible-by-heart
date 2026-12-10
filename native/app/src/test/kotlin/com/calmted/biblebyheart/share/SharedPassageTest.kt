package com.calmted.biblebyheart.share

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Real share payloads, character for character: the pieces (cleaning, stamp, address) only
// compose correctly in one order, and only a whole payload proves it.
class SharedPassageTest {
    private val known = ShippedTranslations.ALL.map { KnownTranslation(it.id, it.name, it.language) }

    private val ldquo = "“"
    private val rdquo = "”"
    private val emDash = "—"
    private val nbsp = " "

    @Test
    fun takesAYouVersionEnglishShareApart() {
        val shared = "${ldquo}For God so loved the world, that he gave his only Son.$rdquo\n\n" +
            "John 3:16 ESV\n\n" +
            "https://www.bible.com/bible/59/JHN.3.16"
        val parsed = parseSharedPassage(shared, known)
        assertEquals("For God so loved the world, that he gave his only Son.", parsed.passageText)
        assertEquals(Address(42, 3, 16), parsed.address)
        assertEquals(TranslationText.ESV, parsed.translationId)
    }

    @Test
    fun takesAMyBibleShareApartTheColonIsTheReferencesNotTheVerses() {
        val shared = "Лк 2:22: \"А коли сповнились дні очищення їх за Законом Мойсеєвим.\""
        val parsed = parseSharedPassage(shared, known)
        assertEquals("А коли сповнились дні очищення їх за Законом Мойсеєвим.", parsed.passageText)
        assertEquals(Address(41, 2, 22), parsed.address)
    }

    @Test
    fun takesTheTranslatorsNameOffAMyBibleShareAndReadsIt() {
        val shared = "Лк 2:22: \"А коли сповнились дні очищення їх.\" (Огієнко)"
        val parsed = parseSharedPassage(shared, known)
        assertEquals("А коли сповнились дні очищення їх.", parsed.passageText)
        assertEquals("ukr-ogi", parsed.translationId)
    }

    @Test
    fun takesALeadingCodeApartAndStillKnowsWhatItWas() {
        val shared = "ESV [1] In the beginning, God created the heavens and the earth. Genesis 1:1"
        val parsed = parseSharedPassage(shared, known)
        assertEquals("In the beginning, God created the heavens and the earth.", parsed.passageText)
        assertEquals(TranslationText.ESV, parsed.translationId)
    }

    @Test
    fun removesATranslationTheAppCannotFetchAndNamesNoneWhenNoLanguageGuessFits() {
        val parsed = parseSharedPassage("John 3:16 NIV\nFor God so loved the world", known)
        assertEquals("For God so loved the world", parsed.passageText)
        // Nothing named a translation, so the English reference guesses the first English one.
        assertEquals(ShippedTranslations.KJV, parsed.translationId)
    }

    @Test
    fun prefersTheNamedTranslationOverTheAddressLanguage() {
        val parsed = parseSharedPassage("Лк 2:22 \"текст\" Переклад Турконяка", known)
        assertEquals(ShippedTranslations.TURKONIAK, parsed.translationId)
    }

    @Test
    fun keepsAnAllCapsVerseWordOutOfTheTranslationsBusiness() {
        val parsed = parseSharedPassage("Psalms${nbsp}23:1 $emDash The LORD is my shepherd", known)
        assertEquals("The LORD is my shepherd", parsed.passageText)
    }

    @Test
    fun givesNoAddressWhenTheShareCarriesNoReference() {
        val parsed = parseSharedPassage("For God so loved the world", known)
        assertNull(parsed.address)
        assertEquals("For God so loved the world", parsed.passageText)
        assertNull(parsed.translationId)
    }

    @Test
    fun survivesAShareThatIsNothingButALink() {
        assertEquals("", parseSharedPassage("https://bible.com/x", known).passageText)
    }
}
