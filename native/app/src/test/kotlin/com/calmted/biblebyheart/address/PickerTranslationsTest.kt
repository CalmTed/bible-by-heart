package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerTranslationsTest {
    private val shipped = ShippedTranslations.ALL

    @Test
    fun theShippedTranslationsAreOfferedInTheirOrder() {
        assertEquals(shipped.map { it.id to it.name }, PickerTranslations.offered(shipped))
    }

    @Test
    fun aPickerCanBeAtOwnTextAndAShippedTranslation() {
        assertTrue(PickerTranslations.offers(OwnText.ID, shipped))
        assertTrue(PickerTranslations.offers(ShippedTranslations.KJV, shipped))
    }

    @Test
    fun anIdNotShippedIsNotOffered() {
        assertFalse(PickerTranslations.offers("unknown", shipped))
    }
}
