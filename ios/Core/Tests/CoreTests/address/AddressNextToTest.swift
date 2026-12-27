import Core
import XCTest

final class AddressNextToTest: XCTestCase {
    private func verses() throws -> Address { try addr(42, 3, 16, 3, 18) }

    /// Asked from both sides: which of the two comes first does not matter.
    private func check(
        _ expected: Bool, _ a: Address, _ b: Address, _ numbering: Numbering = Numbering.kjv,
        file: StaticString = #filePath, line: UInt = #line
    ) {
        XCTAssertEqual(expected, a.isNext(to: b, numbering), "\(a), \(b)", file: file, line: line)
        XCTAssertEqual(expected, b.isNext(to: a, numbering), "\(b), \(a)", file: file, line: line)
    }

    func testTheVerseRightAfterOrBeforeIsNext() throws {
        check(true, try verses(), try addr(42, 3, 19))
        check(true, try verses(), try addr(42, 3, 14, 3, 15))
    }

    func testAGapASharedVerseTheSameVersesAndAnotherBookAreNotNext() throws {
        check(false, try verses(), try addr(42, 3, 20))
        check(false, try verses(), try addr(42, 3, 18, 3, 19))
        check(false, try verses(), try verses())
        check(false, try verses(), try addr(41, 3, 19))
    }

    func testAChapterGoesOnInTheNextOne() throws {
        let lastOfThree = try addr(42, 3, 36)
        check(true, lastOfThree, try addr(42, 4, 1, 4, 3))
        check(false, lastOfThree, try addr(42, 4, 2))
        check(false, try addr(42, 3, 35), try addr(42, 4, 1))
        check(true, try addr(42, 3, 30, 4, 2), try addr(42, 4, 3))
    }

    func testTheSpanReachesFromTheFirstVerseToTheLast() throws {
        XCTAssertEqual(try addr(42, 3, 14, 3, 18), try verses().span(with: try addr(42, 3, 14, 3, 15)))
        XCTAssertEqual(try addr(42, 3, 16, 4, 1), try verses().span(with: try addr(42, 4, 1)))
        XCTAssertEqual(try addr(42, 3, 16, 3, 17), try addr(42, 3, 16).span(with: try addr(42, 3, 17)))
    }

    func testAChapterEndsWhereItsOwnTranslationEndsIt() throws {
        // Psalm 3 has 8 verses in the KJV and 9 where its title is a verse.
        check(true, try addr(18, 3, 8), try addr(18, 4, 1))
        check(false, try addr(18, 3, 8), try addr(18, 4, 1), Numbering.of("ukr-turk"))
        check(true, try addr(18, 3, 9), try addr(18, 4, 1), Numbering.of("ukr-turk"))
    }
}
