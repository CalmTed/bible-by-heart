package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.suggestions.SuggestionTexts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShippedTranslationsTest {
    @Test
    fun aUkrainianPhoneStartsWithTurkoniak() {
        assertEquals(ShippedTranslations.TURKONIAK, ShippedTranslations.defaultFor("uk", online = true))
        assertEquals(ShippedTranslations.TURKONIAK, ShippedTranslations.defaultFor("UK", online = false))
    }

    @Test
    fun aRussianPhoneStartsWithTheSynodal() {
        assertEquals(ShippedTranslations.SYNODAL, ShippedTranslations.defaultFor("ru", online = true))
        assertEquals(ShippedTranslations.SYNODAL, ShippedTranslations.defaultFor("ru", online = false))
    }

    @Test
    fun anyOtherPhoneStartsWithTheEsvOnlineAndTheKjvOffline() {
        for (language in listOf("en", "de", "pl", null)) {
            assertEquals(TranslationText.ESV, ShippedTranslations.defaultFor(language, online = true))
            assertEquals(ShippedTranslations.KJV, ShippedTranslations.defaultFor(language, online = false))
        }
    }

    @Test
    fun everyDefaultIsOffered() {
        for (language in listOf("uk", "ru", "en")) {
            for (online in listOf(true, false)) {
                assertNotNull(ShippedTranslations.of(ShippedTranslations.defaultFor(language, online)))
            }
        }
    }

    @Test
    fun theInterfaceLanguageComesFirstAndTheRussianLast() {
        assertEquals(
            listOf("ukr-turk", "ukr-ogi", "ukr-hom", "ukr-kul", "esv", "eng-kjv", "rus-syn"),
            ShippedTranslations.inOrder(BookNameLanguage.UKRAINIAN).map { it.id },
        )
        assertEquals(
            listOf("esv", "eng-kjv", "ukr-turk", "ukr-ogi", "ukr-hom", "ukr-kul", "rus-syn"),
            ShippedTranslations.inOrder(BookNameLanguage.ENGLISH).map { it.id },
        )
        assertEquals("rus-syn", ShippedTranslations.inOrder(BookNameLanguage.RUSSIAN).last().id)
    }

    @Test
    fun theSuggestionsBundleTextForEveryOfflineDefault() {
        for (language in listOf("uk", "ru", "en")) {
            val id = ShippedTranslations.defaultFor(language, online = false)
            assertTrue(id, id in SuggestionTexts.TRANSLATIONS)
        }
    }
}
