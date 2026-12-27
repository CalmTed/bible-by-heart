import Core
import Foundation
import XCTest

final class PassageAboutTest: XCTestCase {
    private let minute: Int64 = 60_000
    private func john318() throws -> Address { try addr(42, 3, 18) }

    private func john() throws -> Passage {
        try Passage(
            id: "john", updatedAt: 1, createdAt: 100, translationId: "kjv", address: try addr(42, 3, 16), text: "For God so loved",
            levelReachedAt: [.three: 3_000, .one: 100, .two: 2_000]
        )
    }

    private func tested(
        _ at: Int64, _ session: String, passageId: String = "john", wrongWords: [Int] = [], wrongAddresses: [Address] = []
    ) -> HistoryEntry {
        HistoryEntry(
            id: "h\(at)", createdAt: at, sessionId: session, passageId: passageId, level: .l10,
            tries: [TestTry(startedAt: at - minute, finishedAt: at)], question: TestQuestion(),
            errorCount: wrongWords.count + wrongAddresses.count,
            wrongAddresses: wrongAddresses, wrongWords: wrongWords.map { WrongWord(index: $0, given: "x") }
        )
    }

    private let utc = TimeZone(secondsFromGMT: 0) ?? .current

    private func about(_ passage: Passage, _ history: [HistoryEntry], _ passages: [Passage]) throws -> PassageAbout {
        try PassageAbout.of(passage, history, passages, zone: utc) { id in history.filter { $0.sessionId == id } }
    }

    func testATrainingBegunJustBeforeMidnightIsTheLastDayTrainedAndTheDayItsLevelWasReached() throws {
        let seventh = try LocalDate(year: 2026, month: 12, day: 7)
        let midnight = seventh.plusDays(1).start(in: utc)
        let history = [tested(midnight - minute, "late", passageId: "other"), tested(midnight + 2 * minute, "late")]
        var passage = try john()
        passage.levelReachedAt = [.two: midnight + 2 * minute]
        let about = try about(passage, history, [])
        XCTAssertEqual(seventh, about.lastTrainedDay)
        XCTAssertEqual([PassageAbout.LevelReached(.two, seventh)], about.levelsReached)
    }

    func testAPassageNeverTrainedTellsOnlyWhenItWasAddedAndItsLevels() throws {
        let about = try about(try john(), [], [])
        XCTAssertEqual(100, about.addedAt)
        XCTAssertNil(about.lastTrainedDay)
        XCTAssertEqual(0, about.sessions)
        XCTAssertEqual(0, about.timeMs)
        XCTAssertEqual([], about.slipping)
        XCTAssertNil(about.oftenMixedUpWith)
    }

    func testItCountsSessionsNotTestsAndAddsUpTheTime() throws {
        let history = [
            tested(10 * minute, "a"), tested(11 * minute, "a"), tested(50 * minute, "b"), tested(60 * minute, "c", passageId: "other"),
        ]
        let about = try about(try john(), history, [try john()])
        XCTAssertEqual(2, about.sessions)
        XCTAssertEqual(3 * minute, about.timeMs)
        XCTAssertEqual(LocalDate(epochDay: 0), about.lastTrainedDay)
    }

    func testTheLevelsReachedComeLowestFirst() throws {
        XCTAssertEqual([.one, .two, .three], try about(try john(), [], []).levelsReached.map(\.level))
    }

    func testTheWordsThatSlipAndTheAddressMixedUpComeFromTheErrors() throws {
        let history = [
            tested(10 * minute, "a", wrongWords: [2], wrongAddresses: [try john318()]),
            tested(20 * minute, "b", wrongWords: [2], wrongAddresses: [try john318()]),
        ]
        let about = try about(try john(), history, [try john()])
        XCTAssertEqual([2], about.slipping)
        XCTAssertEqual(try john318(), about.oftenMixedUpWith)
    }
}
