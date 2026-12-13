package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.address.AddressPick.Mark
import com.calmted.biblebyheart.address.AddressPick.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressPickTest {
    private val kjv = Numbering.KJV
    private val john3 = AddressPick().withBook(JOHN).withChapter(3)

    @Test
    fun stepsGoFromBookToChapterToVerse() {
        assertEquals(Step.BOOK, AddressPick().step)
        assertEquals(Step.CHAPTER, AddressPick().withBook(JOHN).step)
        assertEquals(Step.VERSE, john3.step)
    }

    @Test
    fun oneTapPicksOneVerse() {
        val pick = john3.tap(16)
        assertEquals(Address(JOHN, 3, 16), pick.address)
        assertEquals(Mark.END, pick.mark(16))
        assertEquals(Mark.NONE, pick.mark(17))
    }

    @Test
    fun aTapOnALaterVerseMakesTheRange() {
        val pick = john3.tap(16).tap(18)
        assertEquals(Address(JOHN, 3, 16, 3, 18), pick.address)
        assertEquals(listOf(Mark.NONE, Mark.END, Mark.INSIDE, Mark.END, Mark.NONE), (15..19).map(pick::mark))
    }

    @Test
    fun aPickOfAnAddressShowsItPickedInTheChapterItEndsIn() {
        val verse = Address(JOHN, 3, 16)
        assertEquals(verse, AddressPick.of(verse).address)
        assertEquals(3, AddressPick.of(verse).chapter)
        val across = Address(JOHN, 3, 35, 4, 2)
        val pick = AddressPick.of(across)
        assertEquals(across, pick.address)
        assertEquals(4, pick.chapter)
        assertEquals(Mark.END, pick.mark(2))
        assertEquals(Mark.INSIDE, pick.mark(1))
        assertTrue(pick.fits(kjv))
    }

    @Test
    fun aTapOnAnEarlierVerseMovesTheStart() {
        assertEquals(Address(JOHN, 3, 14), john3.tap(16).tap(14).address)
    }

    @Test
    fun aTapOnTheOnlyPickedVerseUnpicksIt() {
        assertNull(john3.tap(16).tap(16).address)
    }

    @Test
    fun aTapAfterARangeStartsAgainFromTheVerseTapped() {
        assertEquals(Address(JOHN, 3, 17), john3.tap(16).tap(18).tap(17).address)
        assertEquals(Address(JOHN, 3, 30), john3.tap(16).tap(18).tap(30).address)
    }

    @Test
    fun goingOnKeepsTheStartAndARangeEndsInTheNextChapter() {
        assertFalse(john3.canGoOn(kjv))
        val next = john3.tap(34).goOn(kjv)
        assertEquals(4, next.chapter)
        assertEquals(Address(JOHN, 3, 34), next.address)
        val range = next.tap(2)
        assertEquals(Address(JOHN, 3, 34, 4, 2), range.address)
        assertEquals(Mark.END, range.mark(2))
        assertEquals(Mark.INSIDE, range.mark(1))
    }

    @Test
    fun goingOnAfterARangeKeepsOnlyItsStartSoATapEndsTheRangeInTheNextChapter() {
        val range = john3.tap(16).tap(18).goOn(kjv).tap(2)
        assertEquals(Address(JOHN, 3, 16, 4, 2), range.address)
    }

    @Test
    fun theLastChapterHasNoNextOne() {
        val last = AddressPick().withBook(JOHN).withChapter(kjv.chapterCount(JOHN)).tap(1)
        assertFalse(last.canGoOn(kjv))
        assertEquals(last, last.goOn(kjv))
    }

    @Test
    fun backGoesToTheChapterBeforeWhenThePickWentOnThenToChaptersThenToBooks() {
        val went = john3.tap(34).goOn(kjv).tap(2)
        val back = went.back()
        assertEquals(john3.tap(34).copy(end = 4 to 2), back)
        assertEquals(Mark.INSIDE, back?.mark(35))
        assertEquals(AddressPick(book = JOHN), back?.back())
        assertEquals(AddressPick(), AddressPick(book = JOHN).back())
        assertNull(AddressPick().back())
    }

    @Test
    fun choosingAnotherChapterDropsThePick() {
        assertNull(john3.tap(16).withChapter(4).address)
    }

    @Test
    fun overFiveHundredVersesIsTooLong() {
        val psalms = AddressPick().withBook(PSALMS).withChapter(119)
        assertFalse(psalms.tap(1).tap(176).tooLong(kjv))
        // Psalms 100:1 to 119:176 is far over 500 verses, though under half the book.
        var long = AddressPick().withBook(PSALMS).withChapter(100).tap(1)
        repeat(19) { long = long.goOn(kjv) }
        long = long.tap(176)
        assertTrue((long.address?.verseCount(kjv) ?: 0) > AddressPick.MAX_VERSES)
        assertTrue(long.tooLong(kjv))
    }

    @Test
    fun acrossChaptersMoreThanHalfTheBookIsTooLong() {
        // Ruth has 85 verses in four chapters.
        val ruth = AddressPick().withBook(RUTH).withChapter(1).tap(1)
        val half = ruth.goOn(kjv).tap(20)
        assertEquals(42, half.address?.verseCount(kjv))
        assertFalse(half.tooLong(kjv))
        val over = ruth.goOn(kjv).goOn(kjv).tap(1)
        assertEquals(46, over.address?.verseCount(kjv))
        assertTrue(over.tooLong(kjv))
    }

    @Test
    fun aWholeShortChapterIsNotTooLongThoughOverHalfTheBook() {
        val jude = AddressPick().withBook(JUDE).withChapter(1).tap(1).tap(25)
        assertFalse(jude.tooLong(kjv))
    }

    @Test
    fun aPickFitsOnlyAChapterAndVersesTheNumberingHas() {
        assertTrue(AddressPick().fits(kjv))
        assertTrue(john3.tap(34).goOn(kjv).tap(2).back()?.fits(kjv) == true)
        assertFalse(AddressPick(book = JOHN, chapter = 22).fits(kjv))
        assertFalse(AddressPick(book = JOHN, chapter = 3, start = 3 to 37).fits(kjv))
        assertFalse(AddressPick(book = JOHN, chapter = 3, start = 3 to 18, end = 3 to 16).fits(kjv))
        assertFalse(AddressPick(book = JOHN, chapter = 3, start = 4 to 1).fits(kjv))
        assertFalse(AddressPick(book = 66).fits(kjv))
        assertFalse(AddressPick(chapter = 1).fits(kjv))
    }

    private companion object {
        const val RUTH = 7
        const val PSALMS = 18
        const val JOHN = 42
        const val JUDE = 64
    }
}
