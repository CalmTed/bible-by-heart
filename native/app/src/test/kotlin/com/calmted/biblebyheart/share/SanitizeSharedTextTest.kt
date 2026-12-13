package com.calmted.biblebyheart.share

import org.junit.Assert.assertEquals
import org.junit.Test

class SanitizeSharedTextTest {
    private val emDash = "—"
    private val enDash = "–"
    private val ldquo = "“"
    private val rdquo = "”"
    private val rsquo = "’"
    private val hellip = "…"
    private val nbsp = " "
    private val nnbsp = " "
    private val laquo = "«"
    private val raquo = "»"

    @Test
    fun trimsSurroundingWhitespace() {
        assertEquals("John 3:16", sanitizeSharedText("   John 3:16   "))
    }

    @Test
    fun normalizesEmAndEnDashesToHyphen() {
        assertEquals("John 3:16-17", sanitizeSharedText("John 3:16${emDash}17"))
        assertEquals("John 3:16-17", sanitizeSharedText("John 3:16${enDash}17"))
    }

    @Test
    fun normalizesCurlyDoubleQuotesToStraightWhenNotWrapping() {
        assertEquals("he said \"peace\" to them", sanitizeSharedText("he said ${ldquo}peace$rdquo to them"))
    }

    @Test
    fun normalizesCurlyApostrophesToStraight() {
        assertEquals("God's love", sanitizeSharedText("God${rsquo}s love"))
    }

    @Test
    fun normalizesEllipsisToThreeDots() {
        assertEquals("and so on...", sanitizeSharedText("and so on$hellip"))
    }

    @Test
    fun normalizesNonBreakingSpacesToRegularSpaces() {
        assertEquals("John 3:16", sanitizeSharedText("John${nbsp}3:16"))
        assertEquals("John 3:16", sanitizeSharedText("John${nnbsp}3:16"))
    }

    @Test
    fun stripsATrailingSharedUrl() {
        assertEquals(
            "John 3:16",
            sanitizeSharedText("John 3:16 https://www.bible.com/bible/59/JHN.3.16"),
        )
    }

    @Test
    fun stripsAWwwUrlWithoutScheme() {
        assertEquals("John 3:16", sanitizeSharedText("John 3:16 www.bible.com/x"))
    }

    @Test
    fun stripsWrappingStraightQuotes() {
        assertEquals("For God so loved the world", sanitizeSharedText("\"For God so loved the world\""))
    }

    @Test
    fun stripsWrappingGuillemets() {
        assertEquals("For God so loved the world", sanitizeSharedText("${laquo}For God so loved the world$raquo"))
    }

    @Test
    fun stripsWrappingCurlyQuotesAfterNormalization() {
        assertEquals("For God so loved the world", sanitizeSharedText("${ldquo}For God so loved the world$rdquo"))
    }

    @Test
    fun doesNotStripQuotesThatAreTwoSeparateSpans() {
        assertEquals("\"peace\" and \"love\"", sanitizeSharedText("\"peace\" and \"love\""))
    }

    @Test
    fun stripsDanglingSeparatorsAtTheEnds() {
        assertEquals("John 3:16", sanitizeSharedText("John 3:16,"))
        assertEquals("John 3:16", sanitizeSharedText(";John 3:16;"))
    }

    @Test
    fun peelsQuotesAndDanglingPunctuationTogether() {
        assertEquals("John 3:16", sanitizeSharedText("\"John 3:16\","))
    }

    @Test
    fun stripsADashLeftStandingApartAtEitherEnd() {
        assertEquals("the text", sanitizeSharedText("$emDash ${laquo}the text$raquo"))
        assertEquals("the text", sanitizeSharedText("- the text"))
        assertEquals("the text", sanitizeSharedText("the text -"))
        assertEquals("", sanitizeSharedText("-"))
    }

    @Test
    fun keepsADashThatTouchesAWord() {
        assertEquals("John 3:16-17", sanitizeSharedText("John 3:16-17"))
        assertEquals("Beth-el", sanitizeSharedText("Beth-el"))
    }

