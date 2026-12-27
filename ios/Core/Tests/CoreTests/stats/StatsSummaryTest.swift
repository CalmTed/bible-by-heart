import Core
import Foundation
import XCTest

final class StatsSummaryTest: XCTestCase {
    private var count = 0

    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }
    private func at(_ text: String) throws -> Int64 { try LocalTimes.at(text, try kyiv()) }

    private func passage(_ id: String, _ address: Address, _ level: PassageLevel = .one, deleted: Bool = false) throws -> Passage {
        try Passage(id: id, updatedAt: 1, deleted: deleted, createdAt: 1, translationId: "kjv", address: address, text: "", level: level)
    }

    private func passages() throws -> [Passage] {
        [
            try passage("john", try addr(42, 3, 16, 3, 18)),
            try passage("psalm", try addr(18, 23, 1, 23, 6), .three),
            try passage("romans", try addr(44, 8, 28), .three),
        ]
    }

    private func test(_ passageId: String, _ finishedAt: Int64) -> HistoryEntry {
        count += 1
        return HistoryEntry(
            id: "h\(count)", createdAt: finishedAt, sessionId: "s\(finishedAt)", passageId: passageId, level: .l10,
            tries: [TestTry(startedAt: finishedAt - 60_000, finishedAt: finishedAt)], question: TestQuestion(), errorCount: 2
        )
    }

    private func summary(_ history: [HistoryEntry] = [], _ passages: [Passage]? = nil, kept: ClosedRange<Int64>? = nil) throws
        -> StatsSummary
    {
        try StatsSummary.of(
            HistoryDays.of(history, zone: try kyiv()), [:], try passages ?? self.passages(), kept: kept,
            now: try at("2026-12-08T12:00"), zone: try kyiv(), textOf: { _ in "" }, nameOf: { $0.id }
        )
    }

    func testEveryLevelIsListedWithThePassagesSetToItNow() throws {
        XCTAssertEqual(
            [
                .one: PassageCount(1, 3), .two: PassageCount(0, 0), .three: PassageCount(2, 7), .four: PassageCount(0, 0),
                .five: PassageCount(0, 0),
            ],
            try summary().byLevel
        )
    }

    func testADeletedPassageIsInNoLevelButItsTestsStillCountTheirVerses() throws {
        let gone = try passage("gone", try addr(18, 23, 1, 23, 2), .five, deleted: true)
        let summary = try summary([test("gone", try at("2026-12-08T09:00"))], [gone])
        XCTAssertEqual(PassageCount(0, 0), summary.byLevel[.five])
        XCTAssertEqual(2, summary.days.recent.last?.total)
    }

    func testTheDaysCountTheRunTheLongestRunAndEveryDayTrained() throws {
        let history = try [
            "2026-11-01T09:00", "2026-11-02T09:00", "2026-11-03T09:00", "2026-12-07T09:00", "2026-12-08T09:00", "2026-12-08T10:00",
        ]
        .map { test("john", try at($0)) }
        let days = try summary(history).days
        XCTAssertEqual(2, days.inARow)
        XCTAssertEqual(3, days.longest)
        XCTAssertEqual(5, days.trained)
    }

    func testTheOldAppsKeptTimeCountsAsTrainedAsOnHome() throws {
        let kept = try at("2026-12-06T20:00")...at("2026-12-07T08:00")
        XCTAssertEqual(3, try summary([test("john", try at("2026-12-08T09:00"))], kept: kept).days.inARow)
    }

    func testTheHeatmapDaysRunFromAYearBackToTodayWithTheirVerses() throws {
        let history = [
            test("john", try at("2026-12-08T09:00")), test("psalm", try at("2026-12-08T10:00")), test("romans", try at("2026-12-01T10:00")),
        ]
        let recent = try summary(history).days.recent
        let today = try LocalTimes.date("2026-12-08")
        XCTAssertEqual(StatsSummary.heatmapWeeks * 7, recent.count)
        XCTAssertEqual(today, recent.last?.date)
        XCTAssertEqual(today.plusDays(-Int64(StatsSummary.heatmapWeeks * 7 - 1)), recent.first?.date)
        XCTAssertEqual(DayTotal(date: today, total: 3 + 6, trained: true), recent.last)
        XCTAssertEqual(DayTotal(date: try LocalTimes.date("2026-12-01"), total: 1, trained: true), recent[recent.count - 8])
        XCTAssertEqual(DayTotal(date: try LocalTimes.date("2026-12-07"), total: 0, trained: false), recent[recent.count - 2])
    }

    func testTimeIsWrittenAsHoursMinutesAndSeconds() {
        XCTAssertEqual("00:00:00", clockTime(0))
        XCTAssertEqual("00:00:00", clockTime(-5000))
        XCTAssertEqual("01:05:09", clockTime((3600 + 5 * 60 + 9) * 1000 + 999))
        XCTAssertEqual("100:00:00", clockTime(100 * 3600 * 1000))
    }

    func testAChangeAlwaysShowsItsSign() {
        XCTAssertEqual("+3", signed(3))
        XCTAssertEqual("+0", signed(0))
        XCTAssertEqual("-2", signed(-2))
    }
}
