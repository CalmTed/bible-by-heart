package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.input
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import com.calmted.biblebyheart.training.GeneratorFixtures.perfectRun
import com.calmted.biblebyheart.training.GeneratorFixtures.seeds
import com.calmted.biblebyheart.translations.ShippedTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Level11GeneratorTest {
    private val john = passage("j", Address(42, 3, 16), text = LONG_TEXT)
    private val library = listOf(
        john,
        passage("a", Address(42, 3, 17)),
        passage("b", Address(42, 1, 1)),
        passage("c", Address(44, 8, 28)),
    )

    @Test
    fun offersFourDifferentPassagesOneOfThemTheRightOne() {
        for (seed in seeds) {
            val test = Level11Generator.create(input(library, seed = seed), john)
            assertEquals(TestLevel.L11, test.level)
            assertEquals("j", test.passageId)
            val options = test.question.passageOptionIds
            assertEquals(setOf("j", "a", "b", "c"), options.toSet())
            assertEquals(TestRules.OPTION_COUNT, options.size)
            assertTrue(test.question.addressOptions.isEmpty())
        }
    }

    @Test
    fun theRightPassageIsNotAlwaysInTheSamePlace() {
        val places = seeds.map { seed ->
            Level11Generator.create(input(library, seed = seed), john).question.passageOptionIds.indexOf("j")
        }.toSet()
        assertEquals(setOf(0, 1, 2, 3), places)
    }

    @Test
    fun tooFewPassagesInTheTranslationMakeItALevel10Test() {
        val mixed = library.take(3) + passage("u", Address(44, 8, 28), translationId = ShippedTranslations.TURKONIAK)
        for (seed in seeds) {
            val test = Level11Generator.create(input(mixed, seed = seed), john)
            assertEquals(TestLevel.L10, test.level)
            assertTrue(test.question.passageOptionIds.isEmpty())
            assertEquals(TestRules.OPTION_COUNT, test.question.addressOptions.size)
        }
    }

    @Test
    fun aDeletedPassageDoesNotCountAndIsNeverOffered() {
        val withDeleted = library.take(3) + passage("c", Address(44, 8, 28), deleted = true)
        for (seed in seeds) {
            assertEquals(TestLevel.L10, Level11Generator.create(input(withDeleted, seed = seed), john).level)
        }
    }

    @Test
    fun onlyPassagesOfTheSameTranslationAreOffered() {
        val other = passage("u", Address(42, 3, 18), translationId = ShippedTranslations.TURKONIAK)
        for (seed in seeds) {
            assertFalse("u" in Level11Generator.create(input(library + other, seed = seed), john).question.passageOptionIds)
        }
    }

    @Test
    fun wrongOptionsComeFromThePassagesNearestInTheBible() {
        val nearby = (1..20).map { passage("n$it", Address(42, 3, it + 16)) }
        val genesis = passage("g", Address(0, 1, 1))
        for (seed in seeds) {
            assertFalse("g" in Level11Generator.create(input(listOf(john, genesis) + nearby, seed = seed), john).question.passageOptionIds)
        }
    }

    @Test
    fun aPassageStartingOnTheSameVerseIsNeverAWrongOption() {
        val sameStart = passage("r", Address(42, 3, 16, 3, 17))
        for (seed in seeds) {
            assertFalse("r" in Level11Generator.create(input(library + sameStart, seed = seed), john).question.passageOptionIds)
        }
    }

    @Test
    fun withoutAPerfectRunTheWholeTextIsShown() {
        for (seed in seeds) {
            assertNull(Level11Generator.create(input(library, seed = seed), john).question.sentences)
        }
    }

    @Test
    fun afterAPerfectRunAPartWithinTheLongestOptionIsShown() {
        val most = PassageText.sentences(LONG_TEXT).size
        for (seed in seeds) {
            val range = Level11Generator.create(input(library, perfectRun("j"), seed), john).question.sentences
            requireNotNull(range)
            assertTrue(range.first >= 0)
            assertTrue(range.last < most)
            assertFalse(range.isEmpty())
        }
    }
}
