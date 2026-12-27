import Core
import XCTest

final class TapArtworkViewProgressTest: XCTestCase {
    private let start: Int64 = 5_000_000_000

    func testAPlayStartsAtNothingAndReachesTheEndAfterItsDuration() {
        XCTAssertEqual(0, TapArtworkView.progressAt(start, start, durationMs: 1_300))
        XCTAssertEqual(1, TapArtworkView.progressAt(start, start + 1_300 * 1_000_000, durationMs: 1_300))
    }

    func testHalfwayThroughTheDurationIsHalfway() {
        XCTAssertEqual(0.5, TapArtworkView.progressAt(start, start + 650 * 1_000_000, durationMs: 1_300), accuracy: 0.0001)
    }

    func testAFrameBeforeTheStartOrPastTheEndStaysInRange() {
        XCTAssertEqual(0, TapArtworkView.progressAt(start, start - 100 * 1_000_000, durationMs: 1_300))
        XCTAssertEqual(1, TapArtworkView.progressAt(start, start + 9_000 * 1_000_000, durationMs: 1_300))
    }
}
