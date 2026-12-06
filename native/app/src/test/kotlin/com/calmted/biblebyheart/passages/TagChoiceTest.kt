package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.passages.TagChoice.Offered
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class TagChoiceTest {
    private val gospel = Tag("g", 1L, name = "Gospel")
    private val love = Tag("l", 1L, name = "Love")
    private val archive = Tag("a", 1L, name = Tag.ARCHIVED_NAME)
    private val gone = Tag("x", 1L, deleted = true, name = "Gone")
    private val saved = listOf(gospel, archive, love, gone)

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
}
