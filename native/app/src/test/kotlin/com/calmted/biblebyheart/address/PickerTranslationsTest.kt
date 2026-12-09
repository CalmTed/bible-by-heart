package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.NamedTranslation
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.ShippedTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerTranslationsTest {
    private val shipped = ShippedTranslations.ALL
    private val mine = NamedTranslation("named-1", 1L, name = "Моя", bookNames = BookNameLanguage.UKRAINIAN)
    private val gone = NamedTranslation("named-2", 2L, deleted = true, name = "Old", bookNames = BookNameLanguage.ENGLISH)
    private val named = mapOf(mine.id to mine, gone.id to gone)

    @Test
    fun namedTranslationsAreOfferedAfterTheShippedOnesWithoutDeletedOnes() {
        val offered = PickerTranslations.offered(shipped, named)
        assertEquals(shipped.map { it.id } + mine.id, offered.map { it.first })
        assertEquals("Моя", offered.last().second)
    }

    @Test
    fun aPickerCanBeAtOwnTextShippedAndNamedTranslationsIncludingDeletedOnes() {
        assertTrue(PickerTranslations.offers(OwnText.ID, shipped, named))
        assertTrue(PickerTranslations.offers(ShippedTranslations.KJV, shipped, named))
        assertTrue(PickerTranslations.offers(mine.id, shipped, named))
        assertTrue(PickerTranslations.offers(gone.id, shipped, named))
    }

    @Test
    fun anIdNeitherShippedNorNamedIsNotOffered() {
        assertFalse(PickerTranslations.offers("unknown", shipped, named))
        assertFalse(PickerTranslations.offers(mine.id, shipped, emptyMap()))
    }
}
