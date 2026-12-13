package com.calmted.biblebyheart.address

import com.calmted.biblebyheart.data.BookNameLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddressParseTest {
    private fun parse(text: String, numbering: Numbering = Numbering.KJV): ParsedAddress? =
        Address.parse(text, numbering)

    private fun parsed(text: String, numbering: Numbering = Numbering.KJV): ParsedAddress =
        parse(text, numbering) ?: throw AssertionError("\"$text\" did not parse")

    @Test
    fun readsASingleVerseARangeInAChapterAndARangeAcrossChapters() {
        assertEquals(Address(0, 1, 2), parsed("Gen 1:2").address)
        assertEquals(Address(42, 3, 16, 3, 18), parsed("John 3:16-18").address)
        assertEquals(Address(0, 1, 2, 2, 3), parsed("Gen 1:2-2:3").address)
        assertEquals(BookNameLanguage.ENGLISH, parsed("Gen 1:2-2:3").language)
    }

    @Test
    fun readsATitleInAnyCaseAndWithoutTheSpace() {
        assertEquals(Address(0, 1, 2, 2, 3), parsed("GENESIS 1:2-2:3").address)
        assertEquals(Address(42, 3, 16), parsed("john3:16").address)
        assertEquals(Address(42, 3, 16), parsed("ІВАНА 3:16").address)
        assertEquals(Address(42, 3, 16), parsed("иоанна 3:16").address)
    }

    @Test
    fun saysWhichLanguageTheBookWasNamedIn() {
        assertEquals(BookNameLanguage.ENGLISH, parsed("John 3:16").language)
        assertEquals(BookNameLanguage.UKRAINIAN, parsed("Івана 3:16").language)
        assertEquals(BookNameLanguage.RUSSIAN, parsed("Иоанна 3:16").language)
    }

    @Test
    fun findsAReferenceAfterASharedQuoteAndCutsOutExactlyIt() {
        val shared = parsed("For God so loved the world John 3:16 ESV")
        assertEquals(Address(42, 3, 16), shared.address)
        assertEquals("John 3:16", shared.reference)
        assertEquals(Address(42, 3, 16), parsed("Бо так полюбив Бог Івана 3:16").address)
        assertEquals(Address(42, 3, 16), parsed("For God so loved John 3:16").address)
    }

    @Test
    fun theLongestSpellingWins() {
        assertEquals(61, parsed("see 1 John 4:8 today").address.book)
        assertEquals(6, parsed("Judges 1:1").address.book)
        val psalms = parsed("Psalms 23:1")
        assertEquals(18, psalms.address.book)
        assertEquals("Psalms 23:1", psalms.reference)
        assertEquals(61, parsed("1-е Івана 1:9").address.book)
    }

    @Test
    fun aBookNameMustStartAWord() {
        assertNull(parse("regenerate 1:1 please"))
    }

    @Test
    fun takesTheDotOfAnAbbreviationWithTheReference() {
        assertEquals(Address(42, 3, 16), parsed("Jn. 3:16").address)
        assertEquals(Address(42, 3, 16), parsed("Ів. 3:16").address)
        assertEquals("Ів. 3:16", parsed("Ів. 3:16 - \"God so loved\"").reference)
    }

    @Test
    fun refusesTextWithoutABookOrWithoutNumbers() {
        assertNull(parse("For God so loved the world"))
        assertNull(parse("John 3"))
        assertNull(parse("3:16"))
    }

    @Test
    fun checksTheVersesAgainstTheTranslationsOwnNumbering() {
        assertNull(parse("Joel 4:1"))
        assertEquals(Address(28, 4, 1), parsed("Joel 4:1", Numbering.of("ukr-ogi")).address)
        assertNull(parse("Ps 151:1", Numbering.of("ukr-turk")))
        assertNull(parse("Dan 13:1", Numbering.of("rus-syn")))
        assertNull(parse("Dan 3:100"))
        assertEquals(Address(26, 3, 100), parsed("Dan 3:100", Numbering.of("rus-syn")).address)
        assertNull(parse("John 3:16-4:99"))
    }

    @Test
    fun refusesVerseZeroAndARangeThatEndsBeforeItStarts() {
        assertNull(parse("John 3:0"))
        assertNull(parse("John 0:1"))
        assertNull(parse("John 3:16-10"))
        assertNull(parse("John 3:16-2:1"))
    }

    @Test
    fun aRangeEndingOnItsFirstVerseIsThatVerse() {
        assertEquals(Address(42, 3, 16), parsed("John 3:16-16").address)
        assertEquals(Address(42, 3, 16), parsed("John 3:16-3:16").address)
    }
}
