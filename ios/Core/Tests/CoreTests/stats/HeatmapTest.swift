import Core
import XCTest

final class HeatmapTest: XCTestCase {
    func testADayNotTrainedHasNoTone() {
        XCTAssertEqual(0, Heatmap.tone(0, most: 20))
        XCTAssertEqual(0, Heatmap.tone(0, most: 0))
    }

    func testTheBiggestDayIsTheDeepestAndEveryTrainedDayIsVisible() {
        XCTAssertEqual(Heatmap.tones, Heatmap.tone(20, most: 20))
        XCTAssertEqual(1, Heatmap.tone(1, most: 20))
    }

    func testTheToneFollowsTheShareOfTheBiggestDay() {
        XCTAssertEqual(1, Heatmap.tone(5, most: 20))
        XCTAssertEqual(2, Heatmap.tone(6, most: 20))
        XCTAssertEqual(2, Heatmap.tone(10, most: 20))
        XCTAssertEqual(3, Heatmap.tone(11, most: 20))
        XCTAssertEqual(4, Heatmap.tone(16, most: 20))
    }

    func testAsManyWeeksAsFitAreShownAtMostTheWeeksLoaded() {
        // Rows of (158 − 18) / 7 = 20 points: (346 − 26) / 20 = 16 weeks.
        XCTAssertEqual(16, Heatmap.weeksShown(width: 346, height: 158))
        XCTAssertEqual(StatsSummary.heatmapWeeks, Heatmap.weeksShown(width: 5000, height: 158))
        XCTAssertEqual(0, Heatmap.weeksShown(width: 346, height: 10))
    }

    func testTheWeeksEndWithTodaysAndStartOnMondays() throws {
        // Wednesday 16 December 2026.
        let mondays = Heatmap.mondays(try LocalTimes.date("2026-12-16"), weeks: 3)
        XCTAssertEqual([try LocalTimes.date("2026-11-30"), try LocalTimes.date("2026-12-07"), try LocalTimes.date("2026-12-14")], mondays)
        XCTAssertTrue(mondays.allSatisfy { $0.dayOfWeek == 1 })
    }

    func testTheDeepestToneIsTheMostOfTheWeeksShownOnly() throws {
        let today = try LocalTimes.date("2026-12-16")
        let days = [
            DayTotal(date: try LocalTimes.date("2026-11-01"), total: 50, trained: true),
            DayTotal(date: try LocalTimes.date("2026-12-08"), total: 7, trained: true),
            DayTotal(date: today, total: 3, trained: true),
        ]
        XCTAssertEqual(7, Heatmap.most(days, today: today, weeks: 2))
        XCTAssertEqual(50, Heatmap.most(days, today: today, weeks: 10))
    }

    func testAMonthIsNamedAboveTheFirstWeekThatStartsInIt() throws {
        XCTAssertFalse(Heatmap.startsMonth(try LocalTimes.date("2026-11-30")))
        XCTAssertTrue(Heatmap.startsMonth(try LocalTimes.date("2026-12-07")))
        XCTAssertFalse(Heatmap.startsMonth(try LocalTimes.date("2026-12-14")))
    }

    func testTheCellsPopInFromTheOldestWeekAndAllSettle() {
        XCTAssertEqual(0, Heatmap.pop(0, week: 0, row: 0, weeks: 10))
        XCTAssertGreaterThan(Heatmap.pop(0.3, week: 0, row: 0, weeks: 10), Heatmap.pop(0.3, week: 9, row: 0, weeks: 10))
        XCTAssertGreaterThan(Heatmap.pop(0.3, week: 0, row: 0, weeks: 10), Heatmap.pop(0.3, week: 0, row: 6, weeks: 10))
        XCTAssertEqual(1, Heatmap.pop(1, week: 9, row: 6, weeks: 10))
        XCTAssertEqual(1, Heatmap.popScale(1), accuracy: 0.0001)
        XCTAssertGreaterThan((0..<100).map { Heatmap.popScale(Float($0) / 100) }.max() ?? 0, 1, "the cell grows past its size")
    }
}
