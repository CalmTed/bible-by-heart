import Core
import XCTest

final class OldAppCopyTest: XCTestCase {
    private let copiedAt: Int64 = 1_800_000_000_000
    private let day = OldAppCopy.dayMs

    func testTheStreakIsKeptForADayAfterTheCopy() {
        XCTAssertEqual(copiedAt...copiedAt + day, OldAppCopy.keptSpan(copiedAt: copiedAt, movedAt: copiedAt + 30 * day))
    }

    func testTheKeptTimeEndsAtTheMove() {
        XCTAssertEqual(copiedAt...copiedAt + 1000, OldAppCopy.keptSpan(copiedAt: copiedAt, movedAt: copiedAt + 1000))
    }

    func testAMoveDatedBeforeTheCopyKeepsOnlyTheCopysMoment() {
        XCTAssertEqual(copiedAt...copiedAt, OldAppCopy.keptSpan(copiedAt: copiedAt, movedAt: copiedAt - day))
    }
}
