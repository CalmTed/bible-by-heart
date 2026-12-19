package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Tag
import com.calmted.biblebyheart.translations.TranslationText
import org.junit.Assert.assertEquals
import org.junit.Test

class PassageJoinTest {
    private fun listed(id: String, address: Address, archived: Boolean = false, translationId: String? = "eng-kjv", text: String = id) = ListedPassage(
        id = id, address = address, title = id, interfaceTitle = id, text = text, tagNames = emptyList(), tagIds = emptyList(),
        archived = archived, translationId = translationId, wholeText = false, level = PassageLevel.ONE, maxLevel = PassageLevel.ONE,
        createdAt = 1L, trainedAt = null,
    )

    private val john = listed("john", Address(42, 3, 16, 3, 18))

    private fun choices(vararg others: ListedPassage) = PassageJoin.choices("john", listOf(john) + others).map { it.id }

    @Test
    fun aPassageIsJoinedOnlyWithTheOnesRightBeforeAndAfterItInTheListsOrder() {
        val after = listed("after", Address(42, 3, 19))
        val before = listed("before", Address(42, 3, 14, 3, 15))
        val gap = listed("gap", Address(42, 3, 20))
        val shared = listed("shared", Address(42, 3, 18, 3, 19))
        val otherBook = listed("luke", Address(41, 3, 19))

        assertEquals(listOf("after", "before"), choices(after, gap, shared, otherBook, before))
    }

    @Test
    fun aPassageWithNoNeighborHasNothingToJoin() {
        assertEquals(emptyList<String>(), choices(listed("gap", Address(42, 3, 20)), listed("same", Address(42, 3, 16, 3, 18))))
        assertEquals(emptyList<String>(), PassageJoin.choices("gone", listOf(john)))
    }

    @Test
    fun anArchivedNeighborAndOneInAnotherTranslationAreNotOffered() {
        val archived = listed("archived", Address(42, 3, 19), archived = true)
        val other = listed("ukrainian", Address(42, 3, 19), translationId = "ukr-ogi")
        val own = listed("own", Address(42, 3, 19), translationId = null)

        assertEquals(emptyList<String>(), choices(archived, other, own))
    }

    @Test
    fun anArchivedPassageAndOneWithNoTextHaveNothingToJoin() {
        val after = listed("after", Address(42, 3, 19))
        assertEquals(emptyList<ListedPassage>(), PassageJoin.choices("john", listOf(john.copy(archived = true), after)))
        assertEquals(emptyList<String>(), choices(after.copy(text = "")))
        // The ESV's text is fetched for the new address, so a passage without it here joins all the same.
        val esv = listOf(john, after).map { it.copy(translationId = TranslationText.ESV, text = "") }
        assertEquals(listOf("after"), PassageJoin.choices("john", esv).map { it.id })
    }

    private fun passage(
        id: String, address: Address, level: PassageLevel, maxLevel: PassageLevel, tagIds: List<String>,
        reached: Map<PassageLevel, Long>, every: Int?, translationId: String = "eng-kjv", text: String = id,
    ) = Passage(
        id = id, updatedAt = 5, createdAt = 5, translationId = translationId, address = address, text = text, tagIds = tagIds,
        level = level, maxLevel = maxLevel, levelReachedAt = reached, repeatEveryDays = every,
    )

    @Test
    fun aLevelThatWaitedStillWaitsOnTheJoinedPassage() {
        fun at(verse: Int, level: PassageLevel, waits: Boolean) =
            passage("v$verse", Address(42, 3, verse), level, PassageLevel.THREE, emptyList(), emptyMap(), null).copy(levelUpAvailable = waits)
        fun waits(first: Passage, other: Passage) = PassageJoin.joined(first, other, emptySet(), "new", 1L).levelUpAvailable

        assertEquals(true, waits(at(16, PassageLevel.TWO, waits = true), at(17, PassageLevel.TWO, waits = true)))
        assertEquals(true, waits(at(16, PassageLevel.TWO, waits = true), at(17, PassageLevel.THREE, waits = false)))
        assertEquals("stepped below by hand", false, waits(at(16, PassageLevel.TWO, waits = false), at(17, PassageLevel.TWO, waits = true)))
        assertEquals(false, waits(at(16, PassageLevel.THREE, waits = false), at(17, PassageLevel.THREE, waits = false)))
    }

    @Test
    fun theJoinedPassageHasBothTextsInBibleOrderTheTagsOfBothAndTheLowerLevel() {
        val later = passage(
            "And this", Address(42, 3, 19), PassageLevel.TWO, PassageLevel.FOUR, listOf("hope", "faith"),
            mapOf(PassageLevel.ONE to 10L, PassageLevel.TWO to 20L, PassageLevel.THREE to 30L, PassageLevel.FOUR to 40L), 7,
        )
        val earlier = passage(
            "For God", Address(42, 3, 16, 3, 18), PassageLevel.THREE, PassageLevel.THREE, listOf("faith", "love"),
            mapOf(PassageLevel.ONE to 11L, PassageLevel.TWO to 12L, PassageLevel.THREE to 13L), 3,
        )

        val joined = PassageJoin.joined(later, earlier, setOf("archive"), "new", 100)

        assertEquals("new", joined.id)
        assertEquals(100L, joined.createdAt)
        assertEquals(Address(42, 3, 16, 3, 19), joined.address)
        assertEquals("For God And this", joined.text)
        assertEquals(listOf("hope", "faith", "love"), joined.tagIds)
        assertEquals(PassageLevel.TWO, joined.level)
        assertEquals(PassageLevel.THREE, joined.maxLevel)
        assertEquals(mapOf(PassageLevel.ONE to 11L, PassageLevel.TWO to 20L, PassageLevel.THREE to 30L), joined.levelReachedAt)
        assertEquals(3, joined.repeatEveryDays)
    }

    @Test
    fun aJoinedEsvPassageKeepsNoText() {
        fun esv(id: String, verse: Int) =
            passage(id, Address(42, 3, verse), PassageLevel.ONE, PassageLevel.ONE, emptyList(), emptyMap(), null, TranslationText.ESV, "")

        assertEquals("", PassageJoin.joined(esv("a", 16), esv("b", 17), emptySet(), "new", 100).text)
    }

    @Test
    fun theArchiveTagsAreKnownByTheirName() {
        val tags = listOf(Tag("a", 0, name = Tag.ARCHIVED_NAME), Tag("h", 0, name = "Hope"), Tag("b", 0, name = Tag.ARCHIVED_NAME))

        assertEquals(setOf("a", "b"), PassageJoin.archiveTagIds(tags))
    }

    @Test
    fun aRowShowsTheStartOfALongTextCutAtAWord() {
        assertEquals("For God so loved the world", JoinSheet.preview("  For God so\nloved the world "))
        val long = "For God so loved the world, that he gave his only begotten Son, that whosoever believeth"
        assertEquals("For God so loved the world, that he gave his only begotten…", JoinSheet.preview(long))
    }
}
