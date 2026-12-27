import Core
import XCTest

/// The ESV limit's own numbers; its plans are held to Android's by `TranslationFixturesTest`.
final class EsvAllowanceTest: XCTestCase {
    func testTheFixturesFullListHoldsExactlyTheLimit() throws {
        let full = [try addr(39, 1, 1, 13, 58), try addr(42, 3, 1, 3, 36), try addr(41, 2, 1, 2, 11)]
        XCTAssertEqual(EsvAllowance.maxVerses, full.map { $0.verseCount(Numbering.kjv) }.reduce(0, +))
    }

    func testTextPastHalfOfItsBookIsNotKept() throws {
        // Jude has 25 verses: twelve may be kept
        XCTAssertEqual(.keep(drop: []), EsvAllowance.plan(kept: [], droppable: [], address: try addr(64, 1, 1, 1, 12)))
        XCTAssertEqual(.skip, EsvAllowance.plan(kept: [], droppable: [], address: try addr(64, 1, 1, 1, 13)))
    }
}
