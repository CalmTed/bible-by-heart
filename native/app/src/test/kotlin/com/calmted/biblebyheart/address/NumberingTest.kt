package com.calmted.biblebyheart.address

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class NumberingTest {
    private val shippedIds = listOf("ukr-turk", "ukr-hom", "ukr-kul", "ukr-ogi", "rus-syn")

    private fun chapters(numbering: Numbering): Int = (0 until Address.BOOK_COUNT).sumOf(numbering::chapterCount)

    private fun verses(numbering: Numbering): Int =
        (0 until Address.BOOK_COUNT).sumOf { book ->
            (1..numbering.chapterCount(book)).sumOf { numbering.lastVerse(book, it) }
        }

    private fun emptyChapters(numbering: Numbering): List<String> =
        (0 until Address.BOOK_COUNT).flatMap { book ->
            (1..numbering.chapterCount(book)).filter { numbering.lastVerse(book, it) < 1 }.map { "$book:$it" }
        }

    @Test
    fun theKjvTableHasEveryBookChapterAndVerseTheKjvHas() {
        assertEquals(1189, chapters(Numbering.KJV))
        assertEquals(31102, verses(Numbering.KJV))
        assertEquals(emptyList<String>(), emptyChapters(Numbering.KJV))
    }

    @Test
    fun theKjvTableEndsBooksWhereTheKjvEndsThem() {
        // book, chapters, a chapter, its verses
        listOf(
            listOf(GEN, 50, 44, 34),
            listOf(EXOD, 40, 40, 38),
            listOf(ESTH, 10, 10, 3),
            listOf(PS, 150, 119, 176),
            listOf(ZECH, 14, 14, 21),
            listOf(JOHN, 21, 3, 36),
            listOf(ACTS, 28, 28, 31),
        ).forEach { (book, chapters, chapter, verses) ->
            assertEquals("book $book", chapters, Numbering.KJV.chapterCount(book))
            assertEquals("book $book", verses, Numbering.KJV.lastVerse(book, chapter))
        }
    }

    @Test
    fun aBookCountsTheVersesOfAllItsChapters() {
        assertEquals(1533, Numbering.KJV.verseCount(0))
        assertEquals(879, Numbering.KJV.verseCount(42))
        assertEquals(25, Numbering.KJV.verseCount(64))
        assertEquals(31102, (0 until Address.BOOK_COUNT).sumOf(Numbering.KJV::verseCount))
        assertEquals(0, Numbering.KJV.verseCount(Address.BOOK_COUNT))
    }

    @Test
    fun everyShippedTranslationHasItsOwnNumbering() {
        shippedIds.forEach { assertNotSame(it, Numbering.KJV, Numbering.of(it)) }
    }

    @Test
    fun aTranslationWithoutItsOwnNumberingGetsTheKjvTable() {
        assertSame(Numbering.KJV, Numbering.of(null))
        assertSame(Numbering.KJV, Numbering.of("esv"))
        assertSame(Numbering.KJV, Numbering.of("a-named-translation-id"))
    }

    @Test
    fun everyShippedNumberingHasTheChaptersItsFileHas() {
        // every file carries the 66 canonical books and nothing else; ukr-ogi has Joel's fourth chapter
        val expected = mapOf("ukr-turk" to 1189, "ukr-hom" to 1189, "ukr-kul" to 1189, "ukr-ogi" to 1190, "rus-syn" to 1189)
        expected.forEach { (id, count) -> assertEquals(id, count, chapters(Numbering.of(id))) }
        shippedIds.forEach { assertEquals(it, emptyList<String>(), emptyChapters(Numbering.of(it))) }
    }

    @Test
    fun noShippedNumberingHasAChapterOutsideTheCanon() {
        shippedIds.map(Numbering::of).forEach {
            assertEquals(150, it.chapterCount(PS))
            assertEquals(10, it.chapterCount(ESTH))
            assertEquals(12, it.chapterCount(DAN))
            assertEquals(36, it.chapterCount(CHR2))
        }
    }

    @Test
    fun aTranslationNumbersItsOwnChapters() {
        assertEquals(3, Numbering.of("ukr-kul").chapterCount(JOEL))
        assertEquals(3, Numbering.of("rus-syn").chapterCount(JOEL))
        assertEquals(4, Numbering.of("ukr-ogi").chapterCount(JOEL))
        assertEquals(4, Numbering.of("ukr-ogi").chapterCount(MAL))
        assertEquals(3, Numbering.of("ukr-turk").chapterCount(MAL))
        // ukr-turk keeps the Greek ordering of Jeremiah
        assertEquals(7, Numbering.of("ukr-turk").lastVerse(JER, 29))
        assertEquals(32, Numbering.of("ukr-ogi").lastVerse(JER, 29))
        // Daniel 3 runs to 100 verses in the Синодальний where the KJV has 30
        assertEquals(30, Numbering.KJV.lastVerse(DAN, 3))
        assertEquals(100, Numbering.of("rus-syn").lastVerse(DAN, 3))
    }

    @Test
    fun aChapterTheTranslationDoesNotHaveHasNoVerses() {
        assertEquals(0, Numbering.of("ukr-turk").lastVerse(PS, 151))
        assertEquals(6, Numbering.of("ukr-turk").lastVerse(PS, 150))
        assertEquals(0, Numbering.of("rus-syn").lastVerse(DAN, 13))
        assertEquals(0, Numbering.of("ukr-turk").lastVerse(MAL, 4))
        assertEquals(6, Numbering.of("ukr-ogi").lastVerse(MAL, 4))
        assertEquals(0, Numbering.KJV.lastVerse(GEN, 0))
        assertEquals(0, Numbering.KJV.lastVerse(GEN, 100))
    }

    @Test
    fun aBookOutsideTheSixtySixHasNothing() {
        assertEquals(0, Numbering.KJV.chapterCount(-1))
        assertEquals(0, Numbering.KJV.chapterCount(66))
        assertEquals(0, Numbering.KJV.lastVerse(66, 1))
    }

    private companion object {
        const val GEN = 0
        const val EXOD = 1
        const val CHR2 = 13
        const val ESTH = 16
        const val PS = 18
        const val JER = 23
        const val DAN = 26
        const val JOEL = 28
        const val ZECH = 37
        const val MAL = 38
        const val JOHN = 42
        const val ACTS = 43
    }
}
