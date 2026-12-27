package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.translations.OwnText
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedPassageEditTest {
    private val john316 = Address(42, 3, 16)
    private val verse = "For God so loved the world"
    private val saved = Passage(
        id = "p",
        updatedAt = 5L,
        createdAt = 1L,
        translationId = "kjv",
        address = john316,
        text = verse,
        tagIds = listOf("a", "b"),
        level = PassageLevel.THREE,
        maxLevel = PassageLevel.FOUR,
        levelUpAvailable = true,
        repeatEveryDays = 7,
    )

    @Test
    fun aSavedPassageOpensAsItIsUnchanged() {
        val edit = SavedPassageEdit.of(saved)
        assertEquals("kjv", edit.translationId)
        assertEquals(john316, edit.address)
        assertEquals(verse, edit.edited.text)
        assertEquals(listOf("a", "b"), edit.tags.chosenIds)
        assertFalse(edit.differsFrom(saved))
    }

    @Test
    fun theTranslationsTextComingIsNoChange() {
        val edit = SavedPassageEdit.of(saved).let { it.copy(edited = it.edited.arrived(verse)) }
        assertNull(edit.edited.own)
        assertFalse(edit.differsFrom(saved))
    }

    @Test
    fun aSavedHandChangeStaysWhenTheTranslationsTextComes() {
        val own = saved.copy(text = "$verse, that he gave")
        val edit = SavedPassageEdit.of(own).let { it.copy(edited = it.edited.arrived(verse)) }
        assertEquals("$verse, that he gave", edit.edited.text)
        assertTrue(edit.edited.canPutBack)
        assertFalse(edit.differsFrom(own))
    }

    @Test
    fun theTextTheAddressTheTranslationAndTheTagsAreEachAChange() {
        val edit = SavedPassageEdit.of(saved)
        assertTrue(edit.copy(edited = edit.edited.open().typed("For God")).differsFrom(saved))
        assertTrue(edit.copy(address = Address(42, 3, 17)).differsFrom(saved))
        assertTrue(edit.copy(translationId = "ubio").differsFrom(saved))
        assertTrue(edit.copy(tags = edit.tags.switched("b")).differsFrom(saved))
        assertTrue(edit.copy(tags = edit.tags.copy(newNames = listOf("Hope"))).differsFrom(saved))
        assertTrue(edit.copy(level = PassageLevel.ONE).differsFrom(saved))
        assertTrue(edit.copy(tags = edit.tags.copy(archive = true)).differsFrom(saved))
    }

    @Test
    fun aSavedPassageOpensAtItsLevel() {
        assertEquals(PassageLevel.THREE, SavedPassageEdit.of(saved).level)
    }

    @Test
    fun onlyTheLevelsTheHistoryEarnedArePickable() {
        assertEquals(
            listOf(PassageLevel.ONE, PassageLevel.TWO, PassageLevel.THREE, PassageLevel.FOUR),
            SavedPassageEdit.pickable(saved),
        )
        assertEquals(listOf(PassageLevel.ONE), SavedPassageEdit.pickable(saved.copy(maxLevel = PassageLevel.ONE)))
    }

    @Test
    fun theEarnedLevelIsReadyOnlyWhileItIsNotTaken() {
        assertEquals(PassageLevel.FOUR, SavedPassageEdit.ready(saved, PassageLevel.THREE))
        assertEquals(PassageLevel.FOUR, SavedPassageEdit.ready(saved, PassageLevel.ONE))
        assertNull(SavedPassageEdit.ready(saved, PassageLevel.FOUR))
        assertNull(SavedPassageEdit.ready(saved.copy(levelUpAvailable = false), PassageLevel.THREE))
    }

    @Test
    fun takingTheReadyLevelSavesItAndOffersItNoMore() {
        val changed = SavedPassageEdit.changed(saved, saved, "kjv", john316, verse, saved.tagIds, PassageLevel.FOUR, null)
        assertEquals(PassageLevel.FOUR, changed.level)
        assertEquals(PassageLevel.FOUR, changed.maxLevel)
        assertFalse(changed.levelUpAvailable)
    }

    @Test
    fun pickingALowerLevelPassesTheReadyOneBy() {
        val changed = SavedPassageEdit.changed(saved, saved, "kjv", john316, verse, saved.tagIds, PassageLevel.TWO, null)
        assertEquals(PassageLevel.TWO, changed.level)
        assertFalse(changed.levelUpAvailable)
    }

    @Test
    fun keepingTheLevelKeepsTheReadyOneOffered() {
        val changed = SavedPassageEdit.changed(saved, saved, "kjv", john316, verse, listOf("c"), PassageLevel.THREE, null)
        assertTrue(changed.levelUpAvailable)
        assertTrue(SavedPassageEdit.changed(saved, saved, "kjv", john316, verse, listOf("c"), null, null).levelUpAvailable)
    }

    @Test
    fun aLevelAloneChangesNothingElse() {
        val leveled = SavedPassageEdit.leveled(saved, PassageLevel.TWO)
        assertEquals(saved.copy(level = PassageLevel.TWO, levelUpAvailable = false), leveled)
    }

    @Test
    fun aLevelAloneKeepsTheReadyOneOfferedWhileTheLevelStays() {
        assertTrue(SavedPassageEdit.leveled(saved, PassageLevel.THREE).levelUpAvailable)
        assertFalse(SavedPassageEdit.leveled(saved, PassageLevel.FOUR).levelUpAvailable)
        assertEquals(PassageLevel.THREE, SavedPassageEdit.leveled(saved, PassageLevel.FIVE).level)
    }

    @Test
    fun aLevelNotEarnedIsNotSaved() {
        val changed = SavedPassageEdit.changed(saved, saved, "kjv", john316, verse, saved.tagIds, PassageLevel.FIVE, null)
        assertEquals(PassageLevel.THREE, changed.level)
        assertTrue(changed.levelUpAvailable)
    }

    @Test
    fun tagsInAnotherOrderAreNoChange() {
        val edit = SavedPassageEdit.of(saved)
        assertFalse(edit.copy(tags = edit.tags.switched("a").switched("a")).differsFrom(saved))
    }

    @Test
    fun ownTextOpensAsOwnTextAndIsSavedWithNoTranslation() {
        val own = saved.copy(translationId = null)
        val edit = SavedPassageEdit.of(own)
        assertEquals(OwnText.ID, edit.translationId)
        assertFalse(edit.differsFrom(own))
        assertNull(SavedPassageEdit.changed(own, own, OwnText.ID, john316, "Mine", emptyList(), null, null).translationId)
    }

    @Test
    fun anEsvPassageKeepsNoTextSoItsFetchedTextIsNoChange() {
        val esv = saved.copy(translationId = TranslationText.ESV, text = "")
        val edit = SavedPassageEdit.of(esv)
        assertNull(edit.edited.text)
        assertFalse(edit.copy(edited = edit.edited.arrived(verse)).differsFrom(esv))
        assertEquals("", SavedPassageEdit.changed(esv, esv, TranslationText.ESV, john316, verse, emptyList(), null, null).text)
    }

    @Test
    fun aChangeKeepsTheLevelsAndTheRepeating() {
        val changed = SavedPassageEdit.changed(saved, saved, "ubio", Address(42, 3, 17), "Бо так Бог", listOf("c"), PassageLevel.THREE, null)
        assertEquals(
            saved.copy(translationId = "ubio", address = Address(42, 3, 17), text = "Бо так Бог", tagIds = listOf("c")),
            changed,
        )
        assertEquals(PassageLevel.THREE, changed.level)
        assertEquals(7, changed.repeatEveryDays)
    }

    @Test
    fun aPassageOpensWithItsRepeatAndARepeatWithItsReminderOffOpensAsNotRepeated() {
        assertEquals(7, SavedPassageEdit.of(saved.copy(repeatReminderOn = true)).repeatEveryDays)
        assertNull(SavedPassageEdit.of(saved).repeatEveryDays)
    }

    @Test
    fun theRepeatIsAChangeAndIsSavedTurnedOnOrOff() {
        val repeated = saved.copy(repeatReminderOn = true)
        val edit = SavedPassageEdit.of(repeated)
        assertTrue(edit.copy(repeatEveryDays = 8).differsFrom(repeated))
        assertTrue(edit.copy(repeatEveryDays = null).differsFrom(repeated))
        val more = SavedPassageEdit.changed(repeated, repeated, "kjv", john316, verse, saved.tagIds, null, 8)
        assertEquals(8, more.repeatEveryDays)
        assertTrue(more.repeatReminderOn)
        val off = SavedPassageEdit.changed(repeated, repeated, "kjv", john316, verse, saved.tagIds, null, null)
        assertNull(off.repeatEveryDays)
        assertFalse(off.repeatReminderOn)
    }

    @Test
    fun anEditorOpenedBeforeASyncKeepsWhatTheSyncBroughtAndSavesOnlyItsOwnChange() {
        val synced = saved.copy(updatedAt = 9L, text = "For God so loved", tagIds = listOf("a", "b", "s"), level = PassageLevel.FOUR, repeatEveryDays = 30, repeatReminderOn = true)
        val changed = SavedPassageEdit.changed(synced, saved, "kjv", john316, verse, listOf("b", "c"), PassageLevel.THREE, null)

        assertEquals("For God so loved", changed.text)
        assertEquals(PassageLevel.FOUR, changed.level)
        assertEquals(30, changed.repeatEveryDays)
        assertEquals(listOf("b", "s", "c"), changed.tagIds)
    }

    @Test
    fun whatTheEditorChangedWinsOverWhatASyncBrought() {
        val synced = saved.copy(updatedAt = 9L, text = "For God so loved", repeatEveryDays = 30, repeatReminderOn = true)
        val changed = SavedPassageEdit.changed(synced, saved, "kjv", john316, "For God so loved the world, that", saved.tagIds, PassageLevel.TWO, 14)

        assertEquals("For God so loved the world, that", changed.text)
        assertEquals(PassageLevel.TWO, changed.level)
        assertEquals(14, changed.repeatEveryDays)
    }
}
