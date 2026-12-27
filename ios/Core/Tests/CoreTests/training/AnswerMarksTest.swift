import Core
import XCTest

final class AnswerMarksTest: XCTestCase {
    private typealias Mark = AnswerOption.Mark

    private func marks(_ picked: Int?, right: Int = 1) -> [Mark] { (0...3).map { Mark.of($0, picked: picked, right: right) } }

    func testBeforeAPickEveryAnswerIsPlain() {
        XCTAssertEqual(Array(repeating: Mark.plain, count: 4), marks(nil))
    }

    func testARightPickFillsOnlyThatAnswer() {
        XCTAssertEqual([.plain, .pickedRight, .plain, .plain], marks(1))
    }

    func testAWrongPickShowsTheRightOneQuietlyWithNoRed() {
        XCTAssertEqual([.quiet, .shownRight, .quiet, .pickedWrong], marks(3))
    }
}
