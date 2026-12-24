package com.calmted.biblebyheart.translations

import com.calmted.biblebyheart.StringFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EsvCreditTest {
    @Test
    fun isDueWhereSomeTextShownIsTheEsvs() {
        assertTrue(EsvCredit.due(listOf(ShippedTranslations.KJV, TranslationText.ESV, null)))
        assertFalse(EsvCredit.due(ShippedTranslations.ALL.map { it.id } - TranslationText.ESV + null))
        assertFalse(EsvCredit.due(emptyList()))
    }

    @Test
    fun onlyAnEsvPassageIsNamedBesideItsText() {
        assertEquals("John 3:16 · ESV", EsvCredit.named("John 3:16", TranslationText.ESV))
        assertEquals("John 3:16", EsvCredit.named("John 3:16", ShippedTranslations.KJV))
        assertEquals("John 3:16", EsvCredit.named("John 3:16", null))
    }

    @Test
    fun theNoticeIsInItsOwnersWordsInBothLanguages() {
        val notices = StringFiles.all().filter { (name, _) -> name == "esv_notice" }.map { it.second }
        assertEquals(2, notices.size)
        assertEquals(1, notices.toSet().size)
        assertTrue("(The Holy Bible, English Standard Version®), © 2001 by Crossway" in notices.first())
    }
}
