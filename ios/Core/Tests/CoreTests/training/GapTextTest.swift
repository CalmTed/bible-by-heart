import Core
import XCTest

final class GapTextTest: XCTestCase {
    private let gaps = Gaps(["Love", "and", "peace", "and", "joy."], missing: [1, 4])

    private func looks(_ shown: GapText.Shown) -> [GapText.Look] { shown.pieces.map(\.look) }

    func testAGapStillEmptyIsALineTheNextOneThick() {
        let shown = GapText.of(gaps, filled: 0)
        XCTAssertEqual([.word, .next, .word, .word, .empty], looks(shown))
        XCTAssertEqual(1, shown.next)
        XCTAssertEqual(["Love", "and", "peace", "and", "joy."], shown.pieces.map(\.word))
    }

    func testAWordPutBackReadsAsTheRest() {
        let shown = GapText.of(gaps, filled: 1)
        XCTAssertEqual([.word, .word, .word, .word, .next], looks(shown))
        XCTAssertEqual(4, shown.next)
        XCTAssertNil(GapText.of(gaps, filled: 2).next)
    }

    func testTheRightAnswerToAWrongPickIsRinged() {
        XCTAssertEqual([.word, .ringed, .word, .word, .empty], looks(GapText.of(gaps, filled: 0, ringed: 0)))
    }

    func testAWordOnItsWayInIsHeldWithNoLine() {
        let shown = GapText.of(gaps, filled: 1, landing: 0)
        XCTAssertEqual([.word, .held, .word, .word, .next], looks(shown))
        XCTAssertEqual(4, shown.next)
    }

    func testEveryWordOfAPhraseIsALineTheNextFoundAtItsFirst() {
        let phrases = Gaps.ofPhrases(["So", "he", "said,", "and", "went."], firsts: [3, 1], end: 5)
        let shown = GapText.of(phrases, filled: 0)
        XCTAssertEqual([.word, .next, .next, .empty, .empty], looks(shown))
        XCTAssertEqual(1, shown.next)
    }
}
