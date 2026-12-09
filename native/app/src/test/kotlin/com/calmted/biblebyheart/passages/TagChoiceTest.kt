package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.passages.TagChoice.Offered
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TagChoiceTest {
    private val gospel = Tag("g", 1L, name = "Gospel")
    private val love = Tag("l", 1L, name = "Love")
    private val archive = Tag("a", 1L, name = Tag.ARCHIVED_NAME)
    private val gone = Tag("x", 1L, deleted = true, name = "Gone")
    private val saved = listOf(gospel, archive, love, gone)

    @Test
    fun onlyTagsALivePassageCarriesAreOfferedAgain() {
        fun passage(id: String, tagIds: List<String>, deleted: Boolean = false) =
            Passage(id, 1L, deleted = deleted, createdAt = 1L, translationId = null, address = Address(42, 3, 16), text = "", tagIds = tagIds)
        val passages = listOf(passage("p1", listOf("l", "a")), passage("p2", emptyList()), passage("p3", listOf("g"), deleted = true))
        assertEquals(listOf(archive, love), TagChoice.carried(saved, passages))
        assertEquals(emptyList<Tag>(), TagChoice.carried(saved, emptyList()))
    }

    @Test
    fun everySavedTagButTheArchiveIsOfferedInItsOrderThePassagesOnesChosen() {
        assertEquals(
            listOf(Offered("g", "Gospel", chosen = false), Offered("l", "Love", chosen = true)),
            TagChoice(chosenIds = listOf("l")).offered(saved),
        )
    }

    @Test
    fun aTapPutsATagOnAndASecondTapTakesItOffWithoutMovingIt() {
        val on = TagChoice().switched("l")
        assertEquals(listOf("l"), on.chosenIds)
        assertEquals(listOf("Gospel", "Love"), on.offered(saved).map { it.name })
        assertEquals(TagChoice(), on.switched("l"))
    }

    @Test
    fun aTypedTagComesAfterTheSavedOnesChosenTrimmedAndCut() {
        val typed = TagChoice().typed("  Hope for the hard days ahead  ", saved)
        assertEquals(listOf("Hope for the hard da"), typed.newNames)
        assertEquals(Offered(null, "Hope for the hard da", chosen = true), typed.offered(saved).last())
    }

    @Test
    fun theCutNeverSplitsACharacterOfTwoUnits() {
        val typed = TagChoice().typed("Nineteen letters ok🙏 after", saved)
        assertEquals(listOf("Nineteen letters ok"), typed.newNames)
    }

    @Test
    fun aTypedNameOfASavedTagChoosesItInsteadOfMakingASecond() {
        val typed = TagChoice().typed("love", saved)
        assertEquals(TagChoice(chosenIds = listOf("l")), typed)
        assertSame(typed, typed.typed("LOVE", saved))
    }

    @Test
    fun aBlankNameTheArchiveOrANameTypedTwiceChangesNothing() {
        val choice = TagChoice(newNames = listOf("Hope"))
        assertSame(choice, choice.typed("   ", saved))
        assertSame(choice, choice.typed("archived", saved))
        assertSame(choice, choice.typed("hope", saved))
    }

    @Test
    fun aDeletedTagsNameMakesANewTag() {
        assertEquals(listOf("Gone"), TagChoice().typed("Gone", saved).newNames)
    }

    @Test
    fun aNewTagTakenOffIsGone() {
        assertEquals(TagChoice(), TagChoice(newNames = listOf("Hope")).dropped("Hope"))
    }

    @Test
    fun aChosenTagNoLongerSavedIsNotOffered() {
        assertEquals(listOf(false, false), TagChoice(chosenIds = listOf("x")).offered(saved).map { it.chosen })
    }

    @Test
    fun aPassageIsArchivedWhileItCarriesAnArchiveTagUnlessThePersonChoseOtherwise() {
        assertFalse(TagChoice(chosenIds = listOf("l")).archived(saved))
        assertTrue(TagChoice(chosenIds = listOf("l", "a")).archived(saved))
        assertFalse(TagChoice(chosenIds = listOf("l", "a"), archive = false).archived(saved))
        assertTrue(TagChoice(archive = true).archived(saved))
        // A tag named like the archive is known only once the saved tags are there.
        assertFalse(TagChoice(chosenIds = listOf("a")).archived(emptyList()))
    }

    @Test
    fun archivingAndTakingOutAgainComesBackToNoChange() {
        val kept = TagChoice(chosenIds = listOf("l"))
        val archived = kept.archivedAs(true, saved)
        assertEquals(true, archived.archive)
        assertTrue(archived.archived(saved))
        assertEquals(kept, archived.archivedAs(false, saved))

        val inArchive = TagChoice(chosenIds = listOf("l", "a"))
        assertEquals(false, inArchive.archivedAs(false, saved).archive)
        assertEquals(inArchive, inArchive.archivedAs(false, saved).archivedAs(true, saved))
        assertEquals(inArchive, inArchive.archivedAs(true, saved))
    }
}
