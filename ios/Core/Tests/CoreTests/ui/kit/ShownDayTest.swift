import Core
import Foundation
import XCTest

final class ShownDayTest: XCTestCase {
    private let hour: Int64 = 3_600_000

    private func zone(_ id: String) throws -> TimeZone { try XCTUnwrap(TimeZone(identifier: id), id) }

    private func midnight(_ year: Int, _ month: Int, _ day: Int, _ zone: TimeZone) throws -> Int64 {
        try LocalDate(year: year, month: month, day: day).start(in: zone)
    }

    func testTheDayIsAnotherFromMidnightOn() throws {
        let kyiv = try zone("Europe/Kiev")
        let evening = try midnight(2026, 12, 20, kyiv) - 1_000
        let shown = ShownDay(at: evening, in: kyiv)
        XCTAssertEqual(try LocalDate(year: 2026, month: 12, day: 19), shown.date)
        XCTAssertEqual(1_000, shown.endsIn(evening))
        XCTAssertEqual(shown, ShownDay(at: evening + 999, in: kyiv))
        XCTAssertNotEqual(shown, ShownDay(at: evening + 1_000, in: kyiv))
    }

    func testTheDaysTheClocksChangeOnAreAnHourShorterAndLonger() throws {
        let kyiv = try zone("Europe/Kiev")
        let spring = try midnight(2026, 3, 29, kyiv)
        XCTAssertEqual(23 * hour, ShownDay(at: spring, in: kyiv).endsIn(spring))
        let autumn = try midnight(2026, 10, 25, kyiv)
        XCTAssertEqual(25 * hour, ShownDay(at: autumn, in: kyiv).endsIn(autumn))
    }

    func testADayWithNoMidnightBeginsWithItsFirstHour() throws {
        for (id, month, day) in [("America/Sao_Paulo", 11, 4), ("Asia/Beirut", 3, 25)] {
            let zone = try zone(id)
            let noon = try midnight(2018, month, day, zone) + 12 * hour
            let first = try midnight(2018, month, day, zone)
            XCTAssertEqual(try LocalDate(year: 2018, month: month, day: day), LocalDate.of(first, in: zone), id)
            XCTAssertEqual(try LocalDate(year: 2018, month: month, day: day - 1), LocalDate.of(first - 1, in: zone), id)
            XCTAssertEqual(LocalDate.of(noon, in: zone), LocalDate.of(first, in: zone), id)
            XCTAssertEqual(hour, ShownDay(at: first - hour, in: zone).endsIn(first - hour), id)
        }
    }

    func testAnotherTimeZoneIsAnotherDayToShow() throws {
        let kyiv = try zone("Europe/Kiev")
        let noon = try midnight(2026, 12, 19, kyiv) + 12 * hour
        XCTAssertNotEqual(ShownDay(at: noon, in: kyiv), ShownDay(at: noon, in: try zone("Europe/Warsaw")))
    }

    func testAnEndedDayIsLookedAtAgainAtOnce() throws {
        let kyiv = try zone("Europe/Kiev")
        let evening = try midnight(2026, 12, 20, kyiv) - hour
        XCTAssertEqual(1, ShownDay(at: evening, in: kyiv).endsIn(evening + 5 * hour))
    }
}
