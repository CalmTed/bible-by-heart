package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.data.BookNameLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ShippedTranslationsTest {
    @Test
    fun aUkrainianPhoneStartsWithTurkoniak() {
        assertEquals(ShippedTranslations.TURKONIAK, ShippedTranslations.defaultFor("uk"))
        assertEquals(ShippedTranslations.TURKONIAK, ShippedTranslations.defaultFor("UK"))
    }

    @Test
    fun aRussianPhoneStartsWithTheSynodal() {
        assertEquals(ShippedTranslations.SYNODAL, ShippedTranslations.defaultFor("ru"))
    }

    @Test
    fun anyOtherPhoneStartsWithTheKjv() {
        for (language in listOf("en", "de", "pl", null)) {
            assertEquals(ShippedTranslations.KJV, ShippedTranslations.defaultFor(language))
        }
    }

    @Test
    fun aStoredChoiceOfferedWinsOverThePhonesDefault() {
        assertEquals(ShippedTranslations.KJV, ShippedTranslations.chosen(ShippedTranslations.KJV, "uk"))
        assertEquals(ShippedTranslations.SYNODAL, ShippedTranslations.chosen(ShippedTranslations.SYNODAL, null))
        assertEquals(TranslationText.ESV, ShippedTranslations.chosen(TranslationText.ESV, "en"))
    }

    @Test
    fun noChoiceOrAnUnknownOneFallsBackToThePhonesDefault() {
        assertEquals(ShippedTranslations.TURKONIAK, ShippedTranslations.chosen(null, "uk"))
        assertEquals(ShippedTranslations.KJV, ShippedTranslations.chosen("gone", "de"))
        assertEquals(ShippedTranslations.KJV, ShippedTranslations.chosen(OwnText.ID, "de"))
    }

    @Test
    fun everyDefaultIsOffered() {
        for (language in listOf("uk", "ru", "en")) {
            assertNotNull(ShippedTranslations.of(ShippedTranslations.defaultFor(language)))
        }
    }

    @Test
    fun theInterfaceLanguageComesFirstAndTheRussianLast() {
        assertEquals(
            listOf("ukr-turk", "ukr-ogi", "ukr-hom", "ukr-kul", "eng-kjv", "esv", "rus-syn"),
            ShippedTranslations.inOrder(BookNameLanguage.UKRAINIAN).map { it.id },
        )
        assertEquals(
            listOf("eng-kjv", "esv", "ukr-turk", "ukr-ogi", "ukr-hom", "ukr-kul", "rus-syn"),
            ShippedTranslations.inOrder(BookNameLanguage.ENGLISH).map { it.id },
        )
        assertEquals("rus-syn", ShippedTranslations.inOrder(BookNameLanguage.RUSSIAN).last().id)
    }
}
