import Core
import XCTest

final class SanitizeSharedTextTest: XCTestCase {
    private let emDash = "\u{2014}"
    private let enDash = "\u{2013}"
    private let ldquo = "\u{201C}"
    private let rdquo = "\u{201D}"
    private let rsquo = "\u{2019}"
    private let hellip = "\u{2026}"
    private let nbsp = "\u{00A0}"
    private let nnbsp = "\u{202F}"
    private let laquo = "\u{00AB}"
    private let raquo = "\u{00BB}"

    func testTrimsSurroundingWhitespace() {
        XCTAssertEqual("John 3:16", sanitizeSharedText("   John 3:16   "))
    }

    func testNormalizesEmAndEnDashesToHyphen() {
        XCTAssertEqual("John 3:16-17", sanitizeSharedText("John 3:16\(emDash)17"))
        XCTAssertEqual("John 3:16-17", sanitizeSharedText("John 3:16\(enDash)17"))
    }

    func testNormalizesCurlyDoubleQuotesToStraightWhenNotWrapping() {
        XCTAssertEqual("he said \"peace\" to them", sanitizeSharedText("he said \(ldquo)peace\(rdquo) to them"))
    }

    func testNormalizesCurlyApostrophesToStraight() {
        XCTAssertEqual("God's love", sanitizeSharedText("God\(rsquo)s love"))
    }

    func testNormalizesEllipsisToThreeDots() {
        XCTAssertEqual("and so on...", sanitizeSharedText("and so on\(hellip)"))
    }

    func testNormalizesNonBreakingSpacesToRegularSpaces() {
        XCTAssertEqual("John 3:16", sanitizeSharedText("John\(nbsp)3:16"))
        XCTAssertEqual("John 3:16", sanitizeSharedText("John\(nnbsp)3:16"))
    }

    func testStripsATrailingSharedUrl() {
        XCTAssertEqual("John 3:16", sanitizeSharedText("John 3:16 https://www.bible.com/bible/59/JHN.3.16"))
    }

    func testStripsAWwwUrlWithoutScheme() {
        XCTAssertEqual("John 3:16", sanitizeSharedText("John 3:16 www.bible.com/x"))
    }

    func testStripsWrappingStraightQuotes() {
        XCTAssertEqual("For God so loved the world", sanitizeSharedText("\"For God so loved the world\""))
    }

    func testStripsWrappingGuillemets() {
        XCTAssertEqual("For God so loved the world", sanitizeSharedText("\(laquo)For God so loved the world\(raquo)"))
    }

    func testStripsWrappingCurlyQuotesAfterNormalization() {
        XCTAssertEqual("For God so loved the world", sanitizeSharedText("\(ldquo)For God so loved the world\(rdquo)"))
    }

    func testDoesNotStripQuotesThatAreTwoSeparateSpans() {
        XCTAssertEqual("\"peace\" and \"love\"", sanitizeSharedText("\"peace\" and \"love\""))
    }

    func testStripsDanglingSeparatorsAtTheEnds() {
        XCTAssertEqual("John 3:16", sanitizeSharedText("John 3:16,"))
        XCTAssertEqual("John 3:16", sanitizeSharedText(";John 3:16;"))
    }

    func testPeelsQuotesAndDanglingPunctuationTogether() {
        XCTAssertEqual("John 3:16", sanitizeSharedText("\"John 3:16\","))
    }

    func testStripsADashLeftStandingApartAtEitherEnd() {
        XCTAssertEqual("the text", sanitizeSharedText("\(emDash) \(laquo)the text\(raquo)"))
        XCTAssertEqual("the text", sanitizeSharedText("- the text"))
        XCTAssertEqual("the text", sanitizeSharedText("the text -"))
        XCTAssertEqual("", sanitizeSharedText("-"))
    }

    func testKeepsADashThatTouchesAWord() {
        XCTAssertEqual("John 3:16-17", sanitizeSharedText("John 3:16-17"))
        XCTAssertEqual("Beth-el", sanitizeSharedText("Beth-el"))
    }

