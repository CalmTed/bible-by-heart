import Core
import XCTest

/// Easter and the days around it, as Android finds them.
final class EasterTest: XCTestCase {
    func testEveryYearAndDayIsAsOnAndroid() throws {
        var years = 0
        var days = 0
        for testCase in try Fixtures.cases("easter") {
            if let sunday = try? testCase.string("sunday") {
                years += 1
                XCTAssertEqual(sunday, Easter.sunday(try testCase.int("year")).description)
            } else {
                days += 1
                let name = try testCase.string("day")
                let day = LocalDate(epochDay: try testCase.int64("epochDay"))
                XCTAssertEqual(name, day.description)
                XCTAssertEqual(try testCase.bool("beforeTomb"), Easter.isBeforeTomb(day), name)
                XCTAssertEqual(try testCase.bool("inTomb"), Easter.isInTomb(day), name)
                XCTAssertEqual(try testCase.bool("red"), Easter.isRed(day), name)
                XCTAssertEqual(try testCase.bool("easterWeek"), Easter.isEasterWeek(day), name)
            }
        }
        XCTAssertEqual(201, years)
        XCTAssertEqual(76, days)
    }
}
