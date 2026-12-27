import Core
import XCTest

final class TouchPointTest: XCTestCase {
    private func assertPoint(_ expected: (Float, Float), _ actual: (x: Float, y: Float), file: StaticString = #filePath, line: UInt = #line)
    {
        XCTAssertEqual(expected.0, actual.x, file: file, line: line)
        XCTAssertEqual(expected.1, actual.y, file: file, line: line)
    }

    func testATapStartsWhereTheFingerLifted() {
        let touch = TouchPoint()
        touch.record(.began, x: 10, y: 20, width: 200, height: 40)
        touch.record(.ended, x: 30, y: 25, width: 200, height: 40)
        assertPoint((30, 25), touch.take(width: 200, height: 40))
    }

    func testAPressWithNoFingerStartsInTheMiddle() {
        assertPoint((100, 20), TouchPoint().take(width: 200, height: 40))
    }

    func testATouchIsUsedOnceSoALaterVoiceOverPressStartsInTheMiddle() {
        let touch = TouchPoint()
        touch.record(.ended, x: 5, y: 5, width: 200, height: 40)
        _ = touch.take(width: 200, height: 40)
        assertPoint((100, 20), touch.take(width: 200, height: 40))
    }

    func testACancelledTouchIsForgotten() {
        let touch = TouchPoint()
        touch.record(.began, x: 5, y: 5, width: 200, height: 40)
        touch.record(.cancelled, x: 0, y: 0, width: 200, height: 40)
        assertPoint((100, 20), touch.take(width: 200, height: 40))
    }

    func testAFingerLiftedOutsidePressesNothingSoItsTouchIsForgotten() {
        let touch = TouchPoint()
        touch.record(.began, x: 5, y: 5, width: 200, height: 40)
        touch.record(.ended, x: 5, y: 90, width: 200, height: 40)
        assertPoint((100, 20), touch.take(width: 200, height: 40))
    }
}
