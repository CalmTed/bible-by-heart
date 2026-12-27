import Core
import XCTest

final class HomeDaysTest: XCTestCase {
    private func week(_ totals: Int?...) throws -> HomeDays {
        let monday = try LocalTimes.date("2026-11-30")
        return HomeDays(
            form: .week,
            days: totals.enumerated().map { i, total in DayTotal(date: monday.plusDays(Int64(i)), total: total ?? 0, trained: total != nil)
            },
            metric: .verses,
            today: monday.plusDays(6)
        )
    }

    /// The days shown on a Wednesday after `inARow` days trained up to it, a minute each.
    private func after(_ inARow: Int) throws -> HomeDays {
        let today = try LocalTimes.date("2026-12-09")
        let time = Dictionary(uniqueKeysWithValues: (0..<inARow).map { (today.plusDays(-Int64($0)), Int64(60_000)) })
        let history = HistoryDays(time: time, testCounts: [:], sessionsByDay: [:], sessions: 0, testsFrom: nil, tests: [:])
        return try HomeDays.of(history, [], .minutes, today: today)
    }

    func testTheDaysShownAddUp() throws {
        XCTAssertEqual(12, try week(3, nil, 9, nil, nil, nil, 0).total)
    }

    func testADayCountsAsTrainedWhenItHasTestsEvenWithNothingToAdd() throws {
        XCTAssertEqual(3, try week(3, nil, 9, nil, nil, nil, 0).daysTrained)
    }

    func testEachFormShowsItsWholeWeeksUpToThisOne() throws {
        for (inARow, form) in [(3, DaysForm.week), (20, .month), (60, .months)] {
            let shown = try after(inARow)
            XCTAssertEqual(form, shown.form)
            XCTAssertEqual(form.weeks * 7, shown.days.count)
            XCTAssertEqual(try LocalTimes.date("2026-12-13"), shown.days.last?.date)
        }
    }

    func testWhatIsCountedFollowsTheMetricAsked() throws {
        XCTAssertEqual(20, try after(20).total)
    }
}
