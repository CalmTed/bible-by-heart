import Foundation
import XCTest

@testable import Core

final class ReminderPlanTest: XCTestCase {
    private typealias H = ReminderTestHistory
    private let kyiv = ReminderTestHistory.kyiv
    private let now = ReminderTestHistory.at("2026-12-08T10:00")

    private func plan(_ settings: Settings, _ history: [HistoryEntry]) -> Int64? {
        ReminderPlan.next(settings, H.trained(history), history, now: now, zone: kyiv)
    }

    private func settings(smart: Bool = true, at: LocalTime = ReminderTimes.fallback, on: Bool = true) -> Settings {
        var settings = Settings()
        settings.reminders = on
        settings.smartReminderTime = smart
        settings.reminderTime = at
        return settings
    }

    func testNoReminderWhileRemindersAreOff() {
        XCTAssertNil(plan(settings(on: false), []))
    }

    func testWithoutHistoryTheReminderIsTomorrowAtTheFallbackTime() {
        XCTAssertEqual(H.at("2026-12-09T08:00"), plan(settings(), []))
    }

    func testTrainingTodayMovesTheReminderToTomorrowAtTheUsualTime() {
        XCTAssertEqual(H.at("2026-12-09T08:50"), plan(settings(), [H.trainedAt("2026-12-08T09:00")]))
    }

    func testWithTheUsualTimeOffTheSetTimeIsUsed() throws {
        let set = settings(smart: false, at: try LocalTime(hour: 19, minute: 30))
        XCTAssertEqual(H.at("2026-12-09T19:30"), plan(set, [H.trainedAt("2026-12-08T09:00")]))
    }

    func testWithTheUsualTimeOnTheSetTimeIsIgnored() throws {
        XCTAssertEqual(H.at("2026-12-09T08:00"), plan(settings(smart: true, at: try LocalTime(hour: 19, minute: 30)), []))
    }

    func testWithTheUsualTimeOffATrainedDayIsSkipped() throws {
        let set = settings(smart: false, at: try LocalTime(hour: 19, minute: 30))
        XCTAssertEqual(H.at("2026-12-10T19:30"), plan(set, [H.trainedAt("2026-12-08T09:00"), H.trainedAt("2026-12-09T08:00")]))
    }

    func testTheRemindersAheadComeOneADayOnTheDaysNotTrained() throws {
        let set = settings(smart: false, at: try LocalTime(hour: 19, minute: 30))
        let history = [H.trainedAt("2026-12-09T08:00")]
        XCTAssertEqual(
            ["2026-12-08T19:30", "2026-12-10T19:30", "2026-12-11T19:30"].map(H.at),
            ReminderPlan.upcoming(set, H.trained(history), history, now: now, zone: kyiv, count: 3))
        XCTAssertEqual([], ReminderPlan.upcoming(settings(on: false), H.trained([]), [], now: now, zone: kyiv, count: 3))
    }
}
