package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.BookNameLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookTitlesTest {
    private val books = 0 until Address.BOOK_COUNT

    @Test
    fun everyLanguageNamesAllSixtySixBooksInBibleOrder() {
        assertEquals("Genesis", BookTitles.long(0, BookNameLanguage.ENGLISH))
        assertEquals("Revelation", BookTitles.long(65, BookNameLanguage.ENGLISH))
        assertEquals("Буття", BookTitles.long(0, BookNameLanguage.UKRAINIAN))
        assertEquals("Об'явлення", BookTitles.long(65, BookNameLanguage.UKRAINIAN))
        assertEquals("Бытие", BookTitles.long(0, BookNameLanguage.RUSSIAN))
        assertEquals("Откровение", BookTitles.long(65, BookNameLanguage.RUSSIAN))
        for (language in BookNameLanguage.entries) {
            for (book in books) {
                assertTrue("$language $book", BookTitles.long(book, language).isNotBlank())
                assertTrue("$language $book", BookTitles.short(book, language).isNotBlank())
            }
        }
    }

    @Test
    fun theFourBooksOfKingdomsAreNumberedAsEachLanguageNumbersThem() {
        val samuelAndKings = 8..11
        assertEquals(
            listOf("1 Samuel", "2 Samuel", "1 Kings", "2 Kings"),
            samuelAndKings.map { BookTitles.long(it, BookNameLanguage.ENGLISH) },
        )
        assertEquals(
            listOf("1 Самуїла", "2 Самуїла", "1 Царів", "2 Царів"),
            samuelAndKings.map { BookTitles.long(it, BookNameLanguage.UKRAINIAN) },
        )
        assertEquals(
            listOf("1 Царств", "2 Царств", "3 Царств", "4 Царств"),
            samuelAndKings.map { BookTitles.long(it, BookNameLanguage.RUSSIAN) },
        )
    }

    @Test
    fun aLanguageWithoutItsOwnAbbreviationShowsTheEnglishOne() {
        assertEquals("1 Sam", BookTitles.short(8, BookNameLanguage.RUSSIAN))
        assertEquals("2 Sam", BookTitles.short(9, BookNameLanguage.RUSSIAN))
        assertEquals("3 Цар", BookTitles.short(10, BookNameLanguage.RUSSIAN))
        assertEquals("Ин", BookTitles.short(42, BookNameLanguage.RUSSIAN))
        assertEquals("Ів", BookTitles.short(42, BookNameLanguage.UKRAINIAN))
        assertEquals("John", BookTitles.short(42, BookNameLanguage.ENGLISH))
    }

    @Test
    fun noSpellingNamesTwoBooksInAnyLanguage() {
        val bookBySpelling = mutableMapOf<String, Int>()
        for (language in BookNameLanguage.entries) {
            for (book in books) {
                for (spelling in setOf(BookTitles.long(book, language), BookTitles.short(book, language))) {
                    val earlier = bookBySpelling.putIfAbsent(spelling, book)
                    assertTrue("\"$spelling\" names books $earlier and $book", earlier == null || earlier == book)
                }
            }
        }
    }
}
