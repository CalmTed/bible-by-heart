import Core
import XCTest

/// The form home shows the days trained in, as Android chooses it.
final class DaysFormTest: XCTestCase {
    func testEveryHistoryGetsTheFormAndroidGivesIt() throws {
        for (index, testCase) in try Fixtures.cases("days-forms").enumerated() {
            let today = LocalDate(epochDay: try testCase.int64("today"))
            let marks = Array(try testCase.string("trained"))
            let trained = Set(marks.indices.filter { marks[$0] == "1" }.map { today.plusDays(-Int64(marks.count - 1 - $0)) })
            XCTAssertEqual(try testCase.int("weeks"), DaysForm.of(trained, today: today).weeks, "case \(index)")
        }
    }

    func testDaysAfterTodayAreNotCounted() throws {
        let today = try LocalTimes.date("2026-01-01")
        XCTAssertEqual(.week, DaysForm.of(Set((1...40).map { today.plusDays($0) }), today: today))
    }
}
