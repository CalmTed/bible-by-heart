package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.input
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import com.calmted.biblebyheart.training.GeneratorFixtures.seeds
import com.calmted.biblebyheart.translations.ShippedTranslations
import org.junit.Assert.assertEquals
import org.junit.Test

class Level21GeneratorTest {
    private val john = passage("j", Address(42, 3, 16), text = LONG_TEXT)
    private val library = listOf(
        john,
        passage("a", Address(42, 3, 17)),
        passage("b", Address(42, 1, 1)),
        passage("c", Address(44, 8, 28)),
    )

    @Test
    fun asksToFindThePassageByTheAddressAndCarriesNothingElse() {
        for (seed in seeds) {
            val test = Level21Generator.create(input(library, seed = seed), john)
            assertEquals(PlannedTest("j", TestLevel.L21, TestQuestion()), test)
        }
    }

    @Test
    fun tooFewPassagesInTheTranslationMakeItALevel20Test() {
        val mixed = library.take(3) + passage("u", Address(44, 8, 28), translationId = ShippedTranslations.TURKONIAK)
        for (seed in seeds) {
            assertEquals(TestLevel.L20, Level21Generator.create(input(mixed, seed = seed), john).level)
        }
    }

    @Test
    fun aDeletedPassageDoesNotCount() {
        val withDeleted = library.take(3) + passage("c", Address(44, 8, 28), deleted = true)
        for (seed in seeds) {
            assertEquals(TestLevel.L20, Level21Generator.create(input(withDeleted, seed = seed), john).level)
        }
    }
}
