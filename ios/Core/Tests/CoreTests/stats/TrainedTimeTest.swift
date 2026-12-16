import Core
import Foundation
import XCTest

final class TrainedTimeTest: XCTestCase {
    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }
    private func date(_ text: String) throws -> LocalDate { try LocalTimes.date(text) }
    private func month(_ year: Int, _ month: Int) throws -> YearMonth { try YearMonth(year: year, month: month) }

    /// A test finished at `finishedAt` that took `seconds`.
    private func test(_ finishedAt: String, _ seconds: Int64) throws -> HistoryEntry {
        let end = try LocalTimes.at(finishedAt, try kyiv())
        return HistoryEntry(
            id: "h\(end)", createdAt: end, sessionId: "s", passageId: "p", level: .l10,
            tries: [TestTry(startedAt: end - seconds * 1000, finishedAt: end)], question: TestQuestion(), errorCount: 0
        )
    }

    private func time(_ history: [HistoryEntry]) throws -> TrainedTime { TrainedTime.of(HistoryDays.of(history, zone: try kyiv())) }

    func testTheLongestDayIsFullyShadedAndOthersByTheirShare() throws {
        let time = try time([
            try test("2026-12-03T09:00", 60), try test("2026-12-03T21:00", 60), try test("2026-12-05T09:00", 60),
            try test("2026-12-06T09:00", 0),
        ])
        XCTAssertEqual(1, time.shade(try date("2026-12-03")), accuracy: 0.001)
        XCTAssertEqual(TrainedTime.leastShade + (1 - TrainedTime.leastShade) / 2, time.shade(try date("2026-12-05")), accuracy: 0.001)
        XCTAssertEqual(TrainedTime.leastShade, time.shade(try date("2026-12-06")), accuracy: 0.001)
        XCTAssertEqual(0, time.shade(try date("2026-12-04")))
    }

    func testADayWithATestIsTrainedEvenWhenItTookNoTime() throws {
        let time = try time([try test("2026-12-06T09:00", 0)])
        XCTAssertTrue(time.trained(try date("2026-12-06")))
        XCTAssertFalse(time.trained(try date("2026-12-05")))
    }

    func testATestLateInTheEveningCountsForThatEveningInThePersonsZone() throws {
        let time = try time([try test("2026-12-06T23:30", 60)])
        XCTAssertTrue(time.trained(try date("2026-12-06")))
        XCTAssertFalse(time.trained(try date("2026-12-07")))
    }

    func testTheArrowsGoToTheNearestMonthTrainedSkippingEmptyOnes() throws {
        let time = try time([try test("2026-07-31T09:00", 60), try test("2026-10-01T09:00", 60), try test("2027-02-10T09:00", 60)])
        let december = try month(2026, 12)
        XCTAssertEqual(try month(2026, 10), time.monthBefore(december))
        XCTAssertEqual(try month(2026, 7), time.monthBefore(try month(2026, 10)))
        XCTAssertNil(time.monthBefore(try month(2026, 7)))
        XCTAssertEqual(try month(2027, 2), time.monthAfter(december))
        XCTAssertEqual(try month(2026, 10), time.monthAfter(try month(2026, 7)))
        XCTAssertNil(time.monthAfter(try month(2027, 2)))
    }

    func testNoHistoryGoesNowhere() throws {
        let time = try time([])
        XCTAssertNil(time.monthBefore(try month(2026, 12)))
        XCTAssertNil(time.monthAfter(try month(2026, 12)))
    }
}
