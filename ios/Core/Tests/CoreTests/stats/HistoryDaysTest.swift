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
            ("evening", "john", try at(3, 23, 50)),
            ("evening", "john", try at(4, 0, 2)),
            ("evening", "psalm", try at(4, 0, 3)),
            ("next", "psalm", try at(4, 9, 0)),
        ]
        return tests.enumerated().map { index, test in entry(index, test.0, test.1, test.2) }
    }

    private func entry(_ index: Int, _ session: String, _ passage: String, _ end: Int64, ms: Int64 = 30_000) -> HistoryEntry {
        HistoryEntry(
            id: "h\(index)", createdAt: end, sessionId: session, passageId: passage, level: .l10,
            tries: [TestTry(startedAt: end - ms, finishedAt: end)], question: TestQuestion(), errorCount: 0
        )
    }

    /// An evening session, one begun just before midnight with a missed test come back last, and one after it.
    private func late() throws -> [HistoryEntry] {
        [
            entry(0, "evening", "john", try at(3, 21, 0)),
            entry(1, "late", "psalm", try at(4, 0, 1)),
            entry(2, "late", "acts", try at(4, 0, 6)),
            entry(3, "late", "john", try at(4, 0, 9), ms: 12 * 60_000),
            entry(4, "night", "john", try at(4, 0, 30)),
        ]
    }

    func testATrainingBegunJustBeforeMidnightCountsForTheDayItBeganAsAWhole() throws {
        let days = HistoryDays.of(try late(), zone: try kyiv())
        let third = try LocalDate(year: 2026, month: 12, day: 3)
        let fourth = try LocalDate(year: 2026, month: 12, day: 4)
        XCTAssertEqual([third: 4, fourth: 1], days.testCounts)
        XCTAssertEqual([third: 2, fourth: 1], days.sessionsByDay)
        XCTAssertEqual([third: try at(4, 0, 9)], days.lateUntil)
        XCTAssertEqual(third, days.dayOf(try at(4, 0, 9), zone: try kyiv()))
        XCTAssertEqual(fourth, days.dayOf(try at(4, 0, 10), zone: try kyiv()))
        XCTAssertEqual(try at(5, 0, 0), days.endOf(fourth, zone: try kyiv()))
    }

    func testWithoutALateTrainingTheDayEndsAtMidnightAgain() throws {
        let late = try late()
        try assertWithoutIsAsNeverTested(late, Array(late[1...]))
        try assertWithoutIsAsNeverTested(late, Array(late[4...]))
        try assertWithoutIsAsNeverTested(late, late.filter { $0.sessionId == "late" })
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
