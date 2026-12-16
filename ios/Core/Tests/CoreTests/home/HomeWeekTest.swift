import Core
import XCTest

final class HomeWeekTest: XCTestCase {
    private func week(_ totals: Int?...) throws -> HomeWeek {
        let monday = try LocalTimes.date("2026-11-30")
        return HomeWeek(
            days: totals.enumerated().map { i, total in DayTotal(date: monday.plusDays(Int64(i)), total: total ?? 0, trained: total != nil)
            },
            metric: .verses,
            today: monday.plusDays(6)
        )
    }

    func testTheWeekAddsUpEveryDay() throws {
        XCTAssertEqual(12, try week(3, nil, 9, nil, nil, nil, 0).total)
    }

    func testADayCountsAsTrainedWhenItHasTestsEvenWithNothingToAdd() throws {
        XCTAssertEqual(3, try week(3, nil, 9, nil, nil, nil, 0).daysTrained)
    }
}
