package com.calmted.biblebyheart.onboarding

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.suggestions.SuggestionOrder
import com.calmted.biblebyheart.suggestions.Suggestions
import com.calmted.biblebyheart.translations.ShippedTranslations
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PassagePickerTest {
    private val shipped: Suggestions by lazy {
        Suggestions.read(File("src/main/assets/${Suggestions.ASSET}").readText())
    }

    private val turkoniak = ShippedTranslations.of(ShippedTranslations.TURKONIAK) ?: error("no Турконяк")
    private val synodal = ShippedTranslations.of(ShippedTranslations.SYNODAL) ?: error("no Синодальний")
    private val esv = ShippedTranslations.of(TranslationText.ESV) ?: error("no ESV")

    private fun ids(picker: PassagePicker) = picker.shown.map { it.id }

    @Test
    fun itOpensWithTheMostPopularPassagesOfTheTranslationsLanguage() {
        val picker = PassagePicker(shipped, turkoniak)
        val popular = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, turkoniak.id).after(emptyList())
        assertEquals(popular.take(PassagePicker.BATCH), picker.shown)
        assertTrue(picker.chosen.isEmpty())
        assertTrue(picker.hasMore)
    }

    @Test
    fun aTapChoosesAndASecondTapLetsGo() {
        val picker = PassagePicker(shipped, turkoniak)
        val passage = picker.shown[2]
        assertTrue(picker.toggle(passage))
        assertEquals(listOf(passage), picker.chosen)
        assertFalse(picker.toggle(passage))
        assertTrue(picker.chosen.isEmpty())
    }

    @Test
    fun choosingNeverMovesThePassagesInSight() {
        val picker = PassagePicker(shipped, turkoniak)
        val before = ids(picker)
        picker.toggle(picker.shown[5])
        picker.toggle(picker.shown[1])
        assertEquals(before, ids(picker))
    }

    @Test
    fun morePassagesFollowTheChoicesMade() {
        val untouched = PassagePicker(shipped, turkoniak)
        val chooser = PassagePicker(shipped, turkoniak)
        val choice = chooser.shown.last()
        chooser.toggle(choice)
        val expected = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, turkoniak.id).after(listOf(choice))
            .filter { it !in untouched.shown }.take(PassagePicker.BATCH)
        val added = chooser.showMore()
        assertEquals(expected, added)
        assertNotEquals(untouched.showMore(), added)
        assertEquals(2 * PassagePicker.BATCH, chooser.shown.size)
        assertEquals(chooser.shown.size, chooser.shown.distinctBy { it.id }.size)
    }

    @Test
    fun showingMoreRunsOutWhenEveryPassageIsInSight() {
        val picker = PassagePicker(shipped, turkoniak)
        while (picker.hasMore) assertTrue(picker.showMore().isNotEmpty())
        assertTrue(picker.showMore().isEmpty())
        assertEquals(SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, turkoniak.id).after(emptyList()).size, picker.shown.size)
    }

    @Test
    fun aPassageNotInSightCannotBeChosen() {
        val picker = PassagePicker(shipped, turkoniak)
        val hidden = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, turkoniak.id).after(emptyList()).last()
        assertFalse(picker.toggle(hidden))
        assertTrue(picker.chosen.isEmpty())
    }

    @Test
    fun anotherTranslationKeepsTheChoicesOnTopAndFollowsItsOwnLanguage() {
        val picker = PassagePicker(shipped, turkoniak)
        picker.showMore()
        val first = picker.shown[9]
        val second = picker.shown[3]
        picker.toggle(first)
        picker.toggle(second)
        picker.switchTo(esv)
        assertEquals(esv, picker.translation)
        assertEquals(listOf(first.id, second.id), picker.chosen.map { it.id })
        assertEquals(listOf(first.id, second.id), ids(picker).take(2))
        val next = SuggestionOrder(shipped, BookNameLanguage.ENGLISH, esv.id).after(picker.chosen)
        assertEquals(next.take(2 * PassagePicker.BATCH - 2), picker.shown.drop(2))
    }

    @Test
    fun aChoiceTheNextTranslationLacksIsLetGo() {
        val synodalPicker = PassagePicker(shipped, synodal, shownIds = listOf("lamentations-3-22-23"), chosenIds = listOf("lamentations-3-22-23"))
        assertEquals(listOf("lamentations-3-22-23"), synodalPicker.chosen.map { it.id })
        synodalPicker.switchTo(turkoniak)
        assertTrue(synodalPicker.chosen.isEmpty())
        assertFalse(ids(synodalPicker).contains("lamentations-3-22-23"))
    }

    @Test
    fun aPickerBuiltAgainIsAsItWasLeft() {
        val picker = PassagePicker(shipped, turkoniak)
        picker.showMore()
        picker.toggle(picker.shown[12])
        picker.toggle(picker.shown[0])
        val again = PassagePicker(shipped, turkoniak, ids(picker), picker.chosen.map { it.id })
        assertEquals(picker.shown, again.shown)
        assertEquals(picker.chosen, again.chosen)
    }

    @Test
    fun aPickerBuiltAgainDropsWhatItCannotOfferAndChoicesOutOfSight() {
        val inSight = PassagePicker(shipped, turkoniak).shown.map { it.id }
        val outOfSight = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, turkoniak.id).after(emptyList()).last().id
        val again = PassagePicker(shipped, turkoniak, inSight + "gone", listOf("gone", outOfSight, inSight[1]))
        assertEquals(inSight, ids(again))
        assertEquals(listOf(inSight[1]), again.chosen.map { it.id })
    }
}
