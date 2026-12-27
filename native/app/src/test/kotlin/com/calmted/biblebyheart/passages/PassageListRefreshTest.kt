package com.calmted.biblebyheart.passages

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.LastTrained
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.Tag
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PassageListRefreshTest {
    private val john316 = Address(42, 3, 16)
    private val genesis11 = Address(0, 1, 1)
    private val hope = Tag("hope", 1L, name = "Hope")

    private fun listed(
        id: String,
        address: Address = john316,
        level: PassageLevel = PassageLevel.ONE,
        trainedAt: Long? = null,
        tagIds: List<String> = emptyList(),
        tagNames: List<String> = emptyList(),
        wholeText: Boolean = false,
    ) = ListedPassage(
        id = id, address = address, title = "", interfaceTitle = "", text = "", tagNames = tagNames, tagIds = tagIds,
        archived = false, translationId = null, wholeText = wholeText, level = level, maxLevel = level,
        createdAt = 1L, trained = trainedAt?.let { LastTrained(it, LocalDate.EPOCH) },
    )

    @Test
    fun aFreshReadBringsTheTrainingOfAnotherScreen() {
        val shown = listOf(listed("j", level = PassageLevel.ONE, trainedAt = null))
        val fresh = listOf(listed("j", level = PassageLevel.THREE, trainedAt = 900L))

        val refreshed = PassageList.refreshed(fresh, shown, emptyList(), emptySet(), hope)

        assertEquals(listOf(listed("j", level = PassageLevel.THREE, trainedAt = 900L)), refreshed)
    }

    @Test
    fun aSwipeChangeNotStoredYetIsMadeAgainOnTheFreshRead() {
        val shown = listOf(listed("j"))
        val fresh = listOf(listed("j"))
        val pending = listOf("j" to PassageChange.Tagged("hope", on = true))

        val refreshed = PassageList.refreshed(fresh, shown, pending, emptySet(), hope).single()

        assertEquals(listOf("hope"), refreshed.tagIds)
        assertEquals(listOf("Hope"), refreshed.tagNames)
    }

    @Test
    fun aDeletionNotStoredYetStaysDeletedOnTheFreshRead() {
        val fresh = listOf(listed("j"), listed("g", genesis11))
        val pending = listOf("j" to PassageChange.Removed)

        val refreshed = PassageList.refreshed(fresh, emptyList(), pending, emptySet(), hope)

        assertEquals(listOf("g"), refreshed.map { it.id })
    }

    @Test
    fun aWholeTextChoiceStillBeingStoredIsKeptOnTheFreshRead() {
        val shown = listOf(listed("j", wholeText = true), listed("g", genesis11, wholeText = true))
        val fresh = listOf(listed("j"), listed("g", genesis11))

        val refreshed = PassageList.refreshed(fresh, shown, emptyList(), setOf("j"), hope)

        assertTrue(refreshed.single { it.id == "j" }.wholeText)
        assertFalse(refreshed.single { it.id == "g" }.wholeText)
    }

    @Test
    fun aStoredChangeIsNotMadeTwiceWhenTheFreshReadHasIt() {
        val fresh = listOf(listed("j", tagIds = listOf("hope"), tagNames = listOf("Hope")))
        val pending = listOf("j" to PassageChange.Tagged("hope", on = true))

        val refreshed = PassageList.refreshed(fresh, fresh, pending, emptySet(), hope).single()

        assertEquals(listOf("hope"), refreshed.tagIds)
        assertEquals(listOf("Hope"), refreshed.tagNames)
    }
}
