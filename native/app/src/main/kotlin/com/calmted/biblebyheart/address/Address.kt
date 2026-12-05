package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.BookNameLanguage
import kotlin.math.abs

/**
 * A place in a translation: a book of the 66 (0 is Genesis, 65 is Revelation), a start verse
 * and, for a range, an end verse. A single verse has no end. Chapters and verses count from 1,
 * as people write them, in the numbering of the translation the address belongs to.
 *
 * A verse range has exactly one spelling (a single verse never carries an end equal to its
 * start), so two addresses name the same verses exactly when they are equal.
 *
 * Addresses sort in Bible order: book, chapter, verse, and a single verse before the ranges
 * that start on it.
 */
data class Address(
    val book: Int,
    val startChapter: Int,
    val startVerse: Int,
    val endChapter: Int? = null,
    val endVerse: Int? = null,
) : Comparable<Address> {
    init {
        require(book in 0 until BOOK_COUNT) { "no book $book" }
        require(startChapter >= 1 && startVerse >= 1) { "chapters and verses count from 1" }
        require((endChapter == null) == (endVerse == null)) { "an end is a chapter and a verse" }
        if (endChapter != null && endVerse != null) {
            require(endChapter > startChapter || (endChapter == startChapter && endVerse > startVerse)) {
                "a range ends after it starts"
            }
        }
    }

    override fun compareTo(other: Address): Int =
        compareValuesBy(
            this, other,
            { it.book }, { it.startChapter }, { it.startVerse }, { it.endChapter }, { it.endVerse },
        )

    /**
     * How far apart the starts of two addresses are: a book outweighs a chapter, a chapter
     * outweighs a verse. 0 means both start on the same verse.
     */
    fun distanceTo(other: Address): Int =
        abs(other.book - book) * 100 + abs(other.startChapter - startChapter) * 10 + abs(other.startVerse - startVerse)

    /**
     * How many verses the address spans, in the [numbering] of the translation it is written in:
     * a span crossing a chapter has to know where that chapter ends.
     */
    fun verseCount(numbering: Numbering): Int {
        val endChapter = endChapter ?: return 1
        val endVerse = endVerse ?: return 1
        if (endChapter == startChapter) return endVerse - startVerse + 1
        val restOfStartChapter = numbering.lastVerse(book, startChapter) - startVerse + 1
        val chaptersBetween = (startChapter + 1 until endChapter).sumOf { numbering.lastVerse(book, it) }
        return restOfStartChapter + chaptersBetween + endVerse
    }

    /**
     * The address as people write it, with the book's full title in [language]: "John 3:16",
     * "John 3:16-18" within a chapter, "John 3:16-4:2" across chapters.
     */
    fun format(language: BookNameLanguage): String {
        val start = "${BookTitles.long(book, language)} $startChapter:$startVerse"
        return when {
            endChapter == null || endVerse == null -> start
            endChapter == startChapter -> "$start-$endVerse"
            else -> "$start-$endChapter:$endVerse"
        }
    }

    companion object {
        const val BOOK_COUNT = 66
    }
}