    @Test
    fun handlesARealisticYouVersionEnglishShare() {
        val shared = "${ldquo}For God so loved the world, that he gave his only Son.$rdquo\n\n" +
            "John 3:16 ESV\n\n" +
            "https://www.bible.com/bible/59/JHN.3.16"
        assertEquals(
            "\"For God so loved the world, that he gave his only Son.\"\n\nJohn 3:16 ESV",
            sanitizeSharedText(shared),
        )
    }

    @Test
    fun handlesAShareWithNbspAndAnEmDash() {
        assertEquals("Rev 22:21-end", sanitizeSharedText("Rev${nbsp}22:21${emDash}end"))
    }

    @Test
    fun returnsAnEmptyStringForAUrlOnlyShare() {
        assertEquals("", sanitizeSharedText("https://bible.com/x"))
    }

    @Test
    fun dropsALeadingBracketedVerseNumber() {
        assertEquals("In the beginning God created", sanitizeSharedText("[1] In the beginning God created"))
    }

    @Test
    fun dropsBracketedVerseNumbersFromTheMiddleOfARange() {
        assertEquals(
            "In the beginning The earth was without form",
            sanitizeSharedText("[1] In the beginning [2] The earth was without form"),
        )
    }

    @Test
    fun dropsATwoDigitAndAChapterVerseBracketedNumber() {
        assertEquals("For God so loved", sanitizeSharedText("[16] For God so loved"))
        assertEquals("For God so loved", sanitizeSharedText("[3:16] For God so loved"))
    }

    @Test
    fun dropsABracketedNumberPaddedWithSpaces() {
        assertEquals("and he said", sanitizeSharedText("[ 12 ] and he said"))
    }

    @Test
    fun keepsBracketsAroundWordsAsEditorialApparatus() {
        assertEquals("and [the] LORD said", sanitizeSharedText("and [the] LORD said"))
        assertEquals("[a] note", sanitizeSharedText("[a] note"))
        assertEquals("the [2nd] time", sanitizeSharedText("the [2nd] time"))
    }

    @Test
    fun dropsALeadingCodeStandingInFrontOfAVerseNumber() {
        assertEquals("In the beginning", sanitizeSharedText("ESV [1] In the beginning"))
        assertEquals("In the beginning", sanitizeSharedText("NIV84 [1] In the beginning"))
    }

    @Test
    fun dropsALeadingCodeWithARegisteredMark() {
        assertEquals("In the beginning", sanitizeSharedText("ESV® [1] In the beginning"))
    }

    @Test
    fun dropsALeadingCodeSeparatedByAColonOrADash() {
        assertEquals("In the beginning", sanitizeSharedText("ESV: In the beginning"))
        assertEquals("In the beginning", sanitizeSharedText("ESV - In the beginning"))
        assertEquals("In the beginning", sanitizeSharedText("ESV $emDash In the beginning"))
    }

    @Test
    fun dropsALeadingCodeSittingAloneOnTheFirstLine() {
        assertEquals("In the beginning", sanitizeSharedText("ESV\nIn the beginning"))
    }

    @Test
    fun keepsAnAllCapsWordThatIsPartOfTheVerse() {
        assertEquals("LORD is my shepherd", sanitizeSharedText("LORD is my shepherd"))
        assertEquals("I AM has sent me to you", sanitizeSharedText("I AM has sent me to you"))
    }

    @Test
    fun keepsACodeThatIsNotLeading() {
        assertEquals("In the beginning ESV", sanitizeSharedText("In the beginning ESV"))
    }

    @Test
    fun handlesTheWholeShapeAnotherBibleAppShares() {
        val shared = "ESV [1] ${ldquo}In the beginning, God created the heavens$rdquo " +
            "[2] The earth was without form.\n" +
            "https://www.bible.com/bible/59/GEN.1.1"
        assertEquals(
            "\"In the beginning, God created the heavens\" The earth was without form.",
            sanitizeSharedText(shared),
        )
    }
}
