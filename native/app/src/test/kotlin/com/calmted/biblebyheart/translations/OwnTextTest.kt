package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.BookNameLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnTextTest {
    /** Every chapter's highest verse, book by book, so two numberings compare as one value. */
    private fun verses(numbering: Numbering): List<List<Int>> = (0 until Address.BOOK_COUNT).map { book ->
        (1..numbering.chapterCount(book)).map { numbering.lastVerse(book, it) }
    }

    @Test
    fun ownTextIsStoredWithNoTranslationAndEveryTranslationWithItsOwn() {
        assertNull(OwnText.storedId(OwnText.ID))
        assertEquals(ShippedTranslations.KJV, OwnText.storedId(ShippedTranslations.KJV))
    }

    @Test
    fun ownTextNamesItsBooksInTheInterfacesLanguageAndATranslationInItsOwn() {
        assertEquals(BookNameLanguage.UKRAINIAN, OwnText.language(OwnText.ID, BookNameLanguage.UKRAINIAN))
        assertEquals(BookNameLanguage.ENGLISH, OwnText.language(OwnText.ID, BookNameLanguage.ENGLISH))
        assertEquals(BookNameLanguage.RUSSIAN, OwnText.language(ShippedTranslations.SYNODAL, BookNameLanguage.ENGLISH))
        assertNull(OwnText.language("gone", BookNameLanguage.ENGLISH))
    }

    @Test
    fun ownTextIsNumberedAsTurkoniakInUkrainianAndAsTheKjvOtherwise() {
        val turkoniak = verses(Numbering.of(ShippedTranslations.TURKONIAK))
        val kjv = verses(Numbering.KJV)
        // The two numberings differ somewhere, so the language really picks one of them.
        assertTrue(turkoniak != kjv)
        assertEquals(turkoniak, verses(OwnText.numbering(OwnText.ID, BookNameLanguage.UKRAINIAN)))
        assertEquals(kjv, verses(OwnText.numbering(OwnText.ID, BookNameLanguage.ENGLISH)))
        assertEquals(kjv, verses(OwnText.numbering(ShippedTranslations.KJV, BookNameLanguage.UKRAINIAN)))
    }
}
