import Core
import Foundation
import XCTest

final class AppTotalsTest: XCTestCase {
    private let minute: Int64 = 60_000
    private var count = 0

    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }
    private func newYork() throws -> TimeZone { try LocalTimes.zone("America/New_York") }
    private func at(_ text: String, _ zone: TimeZone? = nil) throws -> Int64 { try LocalTimes.at(text, try zone ?? kyiv()) }
    private func now() throws -> Int64 { try at("2026-12-06T12:00") }

    private func passage(
        _ id: String,
        _ address: Address? = nil,
        createdAt: Int64? = nil,
        reached: [PassageLevel: Int64] = [:],
        translationId: String? = "kjv",
        deleted: Bool = false
    ) throws -> Passage {
        try Passage(
            id: id, updatedAt: 1, deleted: deleted, createdAt: try createdAt ?? at("2026-01-01T00:00"), translationId: translationId,
            address: try address ?? addr(42, 3, 16, 3, 18), text: "", levelReachedAt: reached
        )
    }

    private func test(_ finishedAt: Int64, _ minutes: Int64 = 1, _ session: String = "s", moreTries: [Int64] = []) -> HistoryEntry {
        let tries =
            [TestTry(startedAt: finishedAt - minutes * minute, finishedAt: finishedAt)]
            + moreTries.map { TestTry(startedAt: finishedAt, finishedAt: finishedAt + $0 * minute) }
        count += 1
        return HistoryEntry(
            id: "h\(count)", createdAt: tries[tries.count - 1].finishedAt, sessionId: session, passageId: "john", level: .l10,
            tries: tries, question: TestQuestion(), errorCount: 4
        )
    }

    private func totals(_ history: [HistoryEntry] = [], passages: [Passage] = [], now: Int64? = nil, zone: TimeZone? = nil) throws
        -> AppTotals
    {
        let zone = try zone ?? kyiv()
        return AppTotals.of(HistoryDays.of(history, zone: zone), passages, now: try now ?? self.now(), zone: zone)
    }

    func testNoTrainingIsAllZeros() throws {
        let totals = try totals()
        XCTAssertEqual(0, totals.timeMs)
        XCTAssertEqual(0, totals.sessions)
        XCTAssertEqual(Average(0, nil), totals.dayAverage)
        XCTAssertEqual(0, totals.score)
        XCTAssertEqual(0, totals.scoreChange)
    }

    func testTimeAddsUpEveryTryOfEveryTest() throws {
        let totals = try totals([test(try at("2026-12-01T09:00"), 2, "a", moreTries: [3]), test(try at("2026-12-01T10:00"), 5, "b")])
        XCTAssertEqual(10 * minute, totals.timeMs)
    }

    func testSessionsAreCountedOnce() throws {
        let totals = try totals([
            test(try at("2026-12-01T09:00"), 2, "a"), test(try at("2026-12-01T09:05"), 4, "a"), test(try at("2026-12-02T09:00"), 3, "b"),
        ])
        XCTAssertEqual(2, totals.sessions)
    }

    func testTheDayAverageSkipsTheDaysNotTrained() throws {
        // Ten minutes on 1 December, twenty on the 5th: fifteen a day, not thirty over five days.
        let totals = try totals([test(try at("2026-12-01T09:00"), 10), test(try at("2026-12-05T09:00"), 20)])
        XCTAssertEqual(15 * minute, totals.dayAverage.ms)
    }

    func testTheChangeComparesTheAverageNowWithTheAverageBeforeThisMonth() throws {
        // Before December: 10 a day; now (10 + 10 + 40) / 3 = 20 a day: (20 − 10) / 10, twice as much.
        let totals = try totals([
            test(try at("2026-11-20T09:00"), 10), test(try at("2026-11-21T09:00"), 10), test(try at("2026-12-02T09:00"), 40),
        ])
        XCTAssertEqual(Average(20 * minute, 100), totals.dayAverage)
    }

    func testAMonthBelowTheAverageGivesANegativeChange() throws {
        let totals = try totals([test(try at("2026-11-20T09:00"), 30), test(try at("2026-12-02T09:00"), 10)])
        XCTAssertEqual(Average(20 * minute, -33), totals.dayAverage)
    }

    func testWithNothingBeforeThisMonthNoChangeShows() throws {
        XCTAssertNil(try totals([test(try at("2026-12-02T09:00"), 10)]).dayAverage.changePercent)
    }

    func testALateEveningCountsForThatEveningInThePersonsZone() throws {
        // 23:30 in New York is already the next day in Kyiv: two tests on one New York day, two days in Kyiv.
        let history = [test(try at("2026-12-02T09:00", try newYork()), 10), test(try at("2026-12-02T23:30", try newYork()), 10)]
        XCTAssertEqual(20 * minute, try totals(history, zone: try newYork()).dayAverage.ms)
        XCTAssertEqual(10 * minute, try totals(history, zone: try kyiv()).dayAverage.ms)
    }

    func testATestCountsForTheDayItsLastTryFinished() throws {
        // Started on 30 November, finished just after midnight on 1 December: it is this month's.
        let late = test(try at("2026-11-30T23:50"), 5, "s", moreTries: [20])
        XCTAssertNil(try totals([late]).dayAverage.changePercent)
    }

    func testTheScoreIsTheVersesTimesTheLevelsClimbed() throws {
        let john = try passage("john", reached: [.two: try at("2026-02-01T00:00"), .three: try at("2026-03-01T00:00")])
        let psalm = try passage("psalm", try addr(18, 23, 1), reached: [.five: try at("2026-04-01T00:00")])
        let fresh = try passage("fresh", try addr(1, 1, 1))
        // John 3:16-18 at level 3: 3 × 2 × 2; Psalm 23:1 at level 5: 1 × 4 × 2; a passage at level 1 adds nothing.
        XCTAssertEqual(12 + 8, try totals(passages: [john, psalm, fresh]).score)
    }

    func testTheScoreCountsVersesInThePassagesOwnNumbering() throws {
        // Daniel 3:1-4:1 is 31 verses in the KJV and 101 in the Synodal.
        let reached: [PassageLevel: Int64] = [.two: try at("2026-02-01T00:00")]
        let kjv = try passage("kjv", try addr(26, 3, 1, 4, 1), reached: reached)
        let synodal = try passage("syn", try addr(26, 3, 1, 4, 1), reached: reached, translationId: "rus-syn")
        XCTAssertEqual(31 * 2 + 101 * 2, try totals(passages: [kjv, synodal]).score)
    }

    func testTheScoreChangeIsWhatTheLastMonthAdded() throws {
        let john = try passage("john", reached: [.two: try at("2026-10-01T00:00"), .four: try at("2026-11-20T00:00")])
        // A month before 6 December noon is 6 November noon: John was at level 2 then.
        let added = try passage(
            "added", try addr(18, 23, 1), createdAt: try at("2026-11-10T00:00"), reached: [.two: try at("2026-11-11T00:00")]
        )
        let totals = try totals(passages: [john, added])
        XCTAssertEqual(3 * 3 * 2 + 1 * 2, totals.score)
        XCTAssertEqual(totals.score - 3 * 1 * 2, totals.scoreChange)
    }

    func testAMonthBackFromTheThirtyFirstEndsOnTheLastDayOfTheShorterMonth() throws {
        let reached = try passage("john", reached: [.two: try at("2026-11-30T18:00")])
        // A month before 31 December noon is 30 November noon, before the level was reached.
        XCTAssertEqual(6, try totals(passages: [reached], now: try at("2026-12-31T12:00")).scoreChange)
        // A month before 30 December 20:00 is 30 November 20:00, after it.
        XCTAssertEqual(0, try totals(passages: [reached], now: try at("2026-12-30T20:00")).scoreChange)
    }

    func testADeletedPassageLeavesTheScoreButItsTestsStillCount() throws {
        let gone = try passage("john", reached: [.three: try at("2026-02-01T00:00")], deleted: true)
        let totals = try totals([test(try at("2026-12-02T09:00"), 10)], passages: [gone])
        XCTAssertEqual(0, totals.score)
        XCTAssertEqual(10 * minute, totals.timeMs)
    }

    func testLevelsReachedLaterThanNowDoNotCount() throws {
        let ahead = try passage("john", reached: [.two: try at("2026-12-07T00:00")])
        XCTAssertEqual(0, try totals(passages: [ahead]).score)
    }
}
