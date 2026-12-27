import Core
import Foundation
import XCTest

final class CalendarScreenTest: XCTestCase {
    private func month(_ year: Int, _ month: Int) throws -> YearMonth { try YearMonth(year: year, month: month) }

    private func time(_ finishedAt: String) throws -> TrainedTime {
        let end = try LocalTimes.at(finishedAt, try LocalTimes.kyiv())
        let test = HistoryEntry(
            id: "h", createdAt: end, sessionId: "s", passageId: "p", level: .l10,
            tries: [TestTry(startedAt: end - 60_000, finishedAt: end)], question: TestQuestion(), errorCount: 0
        )
        return CalendarDays(HistoryDays.of([test], zone: try LocalTimes.kyiv()), []).time
    }

    func testTheCalendarStepsOnlyWhereAMonthWasTrained() throws {
        let december = try month(2026, 12)
        XCTAssertNil(CalendarScreen.neighbour(december, nil, forward: false), "nowhere is known before the days are loaded")
        let time = try time("2026-10-01T09:00")
        XCTAssertEqual(try month(2026, 10), CalendarScreen.neighbour(december, time, forward: false))
        XCTAssertNil(CalendarScreen.neighbour(try month(2026, 10), time, forward: false))
        XCTAssertNil(CalendarScreen.neighbour(try month(2026, 10), time, forward: true))
    }

    func testASavedMonthIsShownAgainAndThisMonthWhenNoneWasSaved() throws {
        let now = try month(2026, 12)
        XCTAssertEqual(try month(2026, 3), CalendarScreen.month(saved: "2026-03", now: now))
        XCTAssertEqual(now, CalendarScreen.month(saved: nil, now: now))
        XCTAssertEqual(now, CalendarScreen.month(saved: "March", now: now))
    }

    func testAMonthLaysOutItsDaysFromMondayInWholeRows() throws {
        // December 2026 starts on a Tuesday: one empty day, then 31 days over five rows.
        let december = try month(2026, 12)
        XCTAssertEqual(1, MonthDays.offset(december))
        XCTAssertEqual(5, MonthDays.rows(december))
        XCTAssertEqual(0, MonthDays.cell(december, 1).row)
        XCTAssertEqual(1, MonthDays.cell(december, 1).column)
        XCTAssertEqual(4, MonthDays.cell(december, 31).row)
        XCTAssertEqual(3, MonthDays.cell(december, 31).column)
        // February 2021 starts on a Monday and fills exactly four rows; August 2026 needs six.
        XCTAssertEqual(4, MonthDays.rows(try month(2021, 2)))
        XCTAssertEqual(6, MonthDays.rows(try month(2026, 8)))
    }

    func testTheTrainedDaysOfAMonthAreListed() throws {
        XCTAssertEqual([try LocalTimes.date("2026-10-01")], MonthDays.trainedDays(try month(2026, 10), try time("2026-10-01T09:00")))
        XCTAssertEqual([], MonthDays.trainedDays(try month(2026, 11), try time("2026-10-01T09:00")))
    }
}
