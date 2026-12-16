import Core
import Foundation
import XCTest

final class StatsRecordsTest: XCTestCase {
    private let minute: Int64 = 60_000
    private var count = 0

    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }
    private func at(_ text: String) throws -> Int64 { try LocalTimes.at(text, try kyiv()) }

    private func passage(_ id: String, _ reached: [PassageLevel: Int64] = [:], deleted: Bool = false) throws -> Passage {
        try Passage(
            id: id, updatedAt: 1, deleted: deleted, createdAt: try at("2025-01-01T00:00"), translationId: "kjv",
            address: try addr(42, 3, 1, 3, 10), text: "", level: reached.keys.max() ?? .one, levelReachedAt: reached
        )
    }

    private func test(_ passageId: String, _ finishedAt: Int64, minutes: Int64 = 1) -> HistoryEntry {
        count += 1
        return HistoryEntry(
            id: "h\(count)", createdAt: finishedAt, sessionId: "s\(finishedAt)", passageId: passageId, level: .l10,
            tries: [TestTry(startedAt: finishedAt - minutes * minute, finishedAt: finishedAt)], question: TestQuestion(), errorCount: 3
        )
    }

    private func records(_ history: [HistoryEntry] = [], _ passages: [Passage] = [], streak: Streak = Streak(0, today: false)) throws
        -> StatsRecords
    {
        StatsRecords.of(HistoryDays.of(history, zone: try kyiv()), passages, streak, now: try at("2026-12-08T12:00"), zone: try kyiv()) {
            $0.id
        }
    }

    func testTheRecordsShowTheWayToTheNextMilestoneOfEachKind() throws {
        let learned = try at("2026-12-01T10:00")
        let passages = try (1...3).map { try passage("p\($0)", [.five: learned]) }
        let history = [test("p1", try at("2026-12-07T09:00"), minutes: 90)]
        XCTAssertEqual(
            [
                Milestone.Progress(.streakDays(10), amount: 2, target: 10),
                Milestone.Progress(.versesLearned(50), amount: 30, target: 50),
                Milestone.Progress(.passagesLearned(5), amount: 3, target: 5),
                Milestone.Progress(.trainingHours(5), amount: 90 * minute, target: 5 * 60 * minute),
                Milestone.Progress(.repetitions(100), amount: 1, target: 100),
            ],
            try records(history, passages, streak: Streak(2, today: false)).milestones
        )
    }

    func testRecentLevelUpsAreNewestFirstAndLeaveOutLevelOneDeletedAndFuture() throws {
        let passages = [
            try passage("john", [.one: try at("2026-12-01T10:00"), .two: try at("2026-12-05T10:00")]),
            try passage("psalm", [.five: try at("2026-12-07T10:00")]),
            try passage("gone", [.four: try at("2026-12-07T11:00")], deleted: true),
            try passage("romans", [.three: try at("2026-12-02T10:00")]),
            try passage("later", [.two: try at("2026-12-09T10:00")]),
            try passage("isaiah", [.two: try at("2026-11-20T10:00")]),
        ]
        let ups = try records([], passages).recentLevelUps
        XCTAssertEqual(["psalm", "john", "romans"], ups.map(\.name))
        XCTAssertEqual([.five, .two, .three], ups.map(\.level))
        XCTAssertEqual(try LocalTimes.date("2026-12-07"), ups.first?.day)
    }
}
