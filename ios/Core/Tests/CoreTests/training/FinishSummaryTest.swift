import Foundation
import XCTest

@testable import Core

final class FinishSummaryTest: XCTestCase {
    private let streak = Streak(6, today: true)

    private func john() throws -> Passage {
        try GeneratorFixtures.passage(
            "john", try Address(book: 43, startChapter: 3, startVerse: 16), text: "For God so loved the world, that he gave")
    }

    private func psalm() throws -> Passage {
        try GeneratorFixtures.passage(
            "psalm", try Address(book: 19, startChapter: 23, startVerse: 1), text: "The Lord is my shepherd; I shall not want.",
            maxLevel: .two
        )
    }

    /// A test of `passageId` in the session `sessionId`, finished at `at` after `ms` milliseconds.
    private func test(
        _ passageId: String,
        at: Int64,
        ms: Int64 = 60_000,
        sessionId: String = "now",
        errorCount: Int = 0,
        wrongWords: [WrongWord] = []
    ) -> HistoryEntry {
        HistoryEntry(
            id: "h\(passageId)\(at)", createdAt: at, sessionId: sessionId, passageId: passageId, level: .l10,
            tries: [TestTry(startedAt: at - ms, finishedAt: at)], question: TestQuestion(), errorCount: errorCount, wrongWords: wrongWords
        )
    }

    private func summary(_ history: HistoryEntry...) throws -> FinishSummary { try summaryOf(try john(), history) }

    /// The summary of the session "now" in `history`, with `john` as given.
    private func summaryOf(_ john: Passage, _ history: [HistoryEntry]) throws -> FinishSummary {
        try FinishSummary.of(
            history.filter { $0.sessionId == "now" }, [john, try psalm()], streak, GeneratorFixtures.testedElsewhere(history),
            textOf: { $0.text }, nameOf: { $0.id }
        )
    }

    private func trained(_ summary: FinishSummary, _ id: String) throws -> FinishedPassage {
        try XCTUnwrap(summary.passages.first { $0.id == id })
    }

    private func asks(_ settings: Settings, _ maxLevel: PassageLevel, askedIn: String? = nil) throws -> Bool {
        var passage = try john()
        passage.maxLevel = maxLevel
        let trained = try summaryOf(passage, [test("john", at: 1_000_000)]).passages
        return FinishSummary.asksLevelTarget(settings, trained, sessionId: "now", askedIn: askedIn)
    }

    func testHowFarLevelsRiseIsAskedOnceAfterTheFirstRise() throws {
        XCTAssertFalse(try asks(Settings(), .one), "no level rose yet")
        XCTAssertTrue(try asks(Settings(), .two))
        XCTAssertTrue(try asks(Settings(), .two, askedIn: "now"), "the same screen shown again")
        XCTAssertFalse(try asks(Settings(), .two, askedIn: "before"), "left unanswered before")
        XCTAssertFalse(try asks(Settings(levelTarget: .address), .two), "already chosen")
        XCTAssertFalse(try asks(Settings(autoLevelUp: false), .two), "levels do not rise by themselves")
    }

    func testOnlyTheSessionsTestsCountInTheOrderItsPassagesWereFirstTrained() throws {
        let summary = try summary(
            test("john", at: 5_000_000, ms: 120_000),
            test("psalm", at: 4_000_000, ms: 60_000),
            test("john", at: 6_000_000, ms: 60_000),
            test("john", at: 1_000_000, ms: 600_000, sessionId: "before")
        )
        XCTAssertEqual(["psalm", "john"], summary.passages.map(\.id))
        XCTAssertEqual(240_000, summary.timeMs)
        XCTAssertEqual(180_000, summary.passages[1].timeMs)
        XCTAssertEqual(streak, summary.streak)
    }

    func testAPassageShowsItsLevelsAfterTheSessionAndItsAddressAsNamed() throws {
        let trained = try XCTUnwrap(try summary(test("psalm", at: 1_000_000)).passages.first)
        XCTAssertEqual("psalm", trained.address)
        XCTAssertEqual(2, trained.level)
        XCTAssertEqual(2, trained.maxLevel)
    }

    func testAPassageWithAnySlipIsWorthRepeatingWithTheWordsThatSlippedInTheirOrder() throws {
        let summary = try summary(
            test(
                "john", at: 1_000_000, errorCount: 2, wrongWords: [WrongWord(index: 5, given: "earth"), WrongWord(index: 2, given: "too")]),
            test("john", at: 2_000_000, errorCount: 1, wrongWords: [WrongWord(index: 5, given: "land")]),
            test("psalm", at: 3_000_000)
        )
        let john = try trained(summary, "john")
        XCTAssertTrue(john.worthRepeating)
        XCTAssertEqual(["so", "world"], john.slippedWords)
        XCTAssertFalse(try trained(summary, "psalm").worthRepeating)
    }

    func testOnlyThePassagesThatSlippedAreToRepeatInTheOrderTrained() throws {
        let summary = try summary(test("psalm", at: 1_000_000, errorCount: 1), test("john", at: 2_000_000, errorCount: 1))
        XCTAssertEqual(["psalm", "john"], summary.toRepeat.map(\.id))
        XCTAssertTrue(try self.summary(test("psalm", at: 1_000_000), test("john", at: 2_000_000)).toRepeat.isEmpty)
    }

