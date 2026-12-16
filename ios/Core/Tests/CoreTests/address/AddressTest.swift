import Core
import XCTest

final class AddressTest: XCTestCase {
    private func refused(_ make: () throws -> Address) -> Bool {
        do {
            _ = try make()
            return false
        } catch {
            return true
        }
    }

    func testAnAddressComesBackFromItsNumbersAndNumbersThatMakeNoneGiveNil() throws {
        for address in [try addr(42, 3, 16), try addr(42, 3, 16, 4, 2)] {
            XCTAssertEqual(address, Address.of(numbers: address.numbers()))
        }
        XCTAssertNil(Address.of(numbers: [42, 3, 16, -1]))
        XCTAssertNil(Address.of(numbers: [42, 3, 16, 3, -1]))
        XCTAssertNil(Address.of(numbers: [70, 3, 16, -1, -1]))
        XCTAssertNil(Address.of(numbers: nil))
    }

    func testSingleVersesAndRangesAreAccepted() throws {
        XCTAssertNil(try addr(42, 3, 16).endVerse)
        XCTAssertEqual(17, try addr(42, 3, 16, 3, 17).endVerse)
        XCTAssertEqual(1, try addr(18, 22, 31, 23, 1).endVerse)
        XCTAssertEqual(65, try addr(65, 1, 1).book)
    }

    func testABookOutsideTheSixtySixIsRefused() {
        XCTAssertTrue(refused { try addr(-1, 1, 1) })
        XCTAssertTrue(refused { try addr(66, 1, 1) })
    }

    func testChaptersAndVersesCountFromOne() {
        XCTAssertTrue(refused { try addr(0, 0, 1) })
        XCTAssertTrue(refused { try addr(0, 1, 0) })
    }

    func testAnEndHasBothAChapterAndAVerse() {
        XCTAssertTrue(refused { try Address(book: 0, startChapter: 1, startVerse: 1, endChapter: 1) })
        XCTAssertTrue(refused { try Address(book: 0, startChapter: 1, startVerse: 1, endVerse: 3) })
    }

    func testAddressesNamingTheSameVersesAreEqual() throws {
        XCTAssertEqual(try addr(42, 3, 16), try addr(42, 3, 16))
        XCTAssertEqual(try addr(42, 3, 16, 4, 2), try addr(42, 3, 16, 4, 2))
        XCTAssertNotEqual(try addr(42, 3, 16), try addr(42, 3, 16, 3, 17))
        XCTAssertNotEqual(try addr(42, 3, 16, 3, 18), try addr(42, 3, 16, 3, 17))
        XCTAssertNotEqual(try addr(41, 3, 16), try addr(42, 3, 16))
    }

    func testDistanceWeighsBooksOverChaptersOverVerses() throws {
        XCTAssertEqual(0, try addr(42, 3, 16).distance(to: try addr(42, 3, 16, 3, 18)))
        XCTAssertEqual(2, try addr(42, 3, 16).distance(to: try addr(42, 3, 14)))
        XCTAssertEqual(12, try addr(42, 3, 16).distance(to: try addr(42, 4, 18)))
        XCTAssertEqual(113, try addr(42, 4, 18).distance(to: try addr(43, 3, 15)))
        XCTAssertEqual(try addr(1, 2, 3).distance(to: try addr(4, 5, 6)), try addr(4, 5, 6).distance(to: try addr(1, 2, 3)))
    }

    func testAddressesSortInBibleOrder() throws {
        let sorted = [
            try addr(0, 1, 1),
            try addr(0, 1, 1, 1, 5),
            try addr(0, 1, 2),
            try addr(0, 2, 1),
            try addr(18, 9, 1),
            try addr(18, 150, 6),
            try addr(19, 1, 1),
            try addr(65, 22, 21),
        ]
        XCTAssertEqual(sorted, sorted.reversed().sorted())
        XCTAssertEqual(sorted, [3, 7, 0, 5, 1, 6, 2, 4].map { sorted[$0] }.sorted())
    }

    func testASingleVerseCountsOne() throws {
        XCTAssertEqual(1, try addr(42, 3, 16).verseCount(Numbering.kjv))
    }

    func testARangeInOneChapterCountsItsVerses() throws {
        XCTAssertEqual(5, try addr(0, 1, 1, 1, 5).verseCount(Numbering.kjv))
        XCTAssertEqual(2, try addr(42, 3, 16, 3, 17).verseCount(Numbering.kjv))
    }

    func testARangeAcrossChaptersCountsToTheEndOfEachChapter() throws {
        // John 3 has 36 verses: 35, 36, then 4:1, 4:2
        XCTAssertEqual(4, try addr(42, 3, 35, 4, 2).verseCount(Numbering.kjv))
        // Psalm 118 has 29 verses and Psalm 119 all 176
        XCTAssertEqual(29 + 176 + 1, try addr(18, 118, 1, 120, 1).verseCount(Numbering.kjv))
    }

    func testARangeAcrossChaptersIsCountedInItsTranslationsNumbering() throws {
        // Daniel 3 runs to 30 verses in the KJV and to 100 in the Синодальний
        XCTAssertEqual(31, try addr(26, 3, 1, 4, 1).verseCount(Numbering.kjv))
        XCTAssertEqual(101, try addr(26, 3, 1, 4, 1).verseCount(Numbering.of("rus-syn")))
    }

    func testARangeListsEveryVerseItSpansAcrossChapters() throws {
        XCTAssertEqual([Verse(3, 16)], try addr(42, 3, 16).verses(Numbering.kjv))
        XCTAssertEqual([Verse(3, 35), Verse(3, 36), Verse(4, 1), Verse(4, 2)], try addr(42, 3, 35, 4, 2).verses(Numbering.kjv))
        XCTAssertEqual(31, try addr(26, 3, 1, 4, 1).verses(Numbering.kjv).count)
        XCTAssertEqual(101, try addr(26, 3, 1, 4, 1).verses(Numbering.of("rus-syn")).count)
    }

    func testARangeEndsAfterItStarts() {
        XCTAssertTrue(refused { try addr(0, 1, 5, 1, 5) })
        XCTAssertTrue(refused { try addr(0, 1, 5, 1, 4) })
        XCTAssertTrue(refused { try addr(0, 2, 1, 1, 9) })
    }

    func testASingleVerseFormatsAsBookChapterAndVerse() throws {
        XCTAssertEqual("John 3:16", try addr(42, 3, 16).format(.english))
        XCTAssertEqual("Івана 3:16", try addr(42, 3, 16).format(.ukrainian))
        XCTAssertEqual("Иоанна 3:16", try addr(42, 3, 16).format(.russian))
    }

    func testARangeWithinOneChapterNamesOnlyTheLastVerse() throws {
        XCTAssertEqual("Psalm 23:1-6", try addr(18, 23, 1, 23, 6).format(.english))
    }

    func testARangeAcrossChaptersNamesTheLastChapterAndVerse() throws {
        XCTAssertEqual("Psalm 22:31-23:1", try addr(18, 22, 31, 23, 1).format(.english))
        XCTAssertEqual("3 Царств 8:1-9:3", try addr(10, 8, 1, 9, 3).format(.russian))
    }
}