    func testHandlesARealisticYouVersionEnglishShare() {
        let shared =
            "\(ldquo)For God so loved the world, that he gave his only Son.\(rdquo)\n\nJohn 3:16 ESV\n\nhttps://www.bible.com/bible/59/JHN.3.16"
        XCTAssertEqual(
            "\"For God so loved the world, that he gave his only Son.\"\n\nJohn 3:16 ESV",
            sanitizeSharedText(shared)
        )
    }

    func testHandlesAShareWithNbspAndAnEmDash() {
        XCTAssertEqual("Rev 22:21-end", sanitizeSharedText("Rev\(nbsp)22:21\(emDash)end"))
    }

    func testReturnsAnEmptyStringForAUrlOnlyShare() {
        XCTAssertEqual("", sanitizeSharedText("https://bible.com/x"))
    }

    func testDropsALeadingBracketedVerseNumber() {
        XCTAssertEqual("In the beginning God created", sanitizeSharedText("[1] In the beginning God created"))
    }

    func testDropsBracketedVerseNumbersFromTheMiddleOfARange() {
        XCTAssertEqual(
            "In the beginning The earth was without form",
            sanitizeSharedText("[1] In the beginning [2] The earth was without form")
        )
    }

    func testDropsATwoDigitAndAChapterVerseBracketedNumber() {
        XCTAssertEqual("For God so loved", sanitizeSharedText("[16] For God so loved"))
        XCTAssertEqual("For God so loved", sanitizeSharedText("[3:16] For God so loved"))
    }

    func testDropsABracketedNumberPaddedWithSpaces() {
        XCTAssertEqual("and he said", sanitizeSharedText("[ 12 ] and he said"))
    }

    func testKeepsBracketsAroundWordsAsEditorialApparatus() {
        XCTAssertEqual("and [the] LORD said", sanitizeSharedText("and [the] LORD said"))
        XCTAssertEqual("[a] note", sanitizeSharedText("[a] note"))
        XCTAssertEqual("the [2nd] time", sanitizeSharedText("the [2nd] time"))
    }

    func testDropsALeadingCodeStandingInFrontOfAVerseNumber() {
        XCTAssertEqual("In the beginning", sanitizeSharedText("ESV [1] In the beginning"))
        XCTAssertEqual("In the beginning", sanitizeSharedText("NIV84 [1] In the beginning"))
    }

    func testDropsALeadingCodeWithARegisteredMark() {
        XCTAssertEqual("In the beginning", sanitizeSharedText("ESV® [1] In the beginning"))
    }

    func testDropsALeadingCodeSeparatedByAColonOrADash() {
        XCTAssertEqual("In the beginning", sanitizeSharedText("ESV: In the beginning"))
        XCTAssertEqual("In the beginning", sanitizeSharedText("ESV - In the beginning"))
        XCTAssertEqual("In the beginning", sanitizeSharedText("ESV \(emDash) In the beginning"))
    }

    func testDropsALeadingCodeSittingAloneOnTheFirstLine() {
        XCTAssertEqual("In the beginning", sanitizeSharedText("ESV\nIn the beginning"))
    }

    func testKeepsAnAllCapsWordThatIsPartOfTheVerse() {
        XCTAssertEqual("LORD is my shepherd", sanitizeSharedText("LORD is my shepherd"))
        XCTAssertEqual("I AM has sent me to you", sanitizeSharedText("I AM has sent me to you"))
    }

    func testKeepsACodeThatIsNotLeading() {
        XCTAssertEqual("In the beginning ESV", sanitizeSharedText("In the beginning ESV"))
    }

    func testHandlesTheWholeShapeAnotherBibleAppShares() {
        let shared =
            "ESV [1] \(ldquo)In the beginning, God created the heavens\(rdquo) [2] The earth was without form.\nhttps://www.bible.com/bible/59/GEN.1.1"
        XCTAssertEqual(
            "\"In the beginning, God created the heavens\" The earth was without form.",
            sanitizeSharedText(shared)
        )
    }
}
