import Core
import Foundation
import XCTest

final class HistoryDaysTest: XCTestCase {
    private func kyiv() throws -> TimeZone { try XCTUnwrap(TimeZone(identifier: "Europe/Kyiv")) }

    /// The epoch milliseconds of `hour`:`minute` on `day` December 2026 in Kyiv.
    private func at(_ day: Int, _ hour: Int, _ minute: Int) throws -> Int64 {
        try LocalDate(year: 2026, month: 12, day: day).start(in: try kyiv()) + Int64(hour * 60 + minute) * 60_000
    }

    /// A morning session; an evening one that runs past midnight; the next day's session.
    private func history() throws -> [HistoryEntry] {
        let tests: [(String, String, Int64)] = [
            ("morning", "john", try at(3, 8, 0)),
            ("morning", "psalm", try at(3, 8, 1)),
            ("evening", "john", try at(3, 23, 58)),
            ("evening", "john", try at(4, 0, 2)),
            ("evening", "psalm", try at(4, 0, 3)),
            ("next", "psalm", try at(4, 9, 0)),
        ]
        return tests.enumerated().map { index, test in
            HistoryEntry(
                id: "h\(index)", createdAt: test.2, sessionId: test.0, passageId: test.1, level: .l10,
                tries: [TestTry(startedAt: test.2 - 30_000, finishedAt: test.2)], question: TestQuestion(), errorCount: 0
            )
        }
    }

    private func assertWithoutIsAsNeverTested(_ history: [HistoryEntry], _ removed: [HistoryEntry], line: UInt = #line) throws {
        let kept = history.filter { !removed.contains($0) }
        let sessionOf = { (id: String) in history.filter { $0.sessionId == id } }
        XCTAssertEqual(
            HistoryDays.of(kept, zone: try kyiv()),
            try HistoryDays.of(history, zone: try kyiv()).without(removed, zone: try kyiv(), sessionOf: sessionOf),
            line: line
        )
    }

    func testWithoutTheLatestTestsTheDaysAreAsIfTheyWereNeverTaken() throws {
        let history = try history()
        for from in history.indices { try assertWithoutIsAsNeverTested(history, Array(history[from...])) }
    }

    func testASessionOverMidnightKeepsTheDayItStillHasATestOn() throws {
        let history = try history()
        let midnight = try at(4, 0, 0)
        try assertWithoutIsAsNeverTested(history, history.filter { $0.createdAt > midnight })
        try assertWithoutIsAsNeverTested(history, [history[2]])
    }

    func testRemovingNothingChangesNothing() throws {
        let history = try history()
        let days = HistoryDays.of(history, zone: try kyiv())
        XCTAssertEqual(days, try days.without([], zone: try kyiv()) { id in history.filter { $0.sessionId == id } })
    }

    func testADayWhoseTestsWereNotReadCannotBeTakenFrom() throws {
        let history = try history()
        var days = HistoryDays.of(history, zone: try kyiv())
        days.testsFrom = try LocalDate(year: 2026, month: 12, day: 4)
        days.tests = [:]
        XCTAssertThrowsError(try days.without([history[0]], zone: try kyiv()) { id in history.filter { $0.sessionId == id } })
    }

    func testATestCountsForTheDayItsLastTryFinishedOn() throws {
        let history = try history()
        let days = HistoryDays.of(history, zone: try kyiv())
        let third = try LocalDate(year: 2026, month: 12, day: 3)
        let fourth = try LocalDate(year: 2026, month: 12, day: 4)
        XCTAssertEqual([third, fourth], days.days)
        XCTAssertEqual([third: 3, fourth: 3], days.testCounts)
        XCTAssertEqual([third: 2, fourth: 2], days.sessionsByDay)
        XCTAssertEqual(3, days.sessions)
        XCTAssertEqual(90_000, days.time[third])
    }
}
