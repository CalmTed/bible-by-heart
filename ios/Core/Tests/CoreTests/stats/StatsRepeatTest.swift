import Core
import Foundation
import XCTest

final class StatsRepeatTest: XCTestCase {
    private let text = "In the beginning God created the heaven and the earth"
    private var count = 0

    private func at(_ text: String) throws -> Int64 { try LocalTimes.at(text, try LocalTimes.kyiv()) }

    private func passage(_ id: String, deleted: Bool = false) throws -> Passage {
        try Passage(
            id: id, updatedAt: 1, deleted: deleted, createdAt: try at("2025-01-01T00:00"), translationId: "kjv",
            address: try addr(1, 1, 1, 1, 9), text: text
        )
    }

    private func test(_ passageId: String, _ sessionId: String, _ finishedAt: String, slips: [Int] = []) throws -> HistoryEntry {
        count += 1
        let end = try at(finishedAt)
        return HistoryEntry(
            id: "h\(count)", createdAt: end, sessionId: sessionId, passageId: passageId, level: .l10,
            tries: [TestTry(startedAt: end - 60_000, finishedAt: end)], question: TestQuestion(),
            errorCount: slips.count, wrongWords: slips.map { WrongWord(index: $0, given: "x") }
        )
    }

    private func repeated(_ history: [HistoryEntry], _ passages: [Passage]) -> [RepeatPassage] {
        StatsRepeat.of(latestSessions(history), passages, textOf: \.text, nameOf: \.id)
    }

    /// Each passage's tests of the session it was last trained in, as the history store reads them.
    private func latestSessions(_ history: [HistoryEntry]) -> [String: [HistoryEntry]] {
        Dictionary(grouping: history, by: \.passageId).mapValues { tests in
            let newest = tests.max { $0.createdAt < $1.createdAt }
            return tests.filter { $0.sessionId == newest?.sessionId }
        }
    }

    func testAPassageWhoseLastSessionSlippedIsWorthRepeating() throws {
        let history = [try test("a", "s1", "2026-12-07T09:00", slips: [2, 4])]
        XCTAssertEqual(
            [RepeatPassage(id: "a", address: "a", slippedWords: ["beginning", "created"], last: try at("2026-12-07T09:00"))],
            repeated(history, [try passage("a")])
        )
    }

    func testAPassageCleanInItsLastSessionIsNotWorthRepeatingEvenIfItSlippedBefore() throws {
        let history = [try test("a", "s1", "2026-12-01T09:00", slips: [0]), try test("a", "s2", "2026-12-07T09:00")]
        XCTAssertEqual([], repeated(history, [try passage("a")]))
    }

    func testAnySlipInTheLastSessionCountsEvenWhenAnotherTestOfItWasClean() throws {
        let history = [try test("a", "s1", "2026-12-07T09:00"), try test("a", "s1", "2026-12-07T09:10", slips: [2])]
        XCTAssertEqual(["a"], repeated(history, [try passage("a")]).map(\.id))
    }

    func testDeletedPassagesAndPassagesNeverTrainedAreLeftOut() throws {
        let history = [try test("gone", "s1", "2026-12-07T09:00", slips: [0])]
        XCTAssertEqual([], repeated(history, [try passage("gone", deleted: true), try passage("new")]))
    }

    func testTheLatestPassageComesFirstWhenTheSameShareOfItsWordsSlipped() throws {
        let history = [try test("older", "s1", "2026-12-01T09:00", slips: [0]), try test("newer", "s2", "2026-12-07T09:00", slips: [0])]
        XCTAssertEqual(["newer", "older"], repeated(history, [try passage("older"), try passage("newer")]).map(\.id))
    }

    func testTheWeakestPassageComesFirstEvenWhenItsSlipIsOlder() throws {
        let history = [
            try test("heavy", "s1", "2026-12-01T09:00", slips: [0, 1, 2]), try test("light", "s2", "2026-12-07T09:00", slips: [0]),
        ]
        XCTAssertEqual(["heavy", "light"], repeated(history, [try passage("heavy"), try passage("light")]).map(\.id))
    }

    func testOnlyTheTenWeakestArePassagesWorthRepeating() throws {
        let passages = try (0..<12).map { try passage("p\($0)") }
        let history = try (0..<12).map { try test("p\($0)", "s\($0)", "2026-12-01T09:00", slips: Array(0...$0)) }
        let listed = repeated(history, passages)
        XCTAssertEqual(10, listed.count)
        XCTAssertEqual((2...11).reversed().map { "p\($0)" }, listed.map(\.id))
    }
}
