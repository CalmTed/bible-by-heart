package com.calmted.biblebyheart.training

import com.calmted.biblebyheart.address.Address
import com.calmted.biblebyheart.data.BookNameLanguage
import com.calmted.biblebyheart.data.TestLevel
import com.calmted.biblebyheart.data.TestQuestion
import com.calmted.biblebyheart.training.GeneratorFixtures.LONG_TEXT
import com.calmted.biblebyheart.training.GeneratorFixtures.passage
import org.junit.Assert.assertEquals
import org.junit.Test

class AskedTestTest {
    private val john316 = Address(42, 3, 16)
    private val john = passage("john", john316, text = LONG_TEXT)

    private fun planned(sentences: IntRange? = null) = PlannedTest(
        "john", TestLevel.L10,
        TestQuestion(addressOptions = listOf(Address(44, 5, 8), john316, Address(61, 4, 9)), sentences = sentences),
    )

    @Test
    fun showsAddressesInThePassageLanguageWithTheRightOneMarked() {
        val asked = AskedTest.addressOf(planned(), john, LONG_TEXT, BookNameLanguage.ENGLISH)
        assertEquals(listOf("Romans 5:8", "John 3:16", "1 John 4:9"), asked.options)
        assertEquals(1, asked.right)
        assertEquals("John 3:16", asked.rightOption)
    }

    @Test
    fun namesBooksInUkrainianForAUkrainianTranslation() {
        val asked = AskedTest.addressOf(planned(), john, LONG_TEXT, BookNameLanguage.UKRAINIAN)
        assertEquals(john316.format(BookNameLanguage.UKRAINIAN), asked.rightOption)
    }

    @Test
    fun showsTheWholeTextOrTheAskedPartWithDotsWhereItGoesOn() {
        assertEquals(LONG_TEXT, AskedTest.addressOf(planned(), john, LONG_TEXT, BookNameLanguage.ENGLISH).prompt)
        val part = AskedTest.addressOf(planned(1..1), john, LONG_TEXT, BookNameLanguage.ENGLISH).prompt
        assertEquals("...That whosoever believeth in him should not perish, but have everlasting life....", part)
    }
}
