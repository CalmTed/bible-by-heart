import Core
import XCTest

final class AddressParseTest: XCTestCase {
    private func parse(_ text: String, _ numbering: Numbering = Numbering.kjv) -> ParsedAddress? {
        Address.parse(text, numbering)
    }

    private func parsed(_ text: String, _ numbering: Numbering = Numbering.kjv) throws -> ParsedAddress {
        try XCTUnwrap(parse(text, numbering), "\"\(text)\" did not parse")
    }

    func testReadsASingleVerseARangeInAChapterAndARangeAcrossChapters() throws {
        XCTAssertEqual(try addr(0, 1, 2), try parsed("Gen 1:2").address)
        XCTAssertEqual(try addr(42, 3, 16, 3, 18), try parsed("John 3:16-18").address)
        XCTAssertEqual(try addr(0, 1, 2, 2, 3), try parsed("Gen 1:2-2:3").address)
        XCTAssertEqual(.english, try parsed("Gen 1:2-2:3").language)
    }

    func testReadsATitleInAnyCaseAndWithoutTheSpace() throws {
        XCTAssertEqual(try addr(0, 1, 2, 2, 3), try parsed("GENESIS 1:2-2:3").address)
        XCTAssertEqual(try addr(42, 3, 16), try parsed("john3:16").address)
        XCTAssertEqual(try addr(42, 3, 16), try parsed("ІВАНА 3:16").address)
        XCTAssertEqual(try addr(42, 3, 16), try parsed("иоанна 3:16").address)
    }

    func testSaysWhichLanguageTheBookWasNamedIn() throws {
        XCTAssertEqual(.english, try parsed("John 3:16").language)
        XCTAssertEqual(.ukrainian, try parsed("Івана 3:16").language)
        XCTAssertEqual(.russian, try parsed("Иоанна 3:16").language)
    }

    func testFindsAReferenceAfterASharedQuoteAndCutsOutExactlyIt() throws {
        let shared = try parsed("For God so loved the world John 3:16 ESV")
        XCTAssertEqual(try addr(42, 3, 16), shared.address)
        XCTAssertEqual("John 3:16", shared.reference)
        XCTAssertEqual(try addr(42, 3, 16), try parsed("Бо так полюбив Бог Івана 3:16").address)
        XCTAssertEqual(try addr(42, 3, 16), try parsed("For God so loved John\u{00A0}3:16").address)
    }

    func testTheLongestSpellingWins() throws {
        XCTAssertEqual(61, try parsed("see 1 John 4:8 today").address.book)
        XCTAssertEqual(6, try parsed("Judges 1:1").address.book)
        let psalms = try parsed("Psalms 23:1")
        XCTAssertEqual(18, psalms.address.book)
        XCTAssertEqual("Psalms 23:1", psalms.reference)
        XCTAssertEqual(61, try parsed("1-е Івана 1:9").address.book)
    }

    func testABookNameMustStartAWord() {
        XCTAssertNil(parse("regenerate 1:1 please"))
    }

    func testTakesTheDotOfAnAbbreviationWithTheReference() throws {
        XCTAssertEqual(try addr(42, 3, 16), try parsed("Jn. 3:16").address)
        XCTAssertEqual(try addr(42, 3, 16), try parsed("Ів. 3:16").address)
        XCTAssertEqual("Ів. 3:16", try parsed("Ів. 3:16 - \"God so loved\"").reference)
    }

    func testRefusesTextWithoutABookOrWithoutNumbers() {
        XCTAssertNil(parse("For God so loved the world"))
        XCTAssertNil(parse("John 3"))
        XCTAssertNil(parse("3:16"))
    }

    func testChecksTheVersesAgainstTheTranslationsOwnNumbering() throws {
        XCTAssertNil(parse("Joel 4:1"))
        XCTAssertEqual(try addr(28, 4, 1), try parsed("Joel 4:1", Numbering.of("ukr-ogi")).address)
        XCTAssertNil(parse("Ps 151:1", Numbering.of("ukr-turk")))
        XCTAssertNil(parse("Dan 13:1", Numbering.of("rus-syn")))
        XCTAssertNil(parse("Dan 3:100"))
        XCTAssertEqual(try addr(26, 3, 100), try parsed("Dan 3:100", Numbering.of("rus-syn")).address)
        XCTAssertNil(parse("John 3:16-4:99"))
    }

    func testRefusesVerseZeroAndARangeThatEndsBeforeItStarts() {
        XCTAssertNil(parse("John 3:0"))
        XCTAssertNil(parse("John 0:1"))
        XCTAssertNil(parse("John 3:16-10"))
        XCTAssertNil(parse("John 3:16-2:1"))
    }

    func testARangeEndingOnItsFirstVerseIsThatVerse() throws {
        XCTAssertEqual(try addr(42, 3, 16), try parsed("John 3:16-16").address)
        XCTAssertEqual(try addr(42, 3, 16), try parsed("John 3:16-3:16").address)
    }
}
