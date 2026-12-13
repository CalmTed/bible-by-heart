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

    /** Every verse the address spans, as (chapter, verse) pairs in order, in [numbering]. */
    fun verses(numbering: Numbering): List<Pair<Int, Int>> {
        val endChapter = endChapter ?: return listOf(startChapter to startVerse)
        val endVerse = endVerse ?: return listOf(startChapter to startVerse)
        return (startChapter..endChapter).flatMap { chapter ->
            val first = if (chapter == startChapter) startVerse else 1
            val last = if (chapter == endChapter) endVerse else numbering.lastVerse(book, chapter)
            (first..last).map { chapter to it }
        }
    }

    /** Whether the two addresses, in the same numbering, name at least one verse in common. */
    fun sharesVerseWith(other: Address): Boolean =
        book == other.book && startKey() <= other.endKey() && other.startKey() <= endKey()

    /**
     * Whether one of the two addresses starts on the verse right after the other ends, in the
     * [numbering] both are written in; the first verse of a chapter follows the last of the one before.
     */
    fun isNextTo(other: Address, numbering: Numbering): Boolean =
        startsAfter(other, numbering) || other.startsAfter(this, numbering)

    /** The address from the first verse of either of the two to the last verse of either. */
    fun spanWith(other: Address): Address {
        val first = if (startKey() <= other.startKey()) this else other
        val last = if (endKey() >= other.endKey()) this else other
        val chapter = last.endChapter ?: last.startChapter
        val verse = last.endVerse ?: last.startVerse
        val single = chapter == first.startChapter && verse == first.startVerse
        return Address(book, first.startChapter, first.startVerse, chapter.takeUnless { single }, verse.takeUnless { single })
    }

    private fun startsAfter(other: Address, numbering: Numbering): Boolean {
        if (book != other.book) return false
        val chapter = other.endChapter ?: other.startChapter
        val verse = other.endVerse ?: other.startVerse
        val chapterEnds = verse >= numbering.lastVerse(book, chapter)
        return if (chapterEnds) startChapter == chapter + 1 && startVerse == 1 else startChapter == chapter && startVerse == verse + 1
    }

    /** A verse as one number that sorts in order: chapters count in steps of 1000 verses. */
    private fun startKey(): Int = startChapter * CHAPTER_STEP + startVerse

    private fun endKey(): Int = (endChapter ?: startChapter) * CHAPTER_STEP + (endVerse ?: startVerse)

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

    /** The address as five numbers, for saved state: book, start chapter and verse, end chapter and verse or -1 for none. */
    fun numbers(): IntArray = intArrayOf(book, startChapter, startVerse, endChapter ?: NO_END, endVerse ?: NO_END)

    companion object {
        const val BOOK_COUNT = 66
        private const val NO_END = -1
        private const val CHAPTER_STEP = 1000

        /** The address [numbers] wrote; null when [numbers] do not make one. */
        fun ofNumbers(numbers: IntArray?): Address? {
            if (numbers == null || numbers.size != 5) return null
            return runCatching {
                Address(numbers[0], numbers[1], numbers[2], numbers[3].takeIf { it != NO_END }, numbers[4].takeIf { it != NO_END })
            }.getOrNull()
        }

        /**
         * Reads an address out of any text: a reference typed by hand, or one shared after a
         * quote ("For God so loved… John 3:16 ESV"). The book may be named in any language by any
         * of its [BookTitles.spellings], in any case, with the dot an abbreviation is written with;
         * the verses must exist in [numbering], the numbering of the translation the reference
         * is read for. Null when the text holds no such address.
         *
         * When several spellings match ("John" inside "1 John"), the longest one wins.
         */
        fun parse(text: String, numbering: Numbering): ParsedAddress? {
            val best = spellingMatchers.mapNotNull { it.firstIn(text) }.maxByOrNull { it.matcher.spelling.length }
                ?: return null
            val numbers = best.match.groupValues[1].trim().split('-')
            val (startChapter, startVerse) = numbers[0].split(':').map(String::toInt)
            val end = numbers.getOrNull(1)?.split(':')?.map(String::toInt)
            val (endChapter, endVerse) = when {
                end == null -> startChapter to startVerse
                end.size == 1 -> startChapter to end[0]
                else -> end[0] to end[1]
            }
            val exists = startVerse >= 1 && endVerse >= 1 &&
                numbering.lastVerse(best.matcher.book, startChapter) >= startVerse &&
                numbering.lastVerse(best.matcher.book, endChapter) >= endVerse
            val ordered = endChapter > startChapter || (endChapter == startChapter && endVerse >= startVerse)
            if (!exists || !ordered) return null
            val single = endChapter == startChapter && endVerse == startVerse
            return ParsedAddress(
                Address(
                    best.matcher.book, startChapter, startVerse,
                    endChapter.takeUnless { single }, endVerse.takeUnless { single },
                ),
                best.matcher.language,
                best.match.value,
            )
        }

        /**
         * chapter:verse, a range within a chapter, or a range across chapters, longest form first
         * so a range wins over its first verse. The whitespace before it is the set JavaScript's
         * `\s` matches, so a reference shared with a no-break space still reads.
         */
        private const val NUMBERS =
            "([$JS_SPACE_CHARS]?" +
                "(?:\\d{1,3}:\\d{1,3}-\\d{1,3}:\\d{1,3}|\\d{1,3}:\\d{1,3}-\\d{1,3}|\\d{1,3}:\\d{1,3}))"

        /** Built on the first parse: several hundred patterns that a start without one never needs. */
        private val spellingMatchers: List<SpellingMatcher> by lazy {
            BookNameLanguage.entries.flatMap { language ->
                (0 until BOOK_COUNT).flatMap { book ->
                    BookTitles.spellings(book, language).map { SpellingMatcher(book, language, it) }
                }
            }
        }
    }

    /**
     * One spelling of a book followed by the numbers. The dot belongs to the spelling (an
     * abbreviation is written with one, "Jn. 3:16"), so it is cut out of a shared verse with the
     * reference.
     */
    private class SpellingMatcher(val book: Int, val language: BookNameLanguage, val spelling: String) {
        private val pattern = Regex(Regex.escape(spelling) + "\\.?" + NUMBERS, RegexOption.IGNORE_CASE)

        /** The first match that starts a word, so "Gen" never matches inside "regenerate". */
        fun firstIn(text: String): Found? =
            pattern.findAll(text)
                .firstOrNull { it.range.first == 0 || !text[it.range.first - 1].isLetterOrDigit() }
                ?.let { Found(this, it) }
    }

    private class Found(val matcher: SpellingMatcher, val match: MatchResult)
}
