import Foundation
import XCTest

@testable import Core

/// The day a test counts for, as Android counts it: around midnight, summer time and in other zones.
final class TestDayTest: XCTestCase {
    func testEveryTestCountsForTheDayAndroidCountsItFor() throws {
        for (index, testCase) in try Fixtures.cases("test-days").enumerated() {
            let zone = try XCTUnwrap(TimeZone(identifier: try testCase.string("zone")))
            let start = try testCase.int64("sessionStart")
            let day = testDay(try testCase.int64("finishedAt"), zone: zone) { start }
            XCTAssertEqual(try testCase.int64("day"), day.epochDay, "case \(index)")
        }
    }
}
