import Core
import XCTest

final class LocalTimeTest: XCTestCase {
    func testATimeIsWrittenAsAndroidWritesIt() throws {
        XCTAssertEqual("08:00", try LocalTime(hour: 8, minute: 0).description)
        XCTAssertEqual("19:30", try LocalTime(hour: 19, minute: 30).description)
        XCTAssertEqual("07:05:09", try LocalTime(hour: 7, minute: 5, second: 9).description)
        XCTAssertEqual("08:00", ReminderTimes.fallback.description)
    }

    func testATimeReadsBackFromWhatIsWritten() throws {
        for time in [try LocalTime(hour: 0, minute: 0), try LocalTime(hour: 23, minute: 59, second: 59), try LocalTime(hour: 7, minute: 5)]
        {
            XCTAssertEqual(time, LocalTime.parse(time.description))
        }
    }

    func testTextThatIsNoTimeReadsAsNothing() throws {
        for text in ["", "8:00", "08:0", "24:00", "08:60", "08:00:60", "08-00", "08:00:00:00", "٠٨:٠٠"] {
            XCTAssertNil(LocalTime.parse(text), text)
        }
        XCTAssertThrowsError(try LocalTime(hour: 24, minute: 0))
    }
}
