package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.NamedTranslation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationNamesTest {
    private val named = NamedTranslation(
        id = "named-1", updatedAt = 1, name = "Мій переклад", bookNames = BookNameLanguage.RUSSIAN,
    )
    private val byId = mapOf(named.id to named)

    @Test
    fun aNamedTranslationIsNamedByThePersonAndItsBooksAreInTheLanguageTheyChose() {
        assertEquals("Мій переклад", TranslationNames.of(named.id, byId))
        assertEquals(BookNameLanguage.RUSSIAN, TranslationNames.language(named.id, byId, BookNameLanguage.ENGLISH))
    }

    @Test
    fun aNamedTranslationsTextIsTypedAndAShippedOneIsFetched() {
        assertTrue(TranslationNames.typed(named.id, byId))
        assertFalse(TranslationNames.typed(ShippedTranslations.KJV, byId))
        assertTrue(TranslationNames.typed(OwnText.ID, byId))
    }

    @Test
    fun aShippedTranslationKeepsItsOwnNameAndLanguageWhateverTheNamedOnesAre() {
        assertEquals("KJV", TranslationNames.of(ShippedTranslations.KJV, byId))
        assertEquals(BookNameLanguage.ENGLISH, TranslationNames.language(ShippedTranslations.KJV, byId, BookNameLanguage.UKRAINIAN))
    }

    @Test
    fun ownTextHasNoNameHereAndTakesTheInterfacesLanguage() {
        assertNull(TranslationNames.of(OwnText.ID, byId))
        assertEquals(BookNameLanguage.UKRAINIAN, TranslationNames.language(OwnText.ID, byId, BookNameLanguage.UKRAINIAN))
    }

    @Test
    fun aDeletedNamedTranslationStillNamesThePassagesThatCarryIt() {
        val deleted = named.copy(deleted = true, updatedAt = 2)
        assertEquals("Мій переклад", TranslationNames.of(named.id, mapOf(deleted.id to deleted)))
        assertTrue(TranslationNames.typed(named.id, mapOf(deleted.id to deleted)))
    }
}
