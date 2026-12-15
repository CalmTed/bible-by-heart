import Core
import XCTest

final class LevelRangeTest: XCTestCase {
    private func range(_ from: PassageLevel, _ to: PassageLevel) throws -> LevelRange { try LevelRange(from, to) }

    func testARangeHoldsBothEndsAndWhatLiesBetween() throws {
        let middle = try range(.two, .four)
        XCTAssertEqual([.two, .three, .four], PassageLevel.allCases.filter { middle.contains($0) })
        XCTAssertTrue(PassageLevel.allCases.allSatisfy { LevelRange().contains($0) })
        XCTAssertFalse(try range(.two, .two).contains(.one))
    }

    func testARangeNeverRunsBackwards() {
        XCTAssertThrowsError(try LevelRange(.three, .two))
    }

    func testATapOutsideStretchesTheNearerEnd() throws {
        XCTAssertEqual(try range(.one, .four), try range(.three, .four).tapped(.one))
        XCTAssertEqual(try range(.two, .five), try range(.two, .three).tapped(.five))
    }

    func testATapInsidePullsTheNearerEndInTheUpperOneOnATie() throws {
        XCTAssertEqual(try range(.two, .five), LevelRange().tapped(.two))
        XCTAssertEqual(try range(.one, .four), LevelRange().tapped(.four))
        XCTAssertEqual(try range(.one, .three), LevelRange().tapped(.three))
        XCTAssertEqual(try range(.two, .three), try range(.two, .four).tapped(.three))
    }

    func testATapOnAnEndLeavesTheRangeAsItIs() throws {
        XCTAssertEqual(try range(.two, .three), try range(.two, .three).tapped(.two))
        XCTAssertEqual(try range(.two, .three), try range(.two, .three).tapped(.three))
        XCTAssertEqual(try range(.four, .four), try range(.four, .four).tapped(.four))
    }

    func testHiddenLevelsBecomeTheRangeAroundTheShownOnes() throws {
        XCTAssertEqual(LevelRange(), LevelRange.around([]))
        XCTAssertEqual(try range(.two, .five), LevelRange.around([.one]))
        XCTAssertEqual(try range(.one, .five), LevelRange.around([.three]))
        XCTAssertEqual(try range(.two, .four), LevelRange.around([.one, .five]))
        XCTAssertEqual(LevelRange(), LevelRange.around(Set(PassageLevel.allCases)))
    }
}
