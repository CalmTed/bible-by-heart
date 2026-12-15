import Core
import XCTest

final class DurationTest: XCTestCase {
    func testSplitsEveryDurationAsAndroidDoes() throws {
        for testCase in try Fixtures.cases("durations") {
            let ms = try testCase.int64("ms")
            let expected = ShownDuration(
                hours: try testCase.int64("hours"),
                minutes: try testCase.int64("minutes"),
                seconds: try testCase.int64("seconds")
            )
            XCTAssertEqual(expected, shownDuration(ms), "\(ms) ms")
        }
    }

    func testUnderAMinuteIsWholeSecondsRoundedToTheNearest() {
        XCTAssertEqual(ShownDuration(hours: 0, minutes: 0, seconds: 45), shownDuration(44_500))
        XCTAssertEqual(ShownDuration(hours: 0, minutes: 0, seconds: 0), shownDuration(-5_000))
    }

    func testAnHourOrMoreDropsTheSeconds() {
        XCTAssertEqual(ShownDuration(hours: 2, minutes: 6, seconds: 0), shownDuration(2 * 3_600_000 + 5 * 60_000 + 30_000))
    }
}
