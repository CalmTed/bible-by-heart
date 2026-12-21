package com.calmted.biblebyheart.sync

import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.json.JsonString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncJoinTest {
    private fun joined(name: String) = SyncCases.joins.first { it.name == name }.joined

    private fun passage(name: String) = SyncForm.passage(joined(name), null)

    @Test
    fun bothTrainedTheLaterLevelStays() {
        assertEquals(PassageLevel.FOUR, passage("both trained: the later level stays").level)
    }

    @Test
    fun aMendedTextAndARaisedLevelBothStay() {
        val joined = passage("one mended the text, the other raised the level: both stay")
        assertEquals("For God so loved the world,", joined.text)
        assertEquals(PassageLevel.THREE, joined.level)
        assertEquals(300L, joined.updatedAt)
    }

    @Test
    fun bothChangedTheTextTheLaterOneStays() {
        assertEquals("theirs", passage("both changed the text: the later one").text)
    }

    @Test
    fun aDeletionWinsOverATrainingAndTheTextLeaves() {
        val joined = joined("one deleted it, the other trained it: deleted, without its text")
        assertTrue(joined.gone)
        assertEquals(PassageLevel.THREE, SyncForm.passage(joined, null).level)
        assertNull((joined.json["words"] as? com.calmted.biblebyheart.json.JsonObject)?.get("text"))
    }

    @Test
    fun aLaterDeletionKeepsWhereATwinWent() {
        assertEquals("p-again", joined("deleted on one, joined into its twin on the other: where it went stays").into)
    }

    @Test
    fun aTagPutOnByEachSideStaysAndOneTakenOffGoes() {
        assertEquals(listOf("t-home", "t-family"), passage("a tag put on by each side: both tags").tagIds)
    }

    @Test
    fun onTheSameTimeTheAccountsWins() {
        assertEquals("theirs", passage("the same time on both: the account's").text)
    }

    @Test
    fun aMemberANewerAppAddedIsKeptAndJoined() {
        val joined = joined("a member a newer app added stays")
        assertEquals(JsonString("new"), joined.json["note"])
        assertEquals("mine", SyncForm.passage(joined, null).text)
    }

    @Test
    fun withNoCopyTheStartDecides() {
        assertEquals(JsonString("light"), joined("a setting at the first sync: the account's").json["value"])
        assertEquals(JsonString("dark"), joined("a setting after a restored backup: the phone's").json["value"])
        assertEquals(JsonString("dark"), joined("a setting with no copy otherwise: the later").json["value"])
        assertEquals("mine", passage("a passage at the first sync: the later").text)
    }

    @Test
    fun whatOnlyTheAccountChangedIsTakenWithItsTime() {
        val theirs = SyncCases.john.with("tagIds", com.calmted.biblebyheart.json.JsonArray(emptyList())).withUpdatedAt(400)
        assertEquals(theirs, SyncJoin.join(SyncCases.john, SyncCases.john.withUpdatedAt(300), theirs, SyncStart.AGAIN))
    }
}
