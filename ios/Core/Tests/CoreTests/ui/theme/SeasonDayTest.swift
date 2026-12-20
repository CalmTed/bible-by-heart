import Core
import XCTest

final class SeasonDayTest: XCTestCase {
    @MainActor
    func testADaySetByHandStandsForTodayUntilItIsForgotten() throws {
        let day = try LocalTimes.date("2027-03-26")
        SeasonDay.tried = day
        XCTAssertEqual(day, SeasonDay.get())
        SeasonDay.tried = nil
        XCTAssertEqual(LocalDate.of(Storage.systemClock(), in: .current), SeasonDay.get())
    }

    func testOnlyARealDateWrittenInFullIsRead() throws {
        XCTAssertEqual(try LocalTimes.date("2027-03-26"), SeasonDay.parse("2027-03-26"))
        for text in ["", "2027-02-29", "2027-3-26", "26.03.2027", "-0001-03-26", "tomorrow"] {
            XCTAssertNil(SeasonDay.parse(text), text)
        }
    }
}
