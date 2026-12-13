package com.calmted.biblebyheart.share

import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedOwnTextTest {
    @Test
    fun aSharedVerseIsTheOwnTextOfAShippedTranslation() {
        assertEquals("In the beginning", sharedOwnText(ShippedTranslations.KJV, "In the beginning"))
    }

    @Test
    fun anEsvVerseIsKeptAsOwnTextToo() {
        assertEquals("In the beginning", sharedOwnText(TranslationText.ESV, "In the beginning"))
    }

    @Test
    fun aShareWithoutAVerseGivesNoOwnText() {
        assertNull(sharedOwnText(ShippedTranslations.TURKONIAK, "   "))
        assertNull(sharedOwnText(ShippedTranslations.TURKONIAK, ""))
    }

    @Test
    fun ownTextIsKeptForOwnTextPassages() {
        assertEquals("Слово", sharedOwnText(OwnText.ID, "Слово"))
    }
}
