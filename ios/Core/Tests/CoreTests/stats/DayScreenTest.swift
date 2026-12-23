import Core
import XCTest

final class DayScreenTest: XCTestCase {
    private func summary(_ day: LocalDate, before: LocalDate?, after: LocalDate?) -> DaySummary {
        DaySummary(
            day: day, score: 0, timeMs: 0, verses: 0, sessions: [], dayBefore: before, dayAfter: after, inARow: 0, trainedWeek: [],
            milestones: [], toRepeat: []
        )
    }

    func testTheDayStepsOnlyToADayTrainedOnceItsSummaryIsLoaded() throws {
        let december3 = try LocalTimes.date("2026-12-03")
        let november20 = try LocalTimes.date("2026-11-20")
        XCTAssertNil(DayScreen.neighbour(december3, nil, forward: false))
        let loaded = summary(december3, before: november20, after: nil)
        XCTAssertNil(DayScreen.neighbour(december3, loaded, forward: true))
        XCTAssertEqual(november20, DayScreen.neighbour(december3, loaded, forward: false))
        // Until the new day is loaded the old day's neighbors say nothing about it.
        XCTAssertNil(DayScreen.neighbour(november20, loaded, forward: false))
    }

    func testAnAnswerForAnotherDayIsNotShown() throws {
        let december3 = try LocalTimes.date("2026-12-03")
        let november20 = try LocalTimes.date("2026-11-20")
        XCTAssertFalse(DayScreen.shows(summary(november20, before: nil, after: december3), on: december3))
        XCTAssertTrue(DayScreen.shows(summary(december3, before: nil, after: nil), on: december3))
    }

    func testASavedDayIsShownAgainAndTodayWhenNoneWasSaved() throws {
        let today = try LocalTimes.date("2026-12-16")
        XCTAssertEqual(try LocalTimes.date("2026-03-09"), DayScreen.day(saved: "2026-03-09", today: today))
        XCTAssertEqual(today, DayScreen.day(saved: nil, today: today))
        XCTAssertEqual(today, DayScreen.day(saved: "2026-02-30", today: today))
    }

    func testTheWeekStripRunsFromMondayToSunday() throws {
        let week = DayScreen.week(try LocalTimes.date("2026-12-16"))
        XCTAssertEqual(try LocalTimes.date("2026-12-14"), week.first)
        XCTAssertEqual(try LocalTimes.date("2026-12-20"), week.last)
        XCTAssertEqual(Array(1...7), week.map(\.dayOfWeek))
    }

    func testTheWeekRunsFromMondayToSunday() throws {
        let monday = try LocalDate(year: 2026, month: 12, day: 21)
        XCTAssertTrue(Core.DayScreen.sameWeek(monday, monday.plusDays(6)))
        XCTAssertFalse(Core.DayScreen.sameWeek(monday, monday.plusDays(-1)))
    }
}
