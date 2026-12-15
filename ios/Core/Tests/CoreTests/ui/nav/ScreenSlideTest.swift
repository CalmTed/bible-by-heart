import Core
import XCTest

final class ScreenSlideTest: XCTestCase {
    private let width: Float = 1000

    func testAtRestNothingIsMovedAndTheShadeIsClear() {
        XCTAssertEqual(0, ScreenSlide.overOffset(1, width: width))
        XCTAssertEqual(0, ScreenSlide.scrimAlpha(0))
        for i in 0...8 { XCTAssertEqual(0, ScreenSlide.partOffset(1, index: i, width: width), accuracy: 1e-3) }
    }

    func testAtTheStartTheTopScreenIsJustOffTheRightEdge() {
        XCTAssertEqual(width, ScreenSlide.overOffset(0, width: width))
        XCTAssertEqual(0, ScreenSlide.underOffset(0, width: width))
        for i in 0...8 { XCTAssertEqual(0, ScreenSlide.partOffset(0, index: i, width: width)) }
    }

    func testTheScreenBelowDriftsLeftAndDarkensAsItIsCovered() {
        XCTAssertEqual(-ScreenSlide.underShift * width, ScreenSlide.underOffset(1, width: width), accuracy: 1e-3)
        XCTAssertEqual(ScreenSlide.maxScrimAlpha, ScreenSlide.scrimAlpha(1))
        XCTAssertLessThan(ScreenSlide.underOffset(0.5, width: width), 0)
        XCTAssertTrue((0...ScreenSlide.maxScrimAlpha).contains(ScreenSlide.scrimAlpha(0.5)))
    }

    func testPartsArriveInOrderEachBehindTheOneBefore() {
        let offsets = (0...ScreenSlide.maxLaggingParts).map { ScreenSlide.partOffset(0.5, index: $0, width: width) }
        XCTAssertEqual(0, offsets[0], accuracy: 1e-3)
        for i in 1..<offsets.count {
            XCTAssertGreaterThan(offsets[i], offsets[i - 1], "\(offsets)")
        }
    }

    func testPartsPastTheLastLaggingOneKeepUpWithIt() {
        let last = ScreenSlide.maxLaggingParts
        XCTAssertEqual(
            ScreenSlide.partOffset(0.5, index: last, width: width),
            ScreenSlide.partOffset(0.5, index: last + 4, width: width)
        )
    }

    func testTheScreensStopAtTheEdgeWhileThePartsCarryTheOvershoot() {
        XCTAssertEqual(0, ScreenSlide.overOffset(1.02, width: width))
        XCTAssertEqual(-ScreenSlide.underShift * width, ScreenSlide.underOffset(1.02, width: width), accuracy: 1e-3)
        XCTAssertLessThan(ScreenSlide.partOffset(1.02, index: 3, width: width), 0)
        XCTAssertEqual(width, ScreenSlide.overOffset(-0.02, width: width))
        XCTAssertEqual(0, ScreenSlide.underOffset(-0.02, width: width))
    }
}
