package com.calmted.biblebyheart.address

/**
 * The chapters and verses one translation has. Translations number their own chapters and
 * disagree everywhere (Joel has three chapters or four, Daniel 3 runs to 30 verses or 100), so
 * every question about where a chapter ends is asked of the numbering of the translation the
 * address is written in.
 *
 * A chapter holds its highest verse number rather than a count of verses: a translation that
 * leaves a verse out still numbers around the gap, and the last verse stays reachable.
 */
class Numbering private constructor(private val books: List<IntArray>) {
    /** How many chapters the book has; 0 for a book outside the 66. */
    fun chapterCount(book: Int): Int = books.getOrNull(book)?.size ?: 0

    /**
     * The highest verse number of a chapter (counted from 1), and 0 for a chapter this
     * translation does not have: one answer for a picker that draws no verse and a reference
     * that is refused.
     */
    fun lastVerse(book: Int, chapter: Int): Int = books.getOrNull(book)?.getOrNull(chapter - 1) ?: 0

    /** How many verses the book has, as the sum of its chapters' highest verse numbers. */
    fun verseCount(book: Int): Int = books.getOrNull(book)?.sum() ?: 0

    companion object {
        /**
         * The KJV table. It answers for every translation with no numbering of its own: one the
         * person named, ESV (which numbers its verses as the KJV does), and a reference read
         * before any translation is chosen.
         */
        val KJV: Numbering by lazy { decode(NumberingTables.KJV) }

        private val shipped: Map<String, Lazy<Numbering>> =
            NumberingTables.byTranslationId.mapValues { (_, table) -> lazy { decode(table) } }

        /** The numbering of the translation with this id, and the KJV table when it has none. */
        fun of(translationId: String?): Numbering = translationId?.let { shipped[it]?.value } ?: KJV

        private fun decode(table: String): Numbering =
            Numbering(table.split(';').map { book -> book.split(',').map(String::toInt).toIntArray() })
    }
}
