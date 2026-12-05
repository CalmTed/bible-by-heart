package com.calmted.biblebyheart.address

/**
 * A place in a translation: a book of the 66 (0 is Genesis, 65 is Revelation), a start verse
 * and, for a range, an end verse. A single verse has no end. Chapters and verses count from 1,
 * as people write them, in the numbering of the translation the address belongs to.
 */
data class Address(
    val book: Int,
    val startChapter: Int,
    val startVerse: Int,
    val endChapter: Int? = null,
    val endVerse: Int? = null,
) {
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

    companion object {
        const val BOOK_COUNT = 66
    }
}