    func testASlipWithoutAWordStillMarksThePassageWorthRepeating() throws {
        let trained = try XCTUnwrap(try summary(test("psalm", at: 1_000_000, errorCount: 1)).passages.first)
        XCTAssertTrue(trained.worthRepeating)
        XCTAssertEqual([], trained.slippedWords)
    }

    func testAtMostAFewSlippedWordsAreShown() throws {
        let slips = (0..<8).map { WrongWord(index: $0, given: "x") }
        let trained = try XCTUnwrap(try summary(test("john", at: 1_000_000, errorCount: 8, wrongWords: slips)).passages.first)
        XCTAssertEqual(FinishSummary.slippedWordsShown, trained.slippedWords.count)
        XCTAssertEqual("For", trained.slippedWords.first)
    }

    func testASlipPastThePassagesWordsShowsNoWord() throws {
        let slips = [WrongWord(index: 40, given: "x"), WrongWord(index: -1, given: "y")]
        let trained = try XCTUnwrap(try summary(test("john", at: 1_000_000, errorCount: 2, wrongWords: slips)).passages.first)
        XCTAssertTrue(trained.worthRepeating)
        XCTAssertEqual([], trained.slippedWords)
    }

    func testAPassageNoLongerThereIsLeftOutWithItsTime() throws {
        let summary = try summary(test("gone", at: 1_000_000), test("john", at: 2_000_000))
        XCTAssertEqual(["john"], summary.passages.map(\.id))
        XCTAssertEqual(60_000, summary.timeMs)
    }

    /// John, at level two and earned level three at `reachedAt`, taken when `taken`, else offered.
    private func earned(reachedAt: Int64, taken: Bool) throws -> Passage {
        var passage = try john()
        passage.level = taken ? .three : .two
        passage.maxLevel = .three
        passage.levelUpAvailable = !taken
        passage.levelReachedAt = [.two: 10, .three: reachedAt]
        return passage
    }

    func testALevelEarnedInTheSessionIsOfferedOrSaidTakenAndOtherPassagesHaveNone() throws {
        let tests = [test("john", at: 1_000_000), test("psalm", at: 1_500_000), test("john", at: 2_000_000)]
        let offered = try summaryOf(try earned(reachedAt: 2_000_500, taken: false), tests)
        XCTAssertEqual(["john"], offered.offered.map(\.id))
        XCTAssertEqual([], offered.risen)
        XCTAssertNil(try trained(offered, "psalm").newLevel)
        let taken = try summaryOf(try earned(reachedAt: 2_000_500, taken: true), tests)
        XCTAssertEqual(["john"], taken.risen.map(\.id))
        XCTAssertEqual([], taken.offered)
    }

    func testALevelEarnedBeforeTheSessionIsNoNews() throws {
        let summary = try summaryOf(try earned(reachedAt: 500_000, taken: false), [test("john", at: 1_000_000)])
        XCTAssertNil(try trained(summary, "john").newLevel)
    }

    func testALevelEarnedInALaterSessionIsNotThisSessions() throws {
        let summary = try summaryOf(
            try earned(reachedAt: 9_000_000, taken: true),
            [test("john", at: 1_000_000), test("john", at: 8_000_000, sessionId: "later")]
        )
        XCTAssertNil(try trained(summary, "john").newLevel)
    }

    func testAnEarnedLevelPassedByInThePassageIsNotOfferedAgain() throws {
        var passedBy = try earned(reachedAt: 2_000_000, taken: false)
        passedBy.levelUpAvailable = false
        XCTAssertNil(try trained(try summaryOf(passedBy, [test("john", at: 1_000_000)]), "john").newLevel)
    }

    func testTheFirstLevelIsNeverNews() throws {
        var fresh = try john()
        fresh.levelReachedAt = [.one: 2_000_000]
        XCTAssertNil(try trained(try summaryOf(fresh, [test("john", at: 1_000_000)]), "john").newLevel)
    }

    func testAPassageWhoseRestLengthenedSaysWhenItComesNextAndOnlyThatOne() throws {
        let day: Int64 = 86_400_000
        let earlier = [
            TestOutcome(at: day, day: LocalDate(epochDay: 1), slipped: false),
            TestOutcome(at: 2 * day, day: LocalDate(epochDay: 2), slipped: false),
        ]
        let session = test("john", at: 5 * day + 1_000)
        let outcomes = ["john": earlier + [TestOutcome(at: session.createdAt, day: LocalDate(epochDay: 5), slipped: false)]]
        let summary = try FinishSummary.of(
            [session, test("psalm", at: 5 * day + 2_000)], [try john(), try psalm()], streak, GeneratorFixtures.testedElsewhere([]),
            textOf: { $0.text }, nameOf: { $0.id },
            restGrewTo: { FinishSummary.restGrewTo($0, outcomes[$0.id] ?? [], session.createdAt, session.createdAt) }
        )
        XCTAssertEqual(7, try trained(summary, "john").againInDays)
        XCTAssertNil(try trained(summary, "psalm").againInDays, "trained the first time: no rest grew")
        let ownDays = RepeatEvery.set(try john(), 2)
        XCTAssertNil(
            FinishSummary.restGrewTo(ownDays, outcomes["john"] ?? [], session.createdAt, session.createdAt),
            "the person's own days stay"
        )
    }
}
