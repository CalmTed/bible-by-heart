import Foundation
import XCTest

@testable import Core

/// A text that speaks of lunch or night comes only in its hours, judged by the time the reminder
/// shows, not the time it is set.
final class ReminderTextsTest: XCTestCase {
    private let count = 9
    private let night = 4
    private let lunch = 7

    private func time(_ hour: Int, _ minute: Int) throws -> LocalTime { try LocalTime(hour: hour, minute: minute) }

    func testTheLunchTextComesOnlyFromNoonToOne() throws {
        XCTAssertTrue(ReminderTexts.allowed(count, try time(12, 0)).contains(lunch))
        XCTAssertTrue(ReminderTexts.allowed(count, try time(12, 59)).contains(lunch))
        for at in [try time(11, 59), try time(13, 0), try time(8, 0), try time(23, 0)] {
            XCTAssertFalse(ReminderTexts.allowed(count, at).contains(lunch), "lunch at \(at)")
        }
    }

    func testTheNightTextComesOnlyFromTenInTheEveningToThree() throws {
        for at in [try time(22, 0), try time(23, 59), try time(0, 0), try time(2, 59)] {
            XCTAssertTrue(ReminderTexts.allowed(count, at).contains(night), "night at \(at)")
        }
        for at in [try time(21, 59), try time(3, 0), try time(12, 30), try time(8, 0)] {
            XCTAssertFalse(ReminderTexts.allowed(count, at).contains(night), "night at \(at)")
        }
    }

    func testTheOtherTextsComeAtAnyHour() throws {
        for hour in 0..<24 {
            let allowed = ReminderTexts.allowed(count, try time(hour, 30))
            for text in 0..<count where text != lunch && text != night { XCTAssertTrue(allowed.contains(text)) }
        }
    }

    func testAReminderSetInTheMorningForTheNightMayTakeTheNightText() {
        let zone = ReminderTestHistory.kyiv
        let showsAt = ReminderTestHistory.at("2026-12-08T23:15")
        var random = SystemRandomNumberGenerator()
        let picked = Set((0..<500).map { _ in ReminderTexts.pick(count, showingAt: showsAt, in: zone, using: &random) })
        XCTAssertTrue(picked.contains(night))
        XCTAssertFalse(picked.contains(lunch))
    }

    func testAReminderThatShowsInTheMorningNeverTakesATimedText() {
        let zone = ReminderTestHistory.kyiv
        let showsAt = ReminderTestHistory.at("2026-12-09T08:00")
        var random = SystemRandomNumberGenerator()
        for _ in 0..<500 {
            let picked = ReminderTexts.pick(count, showingAt: showsAt, in: zone, using: &random)
            XCTAssertTrue(picked != lunch && picked != night)
        }
    }
}
