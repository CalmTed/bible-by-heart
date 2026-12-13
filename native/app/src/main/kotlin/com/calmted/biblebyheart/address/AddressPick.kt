package com.calmted.biblebyheart.address

/**
 * How far the address picker has come: a [book], then the [chapter] whose verses are in sight,
 * then the verses picked in it. One tap picks a verse ([start]); a tap on a later verse makes a
 * range up to it ([end]); any tap after that starts again from the verse tapped. Once a verse is
 * picked, the picker can go on into the next chapter and keep the start, so a range can end in
 * a later chapter. Verses are (chapter, verse) pairs, counted from 1.
 */
data class AddressPick(
    val book: Int? = null,
    val chapter: Int? = null,
    val start: Pair<Int, Int>? = null,
    val end: Pair<Int, Int>? = null,
) {
    enum class Step { BOOK, CHAPTER, VERSE }

    /** How a verse of the chapter in sight is marked: an end of the pick, or a verse inside it. */
    enum class Mark { NONE, END, INSIDE }

    val step: Step
        get() = when {
            book == null -> Step.BOOK
            chapter == null -> Step.CHAPTER
            else -> Step.VERSE
        }

    fun withBook(book: Int): AddressPick = AddressPick(book = book)

    fun withChapter(chapter: Int): AddressPick = copy(chapter = chapter, start = null, end = null)

    /** The pick after a tap on [verse] of the chapter in sight. */
    fun tap(verse: Int): AddressPick {
        val chapter = chapter ?: return this
        val tapped = chapter to verse
        val first = start
        return when {
            first == null || end != null -> copy(start = tapped, end = null)
            tapped == first -> copy(start = null)
            before(first, tapped) -> copy(end = tapped)
            else -> copy(start = tapped)
        }
    }

    /** Whether the picker can go on into the next chapter of [numbering], keeping the start. */
    fun canGoOn(numbering: Numbering): Boolean {
        val book = book ?: return false
        val chapter = chapter ?: return false
        return start != null && chapter < numbering.chapterCount(book)
    }

    /** The next chapter in sight with the start kept and any end dropped, so the next tap ends the range there. */
    fun goOn(numbering: Numbering): AddressPick =
        if (canGoOn(numbering)) copy(chapter = (chapter ?: 0) + 1, end = null) else this

    /**
     * One step back: from a chapter the pick went on into, to the chapter before it with the pick
     * kept; from the verses to the chapters; from the chapters to the books. Null from the books,
     * where back leaves the picker.
     */
    fun back(): AddressPick? {
        val first = start
        val chapter = chapter
        return when {
            book == null -> null
            chapter == null -> AddressPick()
            first != null && chapter > first.first -> copy(chapter = chapter - 1)
            else -> AddressPick(book = book)
        }
    }

    /** The picked verses as an address; null until a verse is picked. */
    val address: Address?
        get() {
            val book = book ?: return null
            val (startChapter, startVerse) = start ?: return null
            val last = end ?: return Address(book, startChapter, startVerse)
            return Address(book, startChapter, startVerse, last.first, last.second)
        }

    fun mark(verse: Int): Mark {
        val chapter = chapter ?: return Mark.NONE
        val first = start ?: return Mark.NONE
        val v = chapter to verse
        val last = end ?: return if (v == first) Mark.END else Mark.NONE
        return when {
            v == first || v == last -> Mark.END
            before(first, v) && before(v, last) -> Mark.INSIDE
            else -> Mark.NONE
        }
    }

    /**
     * Whether the pick is too long to learn as one passage, counted in [numbering]: over
     * [MAX_VERSES], or across chapters more than half the book.
     */
    fun tooLong(numbering: Numbering): Boolean {
        val address = address ?: return false
        val count = address.verseCount(numbering)
        val acrossChapters = address.endChapter != null && address.endChapter != address.startChapter
        return count > MAX_VERSES || (acrossChapters && count * 2 > numbering.verseCount(address.book))
    }

    /**
     * Whether every chapter and verse of the pick exists in [numbering]: a pick read back after
     * the app was away is checked before it is shown.
     */
    fun fits(numbering: Numbering): Boolean {
        val book = book ?: return chapter == null && start == null && end == null
        if (book !in 0 until Address.BOOK_COUNT) return false
        val chapter = chapter ?: return start == null && end == null
        val exists = { v: Pair<Int, Int> -> v.second >= 1 && v.second <= numbering.lastVerse(book, v.first) }
        if (chapter !in 1..numbering.chapterCount(book)) return false
        val first = start ?: return end == null
        val last = end
        return exists(first) && first.first <= chapter &&
            (last == null || (exists(last) && before(first, last)))
    }

    companion object {
        /** The most verses one passage can hold. */
        const val MAX_VERSES = 500

        /** The pick that shows [address] picked, in sight in the chapter it ends in. */
        fun of(address: Address): AddressPick {
            val end = address.endChapter?.let { chapter -> address.endVerse?.let { chapter to it } }
            return AddressPick(
                book = address.book,
                chapter = end?.first ?: address.startChapter,
                start = address.startChapter to address.startVerse,
                end = end,
            )
        }

        private fun before(a: Pair<Int, Int>, b: Pair<Int, Int>) =
            a.first < b.first || (a.first == b.first && a.second < b.second)
    }
}
