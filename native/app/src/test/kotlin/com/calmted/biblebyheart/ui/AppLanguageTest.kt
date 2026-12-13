package com.calmted.biblebyheart.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun aUkrainianPhoneOpensInUkrainian() {
        assertEquals(AppLanguage.UKRAINIAN, AppLanguage.forPhone("uk"))
    }

    @Test
    fun aRussianPhoneOpensInUkrainianNotEnglish() {
        assertEquals(AppLanguage.UKRAINIAN, AppLanguage.forPhone("ru"))
    }

    @Test
    fun everyOtherPhoneOpensInEnglish() {
        for (code in listOf("en", "de", "pl", "be", "")) {
            assertEquals(code, AppLanguage.ENGLISH, AppLanguage.forPhone(code))
        }
    }

    @Test
    fun aPhoneNamingNoLanguageOpensInEnglish() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.forPhone(null))
    }

    @Test
    fun theLanguageCodeIsReadWithoutRegardToCase() {
        assertEquals(AppLanguage.UKRAINIAN, AppLanguage.forPhone("RU"))
    }
}
