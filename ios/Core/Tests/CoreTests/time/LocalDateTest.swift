import Core
import Foundation
import XCTest

final class LocalDateTest: XCTestCase {
    func testDaysCountFrom1970AsAndroidCountsThem() throws {
        XCTAssertEqual(0, try LocalDate(year: 1970, month: 1, day: 1).epochDay)
        XCTAssertEqual(-1, try LocalDate(year: 1969, month: 12, day: 31).epochDay)
        XCTAssertEqual(11_016, try LocalDate(year: 2000, month: 2, day: 29).epochDay)
        XCTAssertEqual(20_532, try LocalDate(year: 2026, month: 3, day: 20).epochDay)
        XCTAssertEqual(-365_243_219_162, LocalDate.min.epochDay)
    }

    func testADateReadsBackFromItsDay() throws {
        for epochDay in stride(from: Int64(-800_000), through: 800_000, by: 997) {
            let date = LocalDate(epochDay: epochDay)
            XCTAssertEqual(date, try LocalDate(year: date.year, month: date.month, day: date.day))
        }
        XCTAssertEqual("2026-03-20", try LocalDate(year: 2026, month: 3, day: 20).description)
    }

    func testMonthsLaterKeepTheDayOrTakeTheMonthsLast() throws {
        XCTAssertEqual(try LocalDate(year: 2026, month: 12, day: 8), try LocalDate(year: 2026, month: 11, day: 8).plusMonths(1))
        XCTAssertEqual(try LocalDate(year: 2027, month: 2, day: 28), try LocalDate(year: 2027, month: 1, day: 31).plusMonths(1))
        XCTAssertEqual(try LocalDate(year: 2028, month: 2, day: 29), try LocalDate(year: 2027, month: 11, day: 30).plusMonths(3))
        XCTAssertEqual(try LocalDate(year: 2026, month: 12, day: 8), try LocalDate(year: 2023, month: 12, day: 8).plusMonths(36))
        XCTAssertEqual(try LocalDate(year: 2025, month: 12, day: 31), try LocalDate(year: 2026, month: 1, day: 31).plusMonths(-1))
    }

    func testADayAMonthDoesNotHaveIsRefused() {
        XCTAssertThrowsError(try LocalDate(year: 2026, month: 2, day: 29))
        XCTAssertThrowsError(try LocalDate(year: 1900, month: 2, day: 29))
        XCTAssertThrowsError(try LocalDate(year: 2026, month: 13, day: 1))
        XCTAssertNoThrow(try LocalDate(year: 2000, month: 2, day: 29))
    }

    func testAnInstantFallsOnTheDateOfItsZone() throws {
        let kyiv = try XCTUnwrap(TimeZone(identifier: "Europe/Kyiv"))
        let newYork = try XCTUnwrap(TimeZone(identifier: "America/New_York"))
        let evening = try LocalDate(year: 2026, month: 3, day: 28).start(in: kyiv) + 23 * 3_600_000
        XCTAssertEqual(try LocalDate(year: 2026, month: 3, day: 28), LocalDate.of(evening, in: kyiv))
        XCTAssertEqual(try LocalDate(year: 2026, month: 3, day: 28), LocalDate.of(evening, in: newYork))
        XCTAssertEqual(try LocalDate(year: 2026, month: 3, day: 29), LocalDate.of(evening + 3_600_000, in: kyiv))
        // The day the clocks go forward lasts 23 hours.
        let shortDay = try LocalDate(year: 2026, month: 3, day: 29).start(in: kyiv)
        XCTAssertEqual(try LocalDate(year: 2026, month: 3, day: 29), LocalDate.of(shortDay + 22 * 3_600_000, in: kyiv))
        XCTAssertEqual(try LocalDate(year: 2026, month: 3, day: 30), LocalDate.of(shortDay + 23 * 3_600_000, in: kyiv))
        XCTAssertEqual(LocalDate(epochDay: -1), LocalDate.of(-1, in: try XCTUnwrap(TimeZone(identifier: "UTC"))))
    }

    func testADayStartsAtItsMidnightAcrossADaylightSavingChange() throws {
        let kyiv = try XCTUnwrap(TimeZone(identifier: "Europe/Kyiv"))
        // Kyiv moves its clocks forward on the night into 29 March 2026: that day lasts 23 hours.
        let day = try LocalDate(year: 2026, month: 3, day: 29)
        XCTAssertEqual(23 * 3_600_000, day.plusDays(1).start(in: kyiv) - day.start(in: kyiv))
        XCTAssertEqual(day, LocalDate.of(day.start(in: kyiv), in: kyiv))
        XCTAssertEqual(day.plusDays(-1), LocalDate.of(day.start(in: kyiv) - 1, in: kyiv))
    }
}
