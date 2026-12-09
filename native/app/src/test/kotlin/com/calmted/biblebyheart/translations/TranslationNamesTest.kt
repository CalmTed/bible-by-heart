package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.data.BookNameLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationNamesTest {
    @Test
    fun ownTextIsTypedAndAShippedTranslationIsFetched() {
        assertTrue(TranslationNames.typed(OwnText.ID))
        assertFalse(TranslationNames.typed(ShippedTranslations.KJV))
    }

    @Test
    fun aShippedTranslationKeepsItsOwnNameAndLanguage() {
        assertEquals("KJV", TranslationNames.of(ShippedTranslations.KJV))
        assertEquals(BookNameLanguage.ENGLISH, TranslationNames.language(ShippedTranslations.KJV, BookNameLanguage.UKRAINIAN))
    }

    @Test
    fun ownTextHasNoNameHereAndTakesTheInterfacesLanguage() {
        assertNull(TranslationNames.of(OwnText.ID))
        assertEquals(BookNameLanguage.UKRAINIAN, TranslationNames.language(OwnText.ID, BookNameLanguage.UKRAINIAN))
    }

    @Test
    fun anUnknownIdHasNoNameAndTakesTheInterfacesLanguage() {
        assertNull(TranslationNames.of("gone"))
        assertEquals(BookNameLanguage.ENGLISH, TranslationNames.language("gone", BookNameLanguage.ENGLISH))
    }
}
