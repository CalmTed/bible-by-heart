package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.translations.ShippedTranslations
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class BankOrderTest {
    private val phoneLocale = Locale.getDefault()
    private val words = listOf("На", "їжа", "зелених", "Ісус", "Він", "єдиний")

    @After
    fun restoreLocale() = Locale.setDefault(phoneLocale)

    private fun sortedIn(translationId: String?): List<String> =
        BankOrder.sorted(words, GeneratorFixtures.passage("p", Address(19, 23, 1), translationId)) { it }

    @Test
    fun aUkrainianPassagesBankIsInTheUkrainianAlphabetOnAnEnglishPhone() {
        Locale.setDefault(Locale.US)
        assertEquals(listOf("Він", "єдиний", "зелених", "Ісус", "їжа", "На"), sortedIn(ShippedTranslations.TURKONIAK))
    }

    @Test
    fun ownTextFollowsThePhonesLanguage() {
        Locale.setDefault(Locale.forLanguageTag("uk"))
        assertEquals(listOf("Він", "єдиний", "зелених", "Ісус", "їжа", "На"), sortedIn(null))
        Locale.setDefault(Locale.US)
        assertEquals(listOf("Ісус", "Він", "На", "зелених", "єдиний", "їжа"), sortedIn(null))
    }
}
