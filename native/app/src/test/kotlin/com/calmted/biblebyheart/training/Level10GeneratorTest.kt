package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.address.Numbering
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.text.PassageText
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.entry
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

class Level10GeneratorTest {
    private val john316 = Address(42, 3, 16)
    private val john = passage("j", john316, text = LONG_TEXT)

    @Test
    fun offersFourDifferentAddressesOneOfThemTheRightOne() {
        for (seed in seeds) {
            val test = Level10Generator.create(input(listOf(john), seed = seed), john)
            assertEquals(TestLevel.L10, test.level)
            assertEquals("j", test.passageId)
            val options = test.question.addressOptions
            assertEquals(TestRules.OPTION_COUNT, options.size)
            assertEquals(options.size, options.toSet().size)
            assertTrue(john316 in options)
        }
    }

    @Test
    fun theRightAddressIsNotAlwaysInTheSamePlace() {
        val places = seeds.map { seed ->
            Level10Generator.create(input(listOf(john), seed = seed), john).question.addressOptions.indexOf(john316)
        }.toSet()
        assertEquals(setOf(0, 1, 2, 3), places)
    }

    @Test
    fun madeUpAddressesExistInTheTranslationAndKeepASingleVerseSingle() {
        val numbering = Numbering.of(ShippedTranslations.KJV)
        for (seed in seeds) {
            for (option in Level10Generator.create(input(listOf(john), seed = seed), john).question.addressOptions) {
                assertTrue(option.startChapter <= numbering.chapterCount(option.book))
                assertTrue(option.startVerse <= numbering.lastVerse(option.book, option.startChapter))
                assertNull(option.endChapter)
            }
        }
    }

    @Test
    fun madeUpAddressesForARangeAreRangesThatExist() {
        val psalm = passage("p", Address(18, 23, 1, 23, 6))
        val numbering = Numbering.of(ShippedTranslations.KJV)
        var ranges = 0
        for (seed in seeds) {
            for (option in Level10Generator.create(input(listOf(psalm), seed = seed), psalm).question.addressOptions) {
                val endChapter = option.endChapter ?: continue
                val endVerse = option.endVerse ?: continue
                ranges++
                assertTrue(endChapter <= numbering.chapterCount(option.book))
                assertTrue(endVerse <= numbering.lastVerse(option.book, endChapter))
            }
        }
        assertTrue(ranges > seeds.count() * 2)
    }

    @Test
    fun mostMadeUpAddressesStayInTheSameBook() {
        val decoys = seeds.flatMap { seed ->
            Level10Generator.create(input(listOf(john), seed = seed), john).question.addressOptions - john316
        }
        assertTrue(decoys.count { it.book == john316.book } > decoys.size / 2)
        assertTrue(decoys.any { it.book != john316.book })
    }

    @Test
    fun anAddressMistakenForThePassageBeforeIsOfferedOften() {
        val mistaken = Address(42, 3, 18)
        val history = listOf(entry("j", 1, errorCount = 1, wrongAddresses = listOf(mistaken)))
        val offered = seeds.count { seed ->
            mistaken in Level10Generator.create(input(listOf(john), history, seed), john).question.addressOptions
        }
        assertTrue(offered > seeds.count() / 2)
    }

    @Test
    fun aPassageOfTheSameLengthInTheSameBookIsOfferedOften() {
        val john11 = passage("o", Address(42, 1, 1))
        val offered = seeds.count { seed ->
            john11.address in Level10Generator.create(input(listOf(john, john11), seed = seed), john).question.addressOptions
        }
        assertTrue(offered > seeds.count() / 3)
    }

    @Test
    fun aDeletedPassageIsNeverOffered() {
        val gone = passage("o", Address(42, 1, 1), deleted = true)
        for (seed in seeds) {
            assertFalse(gone.address in Level10Generator.create(input(listOf(john, gone), seed = seed), john).question.addressOptions)
        }
    }

    @Test
    fun withoutAPerfectRunTheWholePassageIsAsked() {
        for (seed in seeds) {
            assertNull(Level10Generator.create(input(listOf(john), seed = seed), john).question.sentences)
        }
    }

    @Test
    fun afterAPerfectRunAPartIsSometimesAskedNeverTheOpeningAndNeverTooShort() {
        val sentences = PassageText.sentences(LONG_TEXT)
        val ranges = seeds.mapNotNull { seed ->
            Level10Generator.create(input(listOf(john), perfectRun("j"), seed), john).question.sentences
        }
        assertTrue(ranges.isNotEmpty())
        assertTrue(ranges.size < seeds.count())
        for (range in ranges) {
            assertTrue(range.first >= 1)
            assertTrue(range.last < sentences.size)
            assertTrue(PassageText.rangeText(LONG_TEXT, range).length >= TestRules.MIN_SENTENCE_LENGTH)
        }
    }

    @Test
    fun aOneSentencePassageIsAlwaysAskedWhole() {
        val short = passage("s", john316, text = "For God so loved the world.")
        for (seed in seeds) {
            assertNull(Level10Generator.create(input(listOf(short), perfectRun("s"), seed), short).question.sentences)
        }
    }
}
