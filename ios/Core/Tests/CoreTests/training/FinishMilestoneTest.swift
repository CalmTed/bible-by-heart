import Foundation
import XCTest

@testable import Core

final class FinishMilestoneTest: XCTestCase {
    private var count = 0

    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }
    private func at(_ text: String) throws -> Int64 { try LocalTimes.at(text, try kyiv()) }

    /// Ten verses, John 3:1–10, at level 5 since `reachedFive` when it is given.
    private func passage(_ id: String, reachedFive: Int64? = nil) throws -> Passage {
        try Passage(
            id: id, updatedAt: 1, createdAt: try at("2025-01-01T00:00"), translationId: "kjv",
            address: try Address(book: 42, startChapter: 3, startVerse: 1, endChapter: 3, endVerse: 10), text: "",
            level: reachedFive != nil ? .five : .one, levelReachedAt: reachedFive.map { [.five: $0] } ?? [:]
        )
    }

    private func test(_ session: String, _ finishedAt: Int64, seconds: Int64 = 1) -> HistoryEntry {
        count += 1
        return HistoryEntry(
            id: "h\(count)", createdAt: finishedAt, sessionId: session, passageId: "p", level: .l10,
            tries: [TestTry(startedAt: finishedAt - seconds * 1000, finishedAt: finishedAt)], question: TestQuestion(), errorCount: 0
        )
    }

    private func milestone(
        _ history: [HistoryEntry], _ passages: [Passage], session: String = "evening", now: String = "2026-12-07T20:00"
    ) throws -> Milestone? {
        let zone = try kyiv()
        // Days in a row that close a month on the day trained: thirty, from the 8th of November, once today is trained.
        let streakOn = { (days: HistoryDays, day: LocalDate) -> Streak in
            let today = days.time[day] != nil
            return Streak(today ? 30 : 29, today: today)
        }
        return try FinishSummary.milestoneOf(
            HistoryDays.of(history, zone: zone), history.filter { $0.sessionId == session }, history,
            { id in history.filter { $0.sessionId == id } }, passages, streakOn, now: try at(now), zone: zone
        )
    }

    func testTheDaysFirstSessionReachesTheStreaksMonth() throws {
        let history = [test("last week", try at("2026-11-30T10:00")), test("evening", try at("2026-12-07T19:00"))]
        XCTAssertEqual(.streakMonths(1), try milestone(history, []))
    }

    func testAMilestoneAnEarlierSessionReachedTodayIsNotThisSessions() throws {
        let morning = try at("2026-12-07T09:00")
        let history = [
            test("last week", try at("2026-11-30T10:00")), test("morning", morning), test("evening", try at("2026-12-07T19:00")),
        ]
        XCTAssertNil(try milestone(history, [try passage("p", reachedFive: morning + 1)]))
        XCTAssertEqual(.streakMonths(1), try milestone(history, [], session: "morning"))
    }

    func testASessionAfterAnotherTodayCelebratesWhatItReachedItself() throws {
        let evening = try at("2026-12-07T19:00")
        let history = [
            test("last week", try at("2026-11-30T10:00")), test("morning", try at("2026-12-07T09:00")), test("evening", evening),
        ]
        XCTAssertEqual(.versesLearned(5), try milestone(history, [try passage("p", reachedFive: evening + 1)]))
    }

    func testALaterSessionsMilestoneIsNotThisSessions() throws {
        // Yesterday's finish screen, seen again today after the evening's session closed the month.
        let history = [
            test("last week", try at("2026-11-30T10:00")), test("yesterday", try at("2026-12-06T09:00")),
            test("evening", try at("2026-12-07T19:00")),
        ]
        XCTAssertNil(try milestone(history, [], session: "yesterday"))
    }

    func testANewcomersFirstSessionIsCelebratedAndTheSecondOfThatDayIsNot() throws {
        let history = [test("morning", try at("2026-12-07T09:00")), test("evening", try at("2026-12-07T19:00"))]
        XCTAssertEqual(.firstTraining, try milestone(history, [], session: "morning"))
        XCTAssertNil(try milestone(history, [], session: "evening"))
    }

    /// A training begun three minutes before midnight, its second test finished two minutes after it.
    private func late() throws -> [HistoryEntry] {
        [
            test("last week", try at("2026-11-30T10:00")), test("late", try at("2026-12-07T23:58"), seconds: 60),
            test("late", try at("2026-12-08T00:02")),
        ]
    }

    private func shownDay(_ session: [HistoryEntry], now: String) throws -> LocalDate {
        FinishSummary.shownDay(session, now: try at(now), zone: try kyiv())
    }

    func testATrainingBegunJustBeforeMidnightCelebratesTheDayItBegan() throws {
        let late = try late()
        XCTAssertEqual(.streakMonths(1), try milestone(late, [], session: "late", now: "2026-12-08T00:03"))
        XCTAssertEqual(try LocalTimes.date("2026-12-07"), try shownDay(Array(late[1...]), now: "2026-12-08T00:03"))
        // The level its last test earned is reached on that day too.
        let learned = [try passage("p", reachedFive: try at("2026-12-08T00:02"))]
        let history = late + [test("evening", try at("2026-12-07T19:00"))]
        XCTAssertEqual(.versesLearned(5), try milestone(history, learned, session: "late", now: "2026-12-08T00:03"))
    }

    func testWhatTheDayReachedBeforeALateTrainingIsNotCelebratedAgain() throws {
        let history = try late() + [test("evening", try at("2026-12-07T19:00"))]
        XCTAssertNil(try milestone(history, [], session: "late", now: "2026-12-08T00:03"))
    }

    func testAFinishScreenSeenAgainTheNextMorningShowsThatDay() throws {
        XCTAssertEqual(try LocalTimes.date("2026-12-08"), try shownDay(Array(try late()[1...]), now: "2026-12-08T08:00"))
    }

    func testATrainingThatEndedJustBeforeMidnightIsStillShownOnItsDay() throws {
        let session = [test("evening", try at("2026-12-07T23:59"))]
        XCTAssertEqual(try LocalTimes.date("2026-12-07"), try shownDay(session, now: "2026-12-08T00:01"))
    }

    func testASessionNotInTheHistoryReachedNothing() throws {
        let history = [test("last week", try at("2026-11-30T10:00")), test("evening", try at("2026-12-07T19:00"))]
        XCTAssertNil(try milestone(history, [], session: "gone"))
    }
}
