package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.BookNameLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookAliasesTest {
    private val books = 0 until Address.BOOK_COUNT

    private val aliases: List<Triple<Int, BookNameLanguage, String>> =
        BookNameLanguage.entries.flatMap { language ->
            books.flatMap { book -> BookAliases.of(book, language).map { Triple(book, language, it) } }
        }

    @Test
    fun theTableCoversEnglishAndUkrainian() {
        assertTrue(aliases.size > 300)
        assertTrue(aliases.any { it.second == BookNameLanguage.ENGLISH })
        assertTrue(aliases.any { it.second == BookNameLanguage.UKRAINIAN })
    }

    @Test
    fun everyAliasReadsAsItsOwnBook() {
        for ((book, language, alias) in aliases) {
            val parsed = Address.parse("$alias 1:1", Numbering.KJV)
            assertEquals("\"$alias\"", ParsedAddress(Address(book, 1, 1), language, "$alias 1:1"), parsed)
        }
    }

    @Test
    fun noSpellingNamesTwoBooksInAnyLanguage() {
        val bookBySpelling = mutableMapOf<String, Int>()
        for (language in BookNameLanguage.entries) {
            for (book in books) {
                for (spelling in BookTitles.spellings(book, language)) {
                    val earlier = bookBySpelling.putIfAbsent(spelling.lowercase(), book)
                    assertTrue("\"$spelling\" names books $earlier and $book", earlier == null || earlier == book)
                }
            }
        }
    }

    @Test
    fun noAliasRepeatsATitleTheBookAlreadyHas() {
        for ((book, language, alias) in aliases) {
            val titles = listOf(BookTitles.long(book, language), BookTitles.short(book, language))
            assertFalse("\"$alias\"", titles.any { it.equals(alias, ignoreCase = true) })
        }
    }

    @Test
    fun russianReadsNoEnglishAbbreviationInPlaceOfItsOwn() {
        assertFalse("1 Sam" in BookTitles.spellings(8, BookNameLanguage.RUSSIAN))
        assertTrue("1 Царств" in BookTitles.spellings(8, BookNameLanguage.RUSSIAN))
        assertEquals(BookNameLanguage.ENGLISH, Address.parse("1 Sam 1:1", Numbering.KJV)?.language)
    }
}
