import Core
import XCTest

final class PressScaleTest: XCTestCase {
    private let width: Float = 200
    private let height: Float = 50
    private let slop: Float = 8

    private func after(_ touch: PressTouch, _ x: Float, _ y: Float, held: Bool) -> Bool {
        PressScale.heldAfter(touch, x: x, y: y, width: width, height: height, slop: slop, held: held)
    }

    func testAFingerLandingHoldsAtOnce() {
        XCTAssertTrue(after(.began, 10, 10, held: false))
    }

    func testMovingInsideKeepsHolding() {
        XCTAssertTrue(after(.moved, 190, 40, held: true))
    }

    func testMovingJustPastTheEdgeWithinSlopKeepsHolding() {
        XCTAssertTrue(after(.moved, width + slop - 1, -slop + 1, held: true))
    }

    func testSlidingOffPastTheSlopLetsGo() {
        XCTAssertFalse(after(.moved, width + slop + 1, 10, held: true))
        XCTAssertFalse(after(.moved, 10, -slop - 1, held: true))
        XCTAssertFalse(after(.moved, -slop - 1, 10, held: true))
        XCTAssertFalse(after(.moved, 10, height + slop + 1, held: true))
    }

    func testSlidingBackInsideDoesNotPressAgain() {
        XCTAssertFalse(after(.moved, 10, 10, held: false))
    }

    func testLiftingOrCancellingLetsGo() {
        XCTAssertFalse(after(.ended, 10, 10, held: true))
        XCTAssertFalse(after(.cancelled, 10, 10, held: true))
    }

    func testAHeldControlSinksToThePressScaleAndSpringsBackOnRelease() {
        let frames = TestFrames()
        var scale: Float = 1
        let press = PressScale(clock: frames.clock, slop: slop) { scale = $0 }
        press.touch(.began, x: 10, y: 10, width: width, height: height)
        frames.runToRest()
        XCTAssertEqual(Motion.pressScale, scale, accuracy: 0.002)
        press.release()
        frames.runToRest()
        XCTAssertEqual(1, scale, accuracy: 0.002)
    }
}
