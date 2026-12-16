import Core
import Foundation
import XCTest

final class HomeSummaryTest: XCTestCase {
    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }

    private func at(_ text: String, _ zone: TimeZone? = nil) throws -> Int64 { try LocalTimes.at(text, try zone ?? kyiv()) }

    private func test(_ finishedAt: Int64) -> HistoryEntry {
        HistoryEntry(
            id: "h\(finishedAt)", createdAt: finishedAt, sessionId: "s", passageId: "p", level: .l10,
            tries: [TestTry(startedAt: finishedAt - 1000, finishedAt: finishedAt)], question: TestQuestion(), errorCount: 0
        )
    }

    private func summary(
        _ history: HistoryEntry...,
        now: Int64? = nil,
        zone: TimeZone? = nil,
        copiedAt: Int64? = nil,
        movedAt: Int64? = nil
    ) throws -> HomeSummary {
        let zone = try zone ?? kyiv()
        return HomeSummary.of(
            HistoryDays.of(history, zone: zone), hasPassages: true, copiedAt: copiedAt, movedAt: movedAt,
            now: try now ?? at("2026-12-06T09:00"), zone: zone
        )
    }

    func testDaysTrainedUpToTodayAreInARowAndTodayIsMarked() throws {
        let home = try summary(test(try at("2026-12-05T20:00")), test(try at("2026-12-06T08:00")))
        XCTAssertEqual(Streak(2, today: true), home.streak)
    }

    func testBeforeTodaysTrainingTheRowUpToYesterdayStillCountsButTodayIsNotMarked() throws {
        let home = try summary(test(try at("2026-12-04T20:00")), test(try at("2026-12-05T20:00")))
        XCTAssertEqual(Streak(2, today: false), home.streak)
    }

    func testTodayIsTheDayWhereThePhoneIsNow() throws {
        // 23:30 in Kyiv is already the next day in Tokyo.
        let tokyo = try LocalTimes.zone("Asia/Tokyo")
        let late = test(try at("2026-12-05T23:30"))
        let now = try at("2026-12-06T09:00", tokyo)
        XCTAssertFalse(try summary(late, now: now, zone: try kyiv()).streak.today)
        XCTAssertTrue(try summary(late, now: now, zone: tokyo).streak.today)
    }

    func testTimeKeptFromTheOldAppsDailyCopyCountsAsTrained() throws {
        let home = try summary(
            test(try at("2026-12-04T20:00")), copiedAt: try at("2026-12-05T10:00"), movedAt: try at("2026-12-06T08:00")
        )
        XCTAssertEqual(Streak(3, today: true), home.streak)
        XCTAssertEqual(Streak(1, today: false), try summary(test(try at("2026-12-05T20:00"))).streak)
    }

    func testACopyWithoutAMoveKeepsNothing() throws {
        XCTAssertEqual(Streak(0, today: false), try summary(copiedAt: try at("2026-12-05T10:00")).streak)
    }

    func testWhetherThereArePassagesIsPassedOn() throws {
        XCTAssertFalse(HomeSummary.of(.empty, hasPassages: false, copiedAt: nil, movedAt: nil, now: 0, zone: try kyiv()).hasPassages)
        XCTAssertTrue(HomeSummary.of(.empty, hasPassages: true, copiedAt: nil, movedAt: nil, now: 0, zone: try kyiv()).hasPassages)
    }
}
