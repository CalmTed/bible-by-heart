import Core
import XCTest

final class SwipeRevealTest: XCTestCase {
    private func settle(_ at: Float, velocity: Float = 0) -> Float {
        SwipeReveal.settle(at, velocity: velocity, leftWidth: 200, rightWidth: 100)
    }

    private func visible(_ raw: Float) -> Float {
        SwipeReveal.visible(raw, leftWidth: 200, rightWidth: 100)
    }

    func testARowLetGoPastHalfAnActionOpensOnThatSide() {
        XCTAssertEqual(200, settle(120))
        XCTAssertEqual(-100, settle(-60))
        XCTAssertEqual(200, settle(400))
    }

    func testARowLetGoShortOfHalfAnActionCloses() {
        XCTAssertEqual(0, settle(90))
        XCTAssertEqual(0, settle(-40))
        XCTAssertEqual(0, settle(0, velocity: 5000))
    }

    func testAFlickCarriesTheRowOpenOrShut() {
        XCTAssertEqual(200, settle(40, velocity: 1000))
        XCTAssertEqual(0, settle(180, velocity: -1000))
        XCTAssertEqual(-100, settle(-20, velocity: -500))
    }

    func testTheContentFollowsTheFingerUpToTheActionsWidth() {
        XCTAssertEqual(150, visible(150))
        XCTAssertEqual(-100, visible(-100))
        XCTAssertEqual(0, visible(0))
    }

    func testPastTheActionsWidthTheContentResists() {
        XCTAssertEqual(200 + 40 / SwipeReveal.overshootResistance, visible(240))
        XCTAssertEqual(-(100 + 100 / SwipeReveal.overshootResistance), visible(-200))
    }
}
