import Core
import XCTest

final class WeekBarsTest: XCTestCase {
    func testADaysNumberIsShownWholeUnderAThousand() {
        XCTAssertEqual("0", WeekBars.number(0))
        XCTAssertEqual("999", WeekBars.number(999))
    }

    func testThousandsAreRoundedToAK() {
        XCTAssertEqual("1k", WeekBars.number(1000))
        XCTAssertEqual("1k", WeekBars.number(1499))
        XCTAssertEqual("2k", WeekBars.number(1500))
        XCTAssertEqual("12k", WeekBars.number(12_345))
    }

    func testAPressFindsTheColumnItFallsIn() {
        XCTAssertEqual(0, WeekBars.column(10, left: 10, width: 700, count: 7))
        XCTAssertEqual(0, WeekBars.column(109.9, left: 10, width: 700, count: 7))
        XCTAssertEqual(1, WeekBars.column(110, left: 10, width: 700, count: 7))
        XCTAssertEqual(6, WeekBars.column(709.9, left: 10, width: 700, count: 7))
    }

    func testAPressOutsideTheColumnsFindsNone() {
        XCTAssertNil(WeekBars.column(9.9, left: 10, width: 700, count: 7))
        XCTAssertNil(WeekBars.column(710, left: 10, width: 700, count: 7))
        XCTAssertNil(WeekBars.column(.nan, left: 10, width: 700, count: 7))
        XCTAssertNil(WeekBars.column(50, left: 10, width: 0, count: 7))
        XCTAssertNil(WeekBars.column(50, left: 10, width: 700, count: 0))
    }
}
