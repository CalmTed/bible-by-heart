import Core
import XCTest

final class NumberingTest: XCTestCase {
    private let gen = 0, exod = 1, chr2 = 13, esth = 16, ps = 18, jer = 23, dan = 26, joel = 28, zech = 37, mal = 38, john = 42, acts = 43
    private let shippedIds = ["ukr-turk", "ukr-hom", "ukr-kul", "ukr-ogi", "rus-syn"]
    private let books = 0..<Address.bookCount

    private func chapters(_ numbering: Numbering) -> Int { books.reduce(0) { $0 + numbering.chapterCount($1) } }

    private func verses(_ numbering: Numbering) -> Int {
        books.reduce(0) { sum, book in
            (0..<numbering.chapterCount(book)).reduce(sum) { $0 + numbering.lastVerse(book, $1 + 1) }
        }
    }

    private func emptyChapters(_ numbering: Numbering) -> [String] {
        books.flatMap { book in
            (0..<numbering.chapterCount(book)).map { $0 + 1 }.filter { numbering.lastVerse(book, $0) < 1 }.map { "\(book):\($0)" }
        }
    }

    func testTheKjvTableHasEveryBookChapterAndVerseTheKjvHas() {
        XCTAssertEqual(1189, chapters(Numbering.kjv))
        XCTAssertEqual(31102, verses(Numbering.kjv))
        XCTAssertEqual([], emptyChapters(Numbering.kjv))
    }

    func testTheKjvTableEndsBooksWhereTheKjvEndsThem() {
        // book, chapters, a chapter, its verses
        let ends = [
            [gen, 50, 44, 34],
            [exod, 40, 40, 38],
            [esth, 10, 10, 3],
            [ps, 150, 119, 176],
            [zech, 14, 14, 21],
            [john, 21, 3, 36],
            [acts, 28, 28, 31],
        ]
        for end in ends {
            XCTAssertEqual(end[1], Numbering.kjv.chapterCount(end[0]), "book \(end[0])")
            XCTAssertEqual(end[3], Numbering.kjv.lastVerse(end[0], end[2]), "book \(end[0])")
        }
    }

    func testABookCountsTheVersesOfAllItsChapters() {
        XCTAssertEqual(1533, Numbering.kjv.verseCount(0))
        XCTAssertEqual(879, Numbering.kjv.verseCount(42))
        XCTAssertEqual(25, Numbering.kjv.verseCount(64))
        XCTAssertEqual(31102, books.reduce(0) { $0 + Numbering.kjv.verseCount($1) })
        XCTAssertEqual(0, Numbering.kjv.verseCount(Address.bookCount))
    }

    func testEveryShippedTranslationHasItsOwnNumbering() {
        for id in shippedIds { XCTAssertFalse(Numbering.kjv === Numbering.of(id), id) }
    }

    func testATranslationWithoutItsOwnNumberingGetsTheKjvTable() {
        XCTAssertTrue(Numbering.kjv === Numbering.of(nil))
        XCTAssertTrue(Numbering.kjv === Numbering.of("esv"))
        XCTAssertTrue(Numbering.kjv === Numbering.of("a-named-translation-id"))
    }

    func testEveryShippedNumberingHasTheChaptersItsFileHas() {
        // every file carries the 66 canonical books and nothing else; ukr-ogi has Joel's fourth chapter
        let expected = ["ukr-turk": 1189, "ukr-hom": 1189, "ukr-kul": 1189, "ukr-ogi": 1190, "rus-syn": 1189]
        for (id, count) in expected { XCTAssertEqual(count, chapters(Numbering.of(id)), id) }
        for id in shippedIds { XCTAssertEqual([], emptyChapters(Numbering.of(id)), id) }
    }

    func testNoShippedNumberingHasAChapterOutsideTheCanon() {
        for numbering in shippedIds.map { Numbering.of($0) } {
            XCTAssertEqual(150, numbering.chapterCount(ps))
            XCTAssertEqual(10, numbering.chapterCount(esth))
            XCTAssertEqual(12, numbering.chapterCount(dan))
            XCTAssertEqual(36, numbering.chapterCount(chr2))
        }
    }

    func testATranslationNumbersItsOwnChapters() {
        XCTAssertEqual(3, Numbering.of("ukr-kul").chapterCount(joel))
        XCTAssertEqual(3, Numbering.of("rus-syn").chapterCount(joel))
        XCTAssertEqual(4, Numbering.of("ukr-ogi").chapterCount(joel))
        XCTAssertEqual(4, Numbering.of("ukr-ogi").chapterCount(mal))
        XCTAssertEqual(3, Numbering.of("ukr-turk").chapterCount(mal))
        // ukr-turk keeps the Greek ordering of Jeremiah
        XCTAssertEqual(7, Numbering.of("ukr-turk").lastVerse(jer, 29))
        XCTAssertEqual(32, Numbering.of("ukr-ogi").lastVerse(jer, 29))
        // Daniel 3 runs to 100 verses in the Синодальний where the KJV has 30
        XCTAssertEqual(30, Numbering.kjv.lastVerse(dan, 3))
        XCTAssertEqual(100, Numbering.of("rus-syn").lastVerse(dan, 3))
    }

    func testAChapterTheTranslationDoesNotHaveHasNoVerses() {
        XCTAssertEqual(0, Numbering.of("ukr-turk").lastVerse(ps, 151))
        XCTAssertEqual(6, Numbering.of("ukr-turk").lastVerse(ps, 150))
        XCTAssertEqual(0, Numbering.of("rus-syn").lastVerse(dan, 13))
        XCTAssertEqual(0, Numbering.of("ukr-turk").lastVerse(mal, 4))
        XCTAssertEqual(6, Numbering.of("ukr-ogi").lastVerse(mal, 4))
        XCTAssertEqual(0, Numbering.kjv.lastVerse(gen, 0))
        XCTAssertEqual(0, Numbering.kjv.lastVerse(gen, 100))
    }

    func testABookOutsideTheSixtySixHasNothing() {
        XCTAssertEqual(0, Numbering.kjv.chapterCount(-1))
        XCTAssertEqual(0, Numbering.kjv.chapterCount(66))
        XCTAssertEqual(0, Numbering.kjv.lastVerse(66, 1))
    }
}
