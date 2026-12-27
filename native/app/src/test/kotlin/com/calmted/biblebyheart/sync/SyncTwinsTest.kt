package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.json.JsonString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncTwinsTest {
    private fun changed(name: String): Map<SyncKey, SyncRecord> =
        SyncCases.twins.first { it.name == name }.changed.associateBy { it.key }

    private fun passages(key: String) = SyncKey(SyncPart.PASSAGES, key)

    @Test
    fun twoPassagesOfOneTextBecomeTheOneTheAccountHad() {
        val changed = changed("both added John 3:16 with the same text: one passage, the tags of both, the higher level")
        val kept = SyncForm.passage(changed.getValue(passages("p-john")), null)
        assertEquals(listOf("t-church", "t-home"), kept.tagIds)
        assertEquals(PassageLevel.FOUR, kept.level)
        assertEquals(40L, kept.createdAt)
        assertEquals(mapOf(PassageLevel.TWO to 90L, PassageLevel.FOUR to 110L), kept.levelReachedAt)
        assertEquals("p-john", changed.getValue(passages("p-again")).into)
        assertEquals("For God so loved the world", SyncForm.passage(changed.getValue(passages("p-again")), null).text)
        assertTrue(changed.values.all { it.updatedAt == 500L })
    }

    @Test
    fun ofTwoTheAccountHasTheSmallerIdStays() {
        assertEquals("p-again", changed("of two the account has, the smaller id stays").getValue(passages("p-john")).into)
    }

    @Test
    fun tagsOfOneNameBecomeOneAndEveryReferenceFollows() {
        val changed = changed("both made the tag Church: one tag, the passages and the swipe tag point to it")
        assertEquals("t-b", changed.getValue(SyncKey(SyncPart.TAGS, "t-a")).into)
        assertFalse(SyncKey(SyncPart.TAGS, "t-b") in changed)
        assertEquals(listOf("t-b"), changed.getValue(SyncKey(SyncPart.TRAIN_MODES, "m-1")).ids("includeTagIds"))
        assertFalse(passages("p-john") in changed)
    }

    @Test
    fun theBuiltInTagIsOneInBothLanguages() {
        assertEquals("t-uk", changed("the built-in tag in two languages is one tag").getValue(SyncKey(SyncPart.TAGS, "t-en")).into)
    }

    @Test
    fun theAccountsBuiltInModeStaysAndTheChosenModeFollows() {
        val changed = changed("a new phone's built-in mode never overrides the account's, and the chosen mode follows")
        assertEquals("m-account", changed.getValue(SyncKey(SyncPart.TRAIN_MODES, "m-phone")).into)
        assertEquals(JsonString("m-account"), changed.getValue(SyncKey(SyncPart.SETTINGS, "active-train-mode-id")).json["value"])
        assertFalse(SyncKey(SyncPart.TRAIN_MODES, "m-own") in changed)
    }

    @Test
    fun aLoopOfJoinsIsUndone() {
        val changed = changed("a loop of joins: the smaller id comes back whole")
        val back = changed.getValue(passages("p-again"))
        assertFalse(back.gone)
        assertEquals("For God so loved the world", SyncForm.passage(back, null).text)
        assertFalse(passages("p-john") in changed)
    }

    @Test
    fun anArchivedPassageIsNoTwinOfTheSameOneAddedAgain() {
        assertTrue(changed("an archived passage and the same one added again are no twins").isEmpty())
    }

    @Test
    fun deletedPassagesAndOtherTextsAreNoTwins() {
        assertTrue(changed("deleted passages and other texts are no twins").isEmpty())
    }

    @Test
    fun testsCountWhereTheirPassageWent() {
        val records = listOf(
            SyncCases.john.with(SyncRecord.GONE, com.calmted.biblebyheart.json.JsonObject(mapOf("at" to com.calmted.biblebyheart.json.JsonInteger(1), "into" to JsonString("p-b")))),
            SyncCases.john.with("id", JsonString("p-b")).with(SyncRecord.GONE, com.calmted.biblebyheart.json.JsonObject(mapOf("at" to com.calmted.biblebyheart.json.JsonInteger(1), "into" to JsonString("p-c")))),
        ).associateBy { it.key }
        assertEquals("p-c", SyncTwins.home(passages("p-john"), records))
        assertEquals("p-x", SyncTwins.home(passages("p-x"), records))
    }
}
