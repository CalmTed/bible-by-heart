import Core
import XCTest

final class BackSwipeTest: XCTestCase {
    func testTheShareIsTheFingersWayRightOverTheWidth() {
        XCTAssertEqual(0.25, BackSwipe.share(translation: 100, width: 400))
    }

    func testAFingerGoneLeftOfWhereItStartedHoldsTheScreenInPlace() {
        XCTAssertEqual(0, BackSwipe.share(translation: -30, width: 400))
    }

    func testNoWidthYetMovesNothing() {
        XCTAssertEqual(0, BackSwipe.share(translation: 100, width: 0))
    }

    func testLettingGoPastTheMiddleGoesBack() {
        XCTAssertTrue(BackSwipe.goesBack(share: 0.6, velocity: 0))
        XCTAssertFalse(BackSwipe.goesBack(share: 0.4, velocity: 0))
    }

    func testAQuickFlickFromNearTheEdgeGoesBack() {
        XCTAssertTrue(BackSwipe.goesBack(share: 0.1, velocity: 2))
    }

    func testPullingBackTowardTheEdgeBeforeLettingGoStays() {
        XCTAssertFalse(BackSwipe.goesBack(share: 0.6, velocity: -1))
    }
}
