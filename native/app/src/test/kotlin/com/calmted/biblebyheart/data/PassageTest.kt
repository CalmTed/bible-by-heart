package com.calmted.biblebyheart.data

import com.calmted.biblebyheart.address.Address
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PassageTest {
    private fun passage(translationId: String?, text: String) =
        Passage(id = "p1", updatedAt = 0, createdAt = 0, translationId = translationId, address = Address(42, 3, 16), text = text)

    @Test
    fun anEsvPassageWithTextOfItsOwnIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { passage("esv", "For God so loved the world") }
    }

    @Test
    fun anEsvVerseTypedByHandIsOwnTextAndKeepsItsText() {
        val typed = Passage(
            id = "p1", updatedAt = 0, createdAt = 0, translationId = "esv", address = Address(42, 3, 16),
            text = "For God so loved the world", ownText = true,
        )
        assertEquals("For God so loved the world", typed.text)
    }

    @Test
    fun onlyAnEsvPassageCanBeOwnTextOfItsTranslation() {
        assertThrows(IllegalArgumentException::class.java) {
            Passage(
                id = "p1", updatedAt = 0, createdAt = 0, translationId = "ukr-turk", address = Address(42, 3, 16),
                text = "Бо так полюбив", ownText = true,
            )
        }
    }

    @Test
    fun anEsvPassageWithoutTextAndOtherPassagesWithTextAreAccepted() {
        assertEquals("", passage("esv", "").text)
        assertEquals("Бо так полюбив", passage("ukr-turk", "Бо так полюбив").text)
        assertEquals("Моє", passage(null, "Моє").text)
    }
}
