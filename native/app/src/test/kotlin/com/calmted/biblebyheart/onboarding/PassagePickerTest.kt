package com.calmted.biblebyheart.onboarding

import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.suggestions.SuggestedPassage
import com.calmted.biblebyheart.suggestions.SuggestionOrder
import com.calmted.biblebyheart.suggestions.SuggestionTheme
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

    private fun sharesVerses(passage: SuggestedPassage, other: SuggestedPassage): Boolean {
        val address = passage.addressIn(turkoniak.id) ?: return false
        val otherAddress = other.addressIn(turkoniak.id) ?: return false
        return address.sharesVerseWith(otherAddress)
    }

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
        val kept = chooser.shown.size
        val expected = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, turkoniak.id).after(listOf(choice))
            .filter { it !in untouched.shown && !sharesVerses(it, choice) }.take(PassagePicker.BATCH)
        val added = chooser.showMore()
        assertEquals(expected, added)
        assertNotEquals(untouched.showMore(), added)
        assertEquals(kept + added.size, chooser.shown.size)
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
    fun aPassageOutOfTheRecommendationsIsChosenWithoutMovingThem() {
        val picker = PassagePicker(shipped, turkoniak)
        val before = ids(picker)
        val elsewhere = picker.inBibleOrder.first { it !in picker.shown }
        assertTrue(picker.toggle(elsewhere))
        assertEquals(listOf(elsewhere), picker.chosen)
        assertEquals(before, ids(picker))
        assertFalse(picker.toggle(elsewhere))
    }

    @Test
    fun aPassageTheTranslationLacksCannotBeChosen() {
        val picker = PassagePicker(shipped, turkoniak)
        val lacking = PassagePicker(shipped, synodal).inBibleOrder.first { it.id == "lamentations-3-22-23" }
        assertFalse(picker.toggle(lacking))
        assertTrue(picker.chosen.isEmpty())
    }

    @Test
    fun aPassageChosenElsewhereNeverComesIntoTheRecommendations() {
        val picker = PassagePicker(shipped, turkoniak)
        val elsewhere = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, turkoniak.id).after(emptyList()).last()
        picker.toggle(elsewhere)
        while (picker.hasMore) assertTrue(picker.showMore().isNotEmpty())
        assertFalse(elsewhere in picker.shown)
        assertEquals(picker.inBibleOrder.size - 1, picker.shown.size)
    }

    @Test
    fun topicsHoldEveryPassageOnceInTheTopicsOrderMostLearnedFirst() {
        val picker = PassagePicker(shipped, turkoniak)
        val popular = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, turkoniak.id).after(emptyList())
        val themes = picker.topics.map { it.theme }
        assertEquals(SuggestionTheme.entries.filter { it in themes }, themes)
        picker.topics.forEach { topic ->
            assertTrue(topic.passages.isNotEmpty())
            assertTrue(topic.passages.all { it.theme == topic.theme })
            assertEquals(popular.filter { it.theme == topic.theme }, topic.passages)
        }
        assertEquals(popular.toSet(), picker.topics.flatMap { it.passages }.toSet())
        assertEquals(popular.size, picker.topics.sumOf { it.passages.size })
    }

    @Test
    fun topicsDoNotChangeWithTheChoices() {
        val picker = PassagePicker(shipped, turkoniak)
        val before = picker.topics
        picker.toggle(picker.shown[3])
        picker.showMore()
        assertEquals(before, picker.topics)
    }

    @Test
    fun bibleOrderFollowsTheAddressesInTheTranslation() {
        val picker = PassagePicker(shipped, synodal)
        val addresses = picker.inBibleOrder.map { it.addressIn(synodal.id) ?: error("no address") }
        assertEquals(addresses.sorted(), addresses)
        assertEquals(SuggestionOrder(shipped, synodal.language, synodal.id).after(emptyList()).size, addresses.size)
    }

    @Test
    fun anotherTranslationLaysOutTopicsAndBibleOrderAgain() {
        val picker = PassagePicker(shipped, synodal)
        picker.switchTo(turkoniak)
        assertEquals(PassagePicker(shipped, turkoniak).inBibleOrder, picker.inBibleOrder)
        assertEquals(PassagePicker(shipped, turkoniak).topics, picker.topics)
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
    fun aTopicShowsItsMostLearnedPassagesUntilItIsOpened() {
        val picker = PassagePicker(shipped, turkoniak)
        val topic = picker.topics.first { it.passages.size > PassagePicker.TOPIC_PASSAGES }
        assertEquals(topic.passages.take(PassagePicker.TOPIC_PASSAGES), picker.inSight(topic))
        assertTrue(picker.canOpen(topic))
        assertEquals(topic.passages.drop(PassagePicker.TOPIC_PASSAGES), picker.open(topic))
        assertEquals(topic.passages, picker.inSight(topic))
        assertFalse(picker.canOpen(topic))
        assertTrue(picker.open(topic).isEmpty())
        val other = picker.topics.first { it != topic && it.passages.size > PassagePicker.TOPIC_PASSAGES }
        assertEquals(other.passages.take(PassagePicker.TOPIC_PASSAGES), picker.inSight(other))
    }

    @Test
    fun aTopicOfFewPassagesHasNothingToOpen() {
        val picker = PassagePicker(shipped, turkoniak)
        val topic = picker.topics.first()
        val small = topic.copy(passages = topic.passages.take(PassagePicker.TOPIC_PASSAGES))
        assertFalse(picker.canOpen(small))
        assertTrue(picker.open(small).isEmpty())
        assertFalse(small.theme in picker.opened)
    }

    @Test
    fun anOpenedTopicStaysOpenInAnotherTranslationAndWhenBuiltAgain() {
        val picker = PassagePicker(shipped, turkoniak)
        val theme = picker.topics.first { it.passages.size > PassagePicker.TOPIC_PASSAGES }.theme
        picker.open(picker.topics.first { it.theme == theme })
        picker.switchTo(esv)
        val inEsv = picker.topics.first { it.theme == theme }
        assertEquals(inEsv.passages, picker.inSight(inEsv))
        val again = PassagePicker(shipped, esv, openedCodes = picker.opened.map { it.code } + "gone")
        assertEquals(setOf(theme), again.opened)
        assertEquals(inEsv.passages, again.inSight(again.topics.first { it.theme == theme }))
    }

    @Test
    fun aPickerBuiltAgainDropsWhatItCannotOfferAndKeepsChoicesOutOfSight() {
        val inSight = PassagePicker(shipped, turkoniak).shown.map { it.id }
        val outOfSight = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, turkoniak.id).after(emptyList()).last().id
        val again = PassagePicker(shipped, turkoniak, inSight + "gone", listOf("gone", outOfSight, inSight[1]))
        assertEquals(inSight, ids(again))
        assertEquals(listOf(outOfSight, inSight[1]), again.chosen.map { it.id })
    }

    /** A popular passage both Турконяк and the ESV have, and where it is saved in [translationId]. */
    private fun savedIn(translationId: String): Pair<SuggestedPassage, PassagePicker.Held> {
        val passage = PassagePicker(shipped, turkoniak).shown.first { it.addressIn(esv.id) != null }
        val address = passage.addressIn(translationId) ?: error("no address")
        return passage to PassagePicker.Held(translationId, address)
    }

    @Test
    fun aPassageSavedInTheTranslationIsLeftOutOfEveryViewAndCannotBeChosen() {
        val (passage, held) = savedIn(turkoniak.id)
        val picker = PassagePicker(shipped, turkoniak, chosenIds = listOf(passage.id), held = listOf(held))
        assertFalse(passage in picker.shown)
        assertFalse(passage in picker.inBibleOrder)
        assertFalse(picker.topics.any { passage in it.passages })
        assertTrue(picker.chosen.isEmpty())
        assertFalse(picker.toggle(passage))
    }

    @Test
    fun aPassageSavedInAnotherTranslationIsOfferedAndTheRecommendationsFollowIt() {
        val (passage, held) = savedIn(esv.id)
        val picker = PassagePicker(shipped, turkoniak, held = listOf(held))
        assertTrue(passage in picker.inBibleOrder)
        val following = SuggestionOrder(shipped, BookNameLanguage.UKRAINIAN, turkoniak.id).after(listOf(passage))
        assertEquals(following.take(PassagePicker.BATCH), picker.shown)
        assertNotEquals(PassagePicker(shipped, turkoniak).shown, picker.shown)
        while (picker.hasMore) assertTrue(picker.showMore().isNotEmpty())
        assertFalse(passage in picker.shown)
    }

    @Test
    fun switchingToTheTranslationAPassageIsSavedInLeavesItOut() {
        val (passage, held) = savedIn(turkoniak.id)
        val picker = PassagePicker(shipped, esv, held = listOf(held))
        assertTrue(passage in picker.inBibleOrder)
        picker.switchTo(turkoniak)
        assertFalse(passage in picker.inBibleOrder)
        assertFalse(passage in picker.shown)
    }

    @Test
    fun ownTextNeitherLeavesOutNorLiftsAnything() {
        val (passage, held) = savedIn(turkoniak.id)
        val picker = PassagePicker(shipped, turkoniak, held = listOf(held.copy(translationId = null)))
        assertTrue(passage in picker.inBibleOrder)
        assertEquals(PassagePicker(shipped, turkoniak).shown, picker.shown)
    }

    @Test
    fun aChosenPassageTakesOutTheSuggestionsSharingItsVersesUntilItIsUnchosen() {
        val picker = PassagePicker(shipped, turkoniak)
        val range = picker.inBibleOrder.single { it.id == "psalm-139" }
        val verse = picker.inBibleOrder.single { it.id == "psalm-139-14" }
        assertTrue(picker.toggle(range))
        assertFalse(verse in picker.inBibleOrder)
        assertFalse(verse in picker.topics.flatMap { it.passages })
        assertFalse(verse in picker.shown)
        assertFalse(picker.toggle(verse))
        assertFalse(picker.toggle(range))
        assertTrue(verse in picker.inBibleOrder)
    }

    @Test
    fun aSavedPassageTakesOutTheSuggestionsSharingItsVerses() {
        val range = shipped.passages.single { it.id == "psalm-139" }
        val verse = shipped.passages.single { it.id == "psalm-139-14" }
        val held = PassagePicker.Held(turkoniak.id, requireNotNull(range.addressIn(turkoniak.id)))
        val picker = PassagePicker(shipped, turkoniak, held = listOf(held))
        assertFalse(verse in picker.inBibleOrder)
        assertFalse(verse in picker.topics.flatMap { it.passages })
        assertFalse(verse in picker.shown)
    }
}
