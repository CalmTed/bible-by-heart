package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.Passage
import com.calmted.biblebyheart.data.PassageLevel
import com.calmted.biblebyheart.data.TrainMode
import com.calmted.biblebyheart.home.HomeTrainMode
import com.calmted.biblebyheart.translations.ShippedTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainModePassagesTest {
    private fun passage(
        id: String,
        translationId: String? = ShippedTranslations.KJV,
        tags: List<String> = emptyList(),
        maxLevel: PassageLevel = PassageLevel.ONE,
    ) = Passage(
        id = id, updatedAt = 1L, createdAt = 1L, translationId = translationId, address = Address(42, 3, 16),
        text = "For God so loved the world.", tagIds = tags, level = maxLevel, maxLevel = maxLevel,
    )

    private fun mode(
        id: String = "m",
        translationId: String? = null,
        include: List<String> = emptyList(),
        exclude: List<String> = emptyList(),
        testAsLevel: PassageLevel? = null,
        sessionLength: Int? = TrainMode.DEFAULT_SESSION_LENGTH,
        enabled: Boolean = true,
    ) = TrainMode(
        id = id, updatedAt = 1L, name = id, enabled = enabled, sessionLength = sessionLength, translationId = translationId,
        includeTagIds = include, excludeTagIds = exclude, testAsLevel = testAsLevel,
    )

    @Test
    fun aModeWithoutATranslationTakesEveryTranslationAndOneWithItOnlyThatOne() {
        val typed = passage("typed", translationId = null)
        assertTrue(TrainModePassages.takes(mode(), typed, developerMode = false))
        assertTrue(TrainModePassages.takes(mode(translationId = ShippedTranslations.KJV), passage("kjv"), false))
        assertFalse(TrainModePassages.takes(mode(translationId = ShippedTranslations.KJV), typed, false))
        assertFalse(TrainModePassages.takes(mode(translationId = ShippedTranslations.TURKONIAK), passage("kjv"), false))
    }

    @Test
    fun aPassageNeedsEveryIncludedTagAndNoneOfTheLeftOutOnes() {
        val both = passage("both", tags = listOf("psalms", "morning"))
        val one = passage("one", tags = listOf("psalms"))
        assertTrue(TrainModePassages.takes(mode(include = listOf("psalms", "morning")), both, false))
        assertFalse(TrainModePassages.takes(mode(include = listOf("psalms", "morning")), one, false))
        assertFalse(TrainModePassages.takes(mode(exclude = listOf("morning", "archived")), both, false))
        assertTrue(TrainModePassages.takes(mode(exclude = listOf("morning", "archived")), one, false))
    }

    @Test
    fun testingAtASetLevelTakesOnlyPassagesThatEarnedItUnlessInDeveloperMode() {
        val three = mode(testAsLevel = PassageLevel.THREE)
        assertFalse(TrainModePassages.takes(three, passage("two", maxLevel = PassageLevel.TWO), false))
        assertTrue(TrainModePassages.takes(three, passage("three", maxLevel = PassageLevel.THREE), false))
        assertTrue(TrainModePassages.takes(three, passage("two", maxLevel = PassageLevel.TWO), developerMode = true))
    }

    @Test
    fun theCountStopsAtTheSessionLengthOrAtAHundredWhenThereIsNone() {
        val many = (1..150).map { passage("p$it") }
        assertEquals(10, TrainModePassages.count(mode(), many, false))
        assertEquals(TrainModePassages.MOST, TrainModePassages.count(mode(sessionLength = null), many, false))
        assertEquals(3, TrainModePassages.count(mode(sessionLength = null), many.take(3), false))
        assertEquals(2, TrainModePassages.count(mode(), many.take(2), false))
    }

    @Test
    fun aTurnedOffModeTakesNothing() {
        assertEquals(0, TrainModePassages.count(mode(enabled = false), listOf(passage("p")), false))
    }

    @Test
    fun homeListsOnlyTheTurnedOnModesInTheirOrderWithWhatEachTakes() {
        val passages = listOf(passage("a", tags = listOf("psalms")), passage("b"))
        val listed = HomeTrainMode.listOf(
            listOf(mode("all"), mode("off", enabled = false), mode("psalms", include = listOf("psalms")), mode("none", include = listOf("x"))),
            passages, developerMode = false,
        )
        assertEquals(
            listOf(HomeTrainMode("all", "all", 2), HomeTrainMode("psalms", "psalms", 1), HomeTrainMode("none", "none", 0)),
            listed,
        )
    }
}
