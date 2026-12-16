import Core
import Foundation
import XCTest

final class MonthTotalsTest: XCTestCase {
    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }

    private func passage(_ id: String, _ address: Address, deleted: Bool = false) throws -> Passage {
        try Passage(id: id, updatedAt: 1, deleted: deleted, createdAt: 1, translationId: "kjv", address: address, text: "")
    }

    private func john() throws -> Passage { try passage("john", try addr(42, 3, 16, 3, 18)) }
    private func psalm() throws -> Passage { try passage("psalm", try addr(18, 23, 1)) }

    private func test(_ passageId: String, _ finishedAt: String, _ session: String, seconds: Int64 = 30) throws -> HistoryEntry {
        let end = try LocalTimes.at(finishedAt, try kyiv())
        return HistoryEntry(
            id: "h\(finishedAt)\(passageId)", createdAt: end, sessionId: session, passageId: passageId, level: .l10,
            tries: [TestTry(startedAt: end - seconds * 1000, finishedAt: end)], question: TestQuestion(), errorCount: 2
        )
    }

    private func totals(_ history: [HistoryEntry], passages: [Passage]?? = nil, month: YearMonth? = nil) throws -> MonthTotals {
        let read: [Passage]?
        if let passages { read = passages } else { read = [try john(), try psalm()] }
        return try CalendarDays(HistoryDays.of(history, zone: try kyiv()), read).totals(try month ?? YearMonth(year: 2026, month: 12))
    }

    func testAMonthAddsUpItsDaysTimeVersesSessionsAndDaysTrained() throws {
        let month = try totals([
            try test("john", "2026-12-01T09:00", "a", seconds: 40), try test("psalm", "2026-12-01T09:01", "a", seconds: 20),
            try test("john", "2026-12-01T19:00", "b", seconds: 60), try test("psalm", "2026-12-31T23:59", "c", seconds: 5),
        ])
        XCTAssertEqual(MonthTotals(timeMs: 125_000, verses: 3 + 1 + 3 + 1, sessions: 3, daysTrained: 2), month)
    }

    func testOnlyTheMonthsOwnDaysCount() throws {
        let month = try totals([
            try test("john", "2026-11-30T23:59", "a"), try test("psalm", "2026-12-15T12:00", "b"),
            try test("john", "2027-01-01T00:00", "c"),
        ])
        XCTAssertEqual(MonthTotals(timeMs: 30_000, verses: 1, sessions: 1, daysTrained: 1), month)
    }

    func testAMonthBeforeTheFirstDayTrainedIsAllZeros() throws {
        let month = try totals([try test("john", "2026-12-15T12:00", "a")], month: try YearMonth(year: 2026, month: 10))
        XCTAssertEqual(MonthTotals(timeMs: 0, verses: 0, sessions: 0, daysTrained: 0), month)
    }

    func testADeletedPassageStillCountsItsVerses() throws {
        let gone = try passage("gone", try addr(42, 3, 16, 3, 17), deleted: true)
        XCTAssertEqual(2, try totals([try test("gone", "2026-12-03T10:00", "a")], passages: .some([gone])).verses)
    }

    func testVersesAreLeftOutWhenThePassagesCouldNotBeRead() throws {
        let month = try totals([try test("john", "2026-12-03T10:00", "a")], passages: .some(nil))
        XCTAssertEqual(MonthTotals(timeMs: 30_000, verses: nil, sessions: 1, daysTrained: 1), month)
    }
}
