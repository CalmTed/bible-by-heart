package com.calmted.biblebyheart.onboarding

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingStartTest {
    private val john316 = Address(42, 3, 16)
    private val psalm23 = Address(18, 23, 1, 23, 6)
    private val romans828 = Address(44, 8, 28)

    private var ids = 0
    private fun newId() = "id${++ids}"

    private fun passages(translationId: String?, chosen: List<ChosenPassage>, saved: List<Passage> = emptyList()) =
        OnboardingStart.passages(translationId, chosen, saved, now = 77L, newId = ::newId)

    @Test
    fun chosenPassagesBecomeNewPassagesWithTheirTextInTheOrderChosen() {
        val made = passages(
            ShippedTranslations.KJV,
            listOf(ChosenPassage(psalm23, "The LORD is my shepherd"), ChosenPassage(john316, "For God so loved")),
        )
        assertEquals(
            listOf(
                Passage("id1", 77L, createdAt = 76L, translationId = ShippedTranslations.KJV, address = psalm23, text = "The LORD is my shepherd"),
                Passage("id2", 77L, createdAt = 77L, translationId = ShippedTranslations.KJV, address = john316, text = "For God so loved"),
            ),
            made,
        )
        assertEquals(listOf(PassageLevel.ONE, PassageLevel.ONE), made.map { it.level })
    }

    @Test
    fun passagesChosenTogetherAreCreatedInTheOrderChosenTheLastAtNow() {
        val saved = passages(ShippedTranslations.KJV, listOf(ChosenPassage(john316, "For God so loved")))
        val made = passages(
            ShippedTranslations.KJV,
            listOf(ChosenPassage(romans828, "And we know"), ChosenPassage(john316, "For God so loved"), ChosenPassage(psalm23, "The LORD")),
            saved,
        )
        assertEquals(listOf(romans828, psalm23), made.map { it.address })
        assertEquals(listOf(76L, 77L), made.map { it.createdAt })
    }

    @Test
    fun ownTextIsSavedWithNoTranslationAndItsTextEvenWhereThatAddressIsSavedAlready() {
        val saved = passages(ShippedTranslations.KJV, listOf(ChosenPassage(john316, "For God so loved")))
        val made = passages(null, listOf(ChosenPassage(john316, "God loved the world")), saved)
        assertEquals(listOf(null), made.map { it.translationId })
        assertEquals(listOf("God loved the world"), made.map { it.text })
        val again = passages(null, listOf(ChosenPassage(john316, "God so loved the world")), saved + made)
        assertEquals(listOf("God so loved the world"), again.map { it.text })
    }

    @Test
    fun anEsvPassageKeepsNoTextOfItsOwnEvenWhenThePickerHadIt() {
        val made = passages(TranslationText.ESV, listOf(ChosenPassage(john316, "For God so loved"), ChosenPassage(romans828, null)))
        assertEquals(listOf("", ""), made.map { it.text })
        assertEquals(listOf(john316, romans828), made.map { it.address })
    }

    @Test
    fun aPassageAlreadySavedInTheSameTranslationAndAddressIsNotAddedAgain() {
        val saved = passages(ShippedTranslations.KJV, listOf(ChosenPassage(john316, "For God so loved")))
        val again = passages(
            ShippedTranslations.KJV,
            listOf(ChosenPassage(john316, "For God so loved"), ChosenPassage(romans828, "And we know")),
            saved,
        )
        assertEquals(listOf(romans828), again.map { it.address })
    }

    @Test
    fun theSameAddressInAnotherTranslationIsADifferentPassage() {
        val saved = passages(ShippedTranslations.KJV, listOf(ChosenPassage(john316, "For God so loved")))
        val made = passages(ShippedTranslations.TURKONIAK, listOf(ChosenPassage(john316, "Бо так полюбив Бог світ")), saved)
        assertEquals(listOf(ShippedTranslations.TURKONIAK), made.map { it.translationId })
    }

    @Test
    fun aPassageChosenTwiceIsAddedOnce() {
        val made = passages(ShippedTranslations.KJV, listOf(ChosenPassage(john316, "a"), ChosenPassage(john316, "a")))
        assertEquals(1, made.size)
    }

    @Test
    fun everyChosenPassageCarriesTheGivenTags() {
        val made = OnboardingStart.passages(
            ShippedTranslations.KJV, listOf(ChosenPassage(john316, "For God so loved")), emptyList(), now = 77L,
            tagIds = listOf("t1", "t2"), newId = ::newId,
        )
        assertEquals(listOf("t1", "t2"), made.single().tagIds)
    }
}
