import Core
import Foundation
import XCTest

final class DaySummaryTest: XCTestCase {
    private let minute: Int64 = 60_000
    private var count = 0

    private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }
    private func at(_ text: String) throws -> Int64 { try LocalTimes.at(text, try kyiv()) }
    private func date(_ text: String) throws -> LocalDate { try LocalTimes.date(text) }

    /// John 3:16–18 (three verses) unless another address is given.
    private func passage(_ id: String, _ address: Address? = nil, reached: [PassageLevel: Int64] = [:], deleted: Bool = false) throws
        -> Passage
    {
        try Passage(
            id: id, updatedAt: 1, deleted: deleted, createdAt: try at("2026-01-01T00:00"), translationId: "kjv",
            address: try address ?? addr(42, 3, 16, 3, 18), text: "For God so loved the world, that he gave",
            level: reached.keys.max() ?? .one, levelReachedAt: reached
        )
    }

    private func test(
        _ finishedAt: String,
        passageId: String = "john",
        session: String = "s1",
        level: TestLevel = .l10,
        minutes: Int64 = 1,
        wrongWords: [WrongWord] = [],
        errorCount: Int? = nil
    ) throws -> HistoryEntry {
        let end = try at(finishedAt)
        count += 1
        return HistoryEntry(
            id: "h\(count)", createdAt: end, sessionId: session, passageId: passageId, level: level,
            tries: [TestTry(startedAt: end - minutes * minute, finishedAt: end)], question: TestQuestion(),
            errorCount: errorCount ?? wrongWords.count, wrongWords: wrongWords
        )
    }

    private func summary(_ history: [HistoryEntry], _ passages: [Passage], day: String = "2026-12-03") throws -> DaySummary {
        try DaySummary.of(
            HistoryDays.of(history, zone: try kyiv()), history, sessionOf: { id in history.filter { $0.sessionId == id } },
            testedElsewhere: GeneratorFixtures.testedElsewhere(history), passages, try date(day), zone: try kyiv(),
            now: try at("2026-12-31T00:00"), textOf: \.text, nameOf: \.id
        )
    }

    func testTheDaysNumbersCountItsOwnTestsOnly() throws {
        let passages = [
            try passage("john", reached: [.two: try at("2026-12-03T20:00"), .three: try at("2026-12-04T09:00")]),
            try passage("psalm", try addr(19, 23, 1)),
        ]
        let history = [
            try test("2026-12-02T23:50", minutes: 30),
            try test("2026-12-03T09:00", minutes: 2),
            try test("2026-12-03T09:05", passageId: "psalm", minutes: 3),
            try test("2026-12-03T21:00", session: "s2", minutes: 4),
            try test("2026-12-04T00:10", session: "s2", minutes: 20),
        ]
        let summary = try summary(history, passages)
        XCTAssertEqual(9 * minute, summary.timeMs)
        XCTAssertEqual(2, summary.sessions.count)
        // John's three verses were tested twice, the psalm's one once.
        XCTAssertEqual(7, summary.verses)
        // At the day's end John had reached level 2, not yet 3: 3 verses × (2 − 1) × 2.
        XCTAssertEqual(6, summary.score)
    }

    func testATrainingBegunJustBeforeMidnightIsWholeOnTheDayItBeganWithWhatItReached() throws {
        let reached = try at("2026-12-04T00:04")
        let passages = [try passage("john", reached: [.five: reached]), try passage("acts", reached: [.five: reached])]
        let history = [
            try test("2026-12-02T09:00", session: "a"),
            try test("2026-12-03T23:59", session: "late", minutes: 3),
            try test("2026-12-04T00:04", session: "late", level: .l40),
        ]
        let third = try summary(history, passages)
        XCTAssertEqual(1, third.sessions.count)
        XCTAssertEqual([nil, 5], third.sessions.first?.tests.map(\.newLevel))
        XCTAssertEqual([.versesLearned(5)], third.milestones)
        // Both passages stand at level 5 at the day's end: 2 × 3 verses × (5 − 1) × 2.
        XCTAssertEqual(48, third.score)
        let fourth = try summary(history, passages, day: "2026-12-04")
        XCTAssertTrue(fourth.sessions.isEmpty)
        XCTAssertEqual(0, fourth.inARow)
        XCTAssertEqual([], fourth.milestones)
    }

    func testSessionsRunFromTheirFirstStartToTheirLastFinishInTheOrderTaken() throws {
        let history = [
            try test("2026-12-03T21:00", session: "evening", minutes: 5),
            try test("2026-12-03T09:00", session: "morning", minutes: 2),
            try test("2026-12-03T09:10", passageId: "psalm", session: "morning", minutes: 3),
        ]
        let summary = try summary(history, [try passage("john"), try passage("psalm")])
        XCTAssertEqual([try at("2026-12-03T08:58"), try at("2026-12-03T20:55")], summary.sessions.map(\.startedAt))
        XCTAssertEqual([try at("2026-12-03T09:10"), try at("2026-12-03T21:00")], summary.sessions.map(\.finishedAt))
        XCTAssertEqual(["john", "psalm"], summary.sessions.first?.tests.map(\.address))
    }

    func testALevelReachedInASessionShowsOnItsLastTestAtTheLevelBelow() throws {
        let john = try passage("john", reached: [.two: try at("2026-12-03T09:11")])
        let history = [try test("2026-12-03T09:00", level: .l10), try test("2026-12-03T09:10", level: .l11)]
        let tests = try summary(history, [john]).sessions.flatMap(\.tests)
        XCTAssertEqual([1, 1], tests.map(\.level))
        XCTAssertEqual([nil, 2], tests.map(\.newLevel))
    }

    func testALevelReachedInAnotherSessionIsNotShown() throws {
        let john = try passage("john", reached: [.two: try at("2026-12-03T21:00")])
        let history = [try test("2026-12-03T09:00", session: "morning"), try test("2026-12-03T20:59", session: "evening")]
        let sessions = try summary(history, [john]).sessions
        XCTAssertEqual([nil], sessions.first?.tests.map(\.newLevel))
        XCTAssertEqual([2], sessions.last?.tests.map(\.newLevel))
    }

    func testASlipMarksItsTestWithTheWordsThatSlippedAndNoCount() throws {
        let history = [
            try test(
                "2026-12-03T09:00",
                wrongWords: [WrongWord(index: 5, given: "word"), WrongWord(index: 3, given: "x"), WrongWord(index: 5, given: "worl")]),
            try test("2026-12-03T09:05", errorCount: 2),
            try test("2026-12-03T09:10"),
        ]
        let tests = try summary(history, [try passage("john")]).sessions.flatMap(\.tests)
        XCTAssertEqual([true, true, false], tests.map(\.slipped))
        XCTAssertEqual(["loved", "world"], tests.first?.slippedWords)
        XCTAssertEqual([], tests[1].slippedWords)
    }

    func testADeletedPassageKeepsItsCardAndAMissingOneOnlyItsTime() throws {
        let history = [
            try test("2026-12-03T09:00", passageId: "gone", minutes: 2), try test("2026-12-03T09:05", passageId: "lost", minutes: 3),
        ]
        let summary = try summary(history, [try passage("gone", deleted: true)])
        XCTAssertEqual(["gone"], summary.sessions.flatMap(\.tests).map(\.address))
        XCTAssertEqual(5 * minute, summary.timeMs)
        XCTAssertEqual(3, summary.verses)
        XCTAssertEqual(0, summary.score)
    }

    func testTheNearestDaysTrainedAroundTheDayAreKnown() throws {
        let history = [try test("2026-11-20T09:00"), try test("2026-12-03T09:00"), try test("2026-12-10T09:00")]
        let summary = try summary(history, [try passage("john")])
        XCTAssertEqual(try date("2026-11-20"), summary.dayBefore)
        XCTAssertEqual(try date("2026-12-10"), summary.dayAfter)
        XCTAssertNil(try self.summary(history, [try passage("john")], day: "2026-11-20").dayBefore)
    }

    func testADayNotTrainedHasNoSessions() throws {
        let summary = try summary([try test("2026-12-01T09:00")], [try passage("john")], day: "2026-12-02")
        XCTAssertEqual([], summary.sessions)
        XCTAssertEqual(0, summary.timeMs)
        XCTAssertNotNil(summary.dayBefore)
    }

    func testTheRunInARowEndsOnTheDayAndIsZeroOnADayNotTrained() throws {
        let history = try ["2026-12-01T09:00", "2026-12-02T09:00", "2026-12-03T09:00", "2026-12-05T09:00"].map { try test($0) }
        let passages = [try passage("john")]
        XCTAssertEqual(3, try summary(history, passages, day: "2026-12-03").inARow)
        XCTAssertEqual(1, try summary(history, passages, day: "2026-12-05").inARow)
        XCTAssertEqual(0, try summary(history, passages, day: "2026-12-04").inARow)
    }

    func testTheWeekHoldsTrainedDaysFromMondayToSundayOnly() throws {
        let history = try ["2026-11-29T09:00", "2026-11-30T09:00", "2026-12-03T09:00", "2026-12-06T09:00", "2026-12-07T09:00"]
            .map { try test($0) }
        let week = try summary(history, [try passage("john")]).trainedWeek
        XCTAssertEqual(Set([try date("2026-11-30"), try date("2026-12-03"), try date("2026-12-06")]), week)
    }

    func testTheMilestonesReachedOnTheDayAreShownOnItAndNoRecordIs() throws {
        let reached = try at("2026-12-03T09:11")
        let passages = [
            try passage("john", reached: [.five: reached]),
            try passage("acts", reached: [.five: reached]),
            try passage("later", reached: [.five: try at("2026-12-04T09:00")]),
        ]
        let history = [
            try test("2026-12-02T09:00", session: "a", minutes: 5),
            try test("2026-12-03T09:00", session: "b", minutes: 50),
            try test("2026-12-04T09:00", session: "c", minutes: 1),
        ]
        XCTAssertEqual([.versesLearned(5)], try summary(history, passages).milestones)
        XCTAssertEqual([.firstTraining], try summary(history, passages, day: "2026-12-02").milestones)
        XCTAssertEqual([], try summary(history, passages, day: "2026-12-04").milestones)
    }

    func testASessionNamesThePartOfTheDayItStartedIn() throws {
        let history = [try test("2026-12-03T09:00", session: "morning"), try test("2026-12-03T21:00", session: "evening")]
        XCTAssertEqual([.morning, .evening], try summary(history, [try passage("john")]).sessions.map(\.part))
    }

    func testTheDayPartChangesAtFiveTwelveSeventeenAndTwentyTwo() throws {
        XCTAssertEqual(.night, DayPart.of(try at("2026-12-03T04:59"), zone: try kyiv()))
        XCTAssertEqual(.morning, DayPart.of(try at("2026-12-03T05:00"), zone: try kyiv()))
        XCTAssertEqual(.afternoon, DayPart.of(try at("2026-12-03T12:00"), zone: try kyiv()))
        XCTAssertEqual(.evening, DayPart.of(try at("2026-12-03T17:00"), zone: try kyiv()))
        XCTAssertEqual(.night, DayPart.of(try at("2026-12-03T22:00"), zone: try kyiv()))
    }

    func testTheDaysSlippedPassagesAreToRepeatEachOnceAndOnlyThoseThatSlipped() throws {
        let history = [
            try test("2026-12-03T09:00", passageId: "john", session: "a", errorCount: 1),
            try test("2026-12-03T21:00", passageId: "john", session: "b", errorCount: 2),
            try test("2026-12-03T09:10", passageId: "psalm", session: "a"),
            try test("2026-12-03T09:20", passageId: "acts", session: "a", errorCount: 1),
        ]
        let passages = [try passage("john"), try passage("psalm"), try passage("acts")]
        XCTAssertEqual(
            [DayRepeat(passageId: "john", address: "john"), DayRepeat(passageId: "acts", address: "acts")],
            try summary(history, passages).toRepeat
        )
        XCTAssertEqual([], try summary(history, passages, day: "2026-12-04").toRepeat)
    }

    func testADeletedPassageThatSlippedIsNotToRepeatButKeepsItsCard() throws {
        let summary = try summary([try test("2026-12-03T09:00", passageId: "gone", errorCount: 1)], [try passage("gone", deleted: true)])
        XCTAssertEqual(["gone"], summary.sessions.flatMap(\.tests).map(\.address))
        XCTAssertEqual([], summary.toRepeat)
    }

    func testADayNamesThePassagesThatRose() throws {
        let john = try passage("john", reached: [.two: try at("2026-12-03T09:11")])
        let risen = [try test("2026-12-03T09:00", level: .l10), try test("2026-12-03T09:10", level: .l11)]
        XCTAssertEqual(["john"], try summary(risen, [john]).risen.map(\.passageId))
        XCTAssertEqual([2], try summary(risen, [john]).risen.map(\.newLevel))
        XCTAssertEqual([], try summary([try test("2026-12-03T09:00")], [try passage("john")]).risen.map(\.passageId))
    }
}
