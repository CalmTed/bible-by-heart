import Core
import XCTest

final class PageTurnTest: XCTestCase {
    private let width: Float = 300

    func testBetweenTheFirstAndTheLastPageThePagesFollowTheFinger() {
        XCTAssertEqual(-450, PageTurn.visible(-450, width: width, count: 3))
        XCTAssertEqual(0, PageTurn.visible(0, width: width, count: 3))
        XCTAssertEqual(-600, PageTurn.visible(-600, width: width, count: 3))
    }

    func testPastEitherEndThePagesMoveOnlyAPartAsFarAsTheFinger() {
        XCTAssertEqual(90 / Motion.dragResistance, PageTurn.visible(90, width: width, count: 3))
        XCTAssertEqual(-600 - 90 / Motion.dragResistance, PageTurn.visible(-690, width: width, count: 3))
        XCTAssertEqual(-30 / Motion.dragResistance, PageTurn.visible(-30, width: width, count: 1))
    }

    func testThePositionCountsPagesFromTheFirst() {
        XCTAssertEqual(1.5, PageTurn.position(visible: -450, width: width, current: 0))
        XCTAssertEqual(2, PageTurn.position(visible: 0, width: 0, current: 2))
    }

    func testAStillFingerSettlesOnTheNearestPage() {
        XCTAssertEqual(0, PageTurn.settle(offset: -140, velocity: 0, width: width, count: 3))
        XCTAssertEqual(1, PageTurn.settle(offset: -160, velocity: 0, width: width, count: 3))
        XCTAssertEqual(1, PageTurn.settle(offset: -150, velocity: 0, width: width, count: 3))
    }

    func testAFlickTurnsToTheNextPageButNeverFurther() {
        XCTAssertEqual(1, PageTurn.settle(offset: -40, velocity: -1_000, width: width, count: 3))
        XCTAssertEqual(1, PageTurn.settle(offset: -40, velocity: -100_000, width: width, count: 3))
        XCTAssertEqual(0, PageTurn.settle(offset: -260, velocity: 1_000, width: width, count: 3))
    }

    func testPagesSettleWithinTheFirstAndTheLast() {
        XCTAssertEqual(0, PageTurn.settle(offset: 120, velocity: 2_000, width: width, count: 3))
        XCTAssertEqual(2, PageTurn.settle(offset: -700, velocity: -2_000, width: width, count: 3))
        XCTAssertNil(PageTurn.settle(offset: 0, velocity: 0, width: 0, count: 3))
    }
}
