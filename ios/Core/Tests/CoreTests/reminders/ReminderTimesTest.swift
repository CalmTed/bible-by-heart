import Foundation
import XCTest

@testable import Core

final class ReminderTimesTest: XCTestCase {
    private typealias H = ReminderTestHistory
    private let kyiv = ReminderTestHistory.kyiv
    private let now = ReminderTestHistory.at("2026-12-08T10:00")

    func testNoRecentTrainingUsesTheFallbackTime() {
        XCTAssertEqual(ReminderTimes.fallback, ReminderTimes.usualTime([], now: now, zone: kyiv))
        XCTAssertEqual(ReminderTimes.fallback, ReminderTimes.usualTime([H.trainedAt("2026-09-01T19:32")], now: now, zone: kyiv))
    }

    func testUsualTimeIsTenMinutesBeforeTheTimeMostDaysBeginNear() throws {
        let history = ["2026-12-01T19:32", "2026-12-02T19:37", "2026-12-03T19:31", "2026-12-03T07:05"].map(H.trainedAt)
        XCTAssertEqual(try LocalTime(hour: 19, minute: 20), ReminderTimes.usualTime(history, now: now, zone: kyiv))
    }

    func testOfTimesAsCommonTheEarlierCounts() throws {
        let history = ["2026-12-01T21:02", "2026-12-02T07:40"].map(H.trainedAt)
        XCTAssertEqual(try LocalTime(hour: 7, minute: 30), ReminderTimes.usualTime(history, now: now, zone: kyiv))
    }

    func testOneLongTrainingWeighsNoMoreThanAShortOne() throws {
        let evenings = (1...5).map { H.trainedAt("2026-12-0\($0)T21:15") }
        let long = (0..<60).map { H.trainedAt(H.at("2026-12-06T13:00") + Int64($0) * 60_000) }
        XCTAssertEqual(try LocalTime(hour: 21, minute: 5), ReminderTimes.usualTime(evenings + long, now: now, zone: kyiv))
    }

    func testTheReminderMinuteIsAsOnAndroid() throws {
        var count = 0
        for testCase in try Fixtures.cases("reminder-times") {
            count += 1
            XCTAssertEqual(try? testCase.int("reminder"), ReminderTimes.reminderMinute(try testCase.ints("begun")))
        }
        XCTAssertEqual(27, count)
    }

    func testTheReminderIsBeforeATrainingAtTheStartOfAnHour() throws {
        XCTAssertEqual(
            try LocalTime(hour: 18, minute: 50), ReminderTimes.usualTime([H.trainedAt("2026-12-01T19:01")], now: now, zone: kyiv))
    }

    func testNextIsLaterTodayWhenNotTrainedYet() throws {
        XCTAssertEqual(
            H.at("2026-12-08T18:00"), ReminderTimes.next(now, zone: kyiv, trained: H.trained([]), at: try LocalTime(hour: 18, minute: 0)))
    }

    func testNextIsTomorrowWhenTodaysTimeHasPassed() throws {
        XCTAssertEqual(
            H.at("2026-12-09T08:00"), ReminderTimes.next(now, zone: kyiv, trained: H.trained([]), at: try LocalTime(hour: 8, minute: 0)))
    }

    func testNextIsNotTodayWhenTodayIsTrained() throws {
        let trained = H.trained([H.trainedAt("2026-12-08T09:00")])
        XCTAssertEqual(
            H.at("2026-12-09T18:00"), ReminderTimes.next(now, zone: kyiv, trained: trained, at: try LocalTime(hour: 18, minute: 0)))
    }

    func testNextSkipsEveryTrainedDay() throws {
        let trained = H.trained([H.trainedAt("2026-12-08T09:00"), H.trainedAt("2026-12-09T20:00")])
        XCTAssertEqual(
            H.at("2026-12-10T18:00"), ReminderTimes.next(now, zone: kyiv, trained: trained, at: try LocalTime(hour: 18, minute: 0)))
    }

    func testNextIsNilWhenEveryDayOfTheYearIsTrained() throws {
        let start = H.at("2026-12-08T12:00")
        let trained = H.trained((0...366).map { H.trainedAt(start + Int64($0) * 86_400_000) })
        XCTAssertNil(ReminderTimes.next(now, zone: kyiv, trained: trained, at: try LocalTime(hour: 18, minute: 0)))
    }
}
