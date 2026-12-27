import Core
import Foundation
import XCTest

final class TrainedDaysTest: XCTestCase {
    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }
    private func newYork() throws -> TimeZone { try LocalTimes.zone("America/New_York") }
    private func today() throws -> LocalDate { try LocalTimes.date("2026-12-06") }

    private func at(_ text: String, _ zone: TimeZone? = nil) throws -> Int64 { try LocalTimes.at(text, try zone ?? kyiv()) }

    private func test(_ finishedAt: Int64...) -> HistoryEntry {
        let last = finishedAt.last ?? 0
        return HistoryEntry(
            id: "h\(last)", createdAt: last, sessionId: "s", passageId: "p", level: .l10,
            tries: finishedAt.map { TestTry(startedAt: $0 - 1000, finishedAt: $0) }, question: TestQuestion(), errorCount: 0
        )
    }

    private func days(_ history: HistoryEntry..., zone: TimeZone? = nil, kept: ClosedRange<Int64>? = nil) throws -> TrainedDays {
        let zone = try zone ?? kyiv()
        return TrainedDays.of(HistoryDays.of(history, zone: zone), zone, kept: kept)
    }

    func testNoHistoryHasNoStreak() throws {
        XCTAssertEqual(Streak(0, today: false), try days().streak(try today()))
        XCTAssertEqual(0, try days().bestRun()?.days ?? 0)
    }

    func testDaysInARowEndingTodayAreTheStreak() throws {
        let trained = try days(
            test(try at("2026-12-04T09:00")), test(try at("2026-12-05T22:00")),
            test(try at("2026-12-06T07:00")), test(try at("2026-12-06T08:00"))
        )
        XCTAssertEqual(Streak(3, today: true), trained.streak(try today()))
    }

    func testAStreakEndingYesterdayIsStillAlive() throws {
        let trained = try days(test(try at("2026-12-04T09:00")), test(try at("2026-12-05T09:00")))
        XCTAssertEqual(Streak(2, today: false), trained.streak(try today()))
    }

    func testAWholeMissedDayEndsTheStreak() throws {
        let trained = try days(test(try at("2026-12-03T09:00")), test(try at("2026-12-04T09:00")))
        XCTAssertEqual(Streak(0, today: false), trained.streak(try today()))
    }

    func testAGapBeforeTheStreakIsNotCounted() throws {
        let trained = try days(test(try at("2026-12-01T09:00")), test(try at("2026-12-05T09:00")), test(try at("2026-12-06T09:00")))
        XCTAssertEqual(Streak(2, today: true), trained.streak(try today()))
    }

    func testATestCountsForTheDayItsLastTryFinished() throws {
        let trained = try days(test(try at("2026-12-05T23:50"), try at("2026-12-06T00:01")))
        XCTAssertEqual(Streak(1, today: true), trained.streak(try today()))
    }

    func testAnEveningTestWestOfGreenwichCountsForThatEvening() throws {
        // 20:00 in New York is already the next day in UTC.
        let zone = try newYork()
        let trained = try days(test(try at("2026-12-05T20:00", zone)), test(try at("2026-12-06T20:00", zone)), zone: zone)
        XCTAssertEqual(Streak(2, today: true), trained.streak(try today()))
    }

    func testTheSameMomentIsADifferentDayInAnotherZone() throws {
        let moment = try at("2026-12-06T01:00")
        XCTAssertEqual(Streak(1, today: true), try days(test(moment)).streak(try today()))
        XCTAssertEqual(Streak(1, today: false), try days(test(moment), zone: try newYork()).streak(try today()))
    }

    func testDaysAroundTheSpringClockChangeStayInARow() throws {
        // 29 March 2026 lasts 23 hours in Kyiv.
        let trained = try days(
            test(try at("2026-03-28T23:30")), test(try at("2026-03-29T00:10")),
            test(try at("2026-03-30T00:05")), test(try at("2026-03-30T23:50"))
        )
        XCTAssertEqual(Streak(3, today: true), trained.streak(try LocalTimes.date("2026-03-30")))
    }

    func testDaysAroundTheAutumnClockChangeStayInARow() throws {
        // 25 October 2026 lasts 25 hours in Kyiv.
        let trained = try days(test(try at("2026-10-24T23:50")), test(try at("2026-10-25T23:50")), test(try at("2026-10-26T00:05")))
        XCTAssertEqual(Streak(3, today: true), trained.streak(try LocalTimes.date("2026-10-26")))
    }

    func testTheBestStreakIsTheLongestRunAnywhere() throws {
        let trained = try days(
            test(try at("2026-11-01T09:00")), test(try at("2026-11-02T09:00")), test(try at("2026-11-03T09:00")),
            test(try at("2026-11-04T09:00")), test(try at("2026-11-10T09:00")),
            test(try at("2026-12-05T09:00")), test(try at("2026-12-06T09:00"))
        )
        XCTAssertEqual(4, trained.bestRun()?.days)
        XCTAssertEqual(Streak(2, today: true), trained.streak(try today()))
    }

    func testTheBestRunEndsOnItsLastDay() throws {
        let trained = try days(
            test(try at("2026-11-01T09:00")), test(try at("2026-11-02T09:00")),
            test(try at("2026-12-01T09:00")), test(try at("2026-12-02T09:00")), test(try at("2026-12-03T09:00"))
        )
        XCTAssertEqual(Run(3, last: try LocalTimes.date("2026-12-03")), trained.bestRun())
        XCTAssertNil(try days().bestRun())
    }

    func testTheBestStreakOfOneDayIsOne() throws {
        XCTAssertEqual(1, try days(test(try at("2026-11-01T09:00")), test(try at("2026-11-03T09:00"))).bestRun()?.days)
    }

    func testTheBestStreakRunsAcrossTheYearsEnd() throws {
        let trained = try days(test(try at("2025-12-31T12:00")), test(try at("2026-01-01T12:00")), test(try at("2026-01-02T12:00")))
        XCTAssertEqual(3, trained.bestRun()?.days)
    }

    func testTheTimeKeptAfterAMoveFromTheCopyJoinsTheStreak() throws {
        // Trained on the 3rd, the copy was made on the 4th at noon and is kept until noon on the 5th.
        let kept = OldAppCopy.keptSpan(copiedAt: try at("2026-12-04T12:00"), movedAt: try at("2026-12-06T08:00"))
        XCTAssertEqual(Streak(3, today: false), try days(test(try at("2026-12-03T09:00")), kept: kept).streak(try today()))
        let trainedToday = try days(test(try at("2026-12-03T09:00")), test(try at("2026-12-06T09:00")), kept: kept)
        XCTAssertEqual(Streak(4, today: true), trainedToday.streak(try today()))
        XCTAssertEqual(4, trainedToday.bestRun()?.days)
    }

    func testTheKeptTimeCountsEveryDayItTouches() throws {
        let kept = OldAppCopy.keptSpan(copiedAt: try at("2026-12-04T23:00"), movedAt: try at("2026-12-06T08:00"))
        XCTAssertEqual(Streak(2, today: false), try days(kept: kept).streak(try today()))
    }

    func testTheKeptTimeEndsAtTheMove() throws {
        let kept = OldAppCopy.keptSpan(copiedAt: try at("2026-12-05T10:00"), movedAt: try at("2026-12-05T10:30"))
        XCTAssertEqual(Streak(1, today: false), try days(kept: kept).streak(try today()))
    }
}
