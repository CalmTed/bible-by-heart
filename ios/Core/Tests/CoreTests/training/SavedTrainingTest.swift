import Core
import XCTest

final class SavedTrainingTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func library() throws -> [Passage] {
        var passages: [Passage] = []
        for (i, level) in PassageLevel.allCases.prefix(5).enumerated() {
            passages.append(
                try F.passage(
                    "p\(i)", try addr(43, 3, 16 + i), text: F.longText.replacingOccurrences(of: "God", with: "God\(i)"), maxLevel: level
                ))
        }
        for i in 5...9 { passages.append(try F.passage("p\(i)", try addr(43, 4, i))) }
        return passages
    }

    private func planned(_ seed: Int, _ passages: [Passage]? = nil, developerMode: Bool = false) throws -> TrainingPlan.Session {
        try TrainingPlan.session(
            try passages ?? library(), archiveTagIds: [], historyOf: { _ in [] }, textOf: { $0.text }, languageOf: { _ in .english },
            random: SeededRandom(seed: Int32(seed)), mode: TrainingPlan.everyPassage, developerMode: developerMode
        )
    }

    private func restored(_ saved: SavedTraining, _ passages: [Passage]? = nil) throws -> TrainingPlan.Session {
        try TrainingPlan.restored(
            saved, try passages ?? library(), historyOf: { _ in [] }, textOf: { $0.text }, languageOf: { _ in .english },
            random: SeededRandom(seed: Int32(12345))
        )
    }

    private func saved(_ session: TrainingPlan.Session, _ run: TrainingRun? = nil) -> SavedTraining {
        SavedTraining.of(
            session.id, run ?? TrainingRun(session.tests), tries: [TestTry(startedAt: 1, finishedAt: 2)], tryStartedAt: 3, spent: 4,
            firstWords: "For Go"
        )
    }

    private func emptyWaiting() -> TrainingRun.Waiting {
        TrainingRun.Waiting(wrongs: [], putBack: [], typed: nil, cuts: 0, textChecked: false, warned: false, tries: [], spent: 0)
    }

    func testKeepsEveryAnswerKindAndWhereTheRunStands() throws {
        let session = try planned(0)
        let answers: [Answer] = [
            .option(2),
            .at(try addr(43, 3, 17)),
            .found(passageId: "p3"),
            .word(gap: 1, word: 7),
            .taken(typed: "For God", word: "so"),
            .typed("For God so"),
            .pasted(typed: "For"),
        ]
        let run = TrainingRun(
            session.tests, current: 1, picked: .pasted(typed: "For"), wrongs: answers, looking: 0,
            putBack: [3, 5], typed: "For God", cuts: 1, hint: 6, textChecked: true, warned: true,
            waiting: [
                1: TrainingRun.Waiting(
                    wrongs: answers, putBack: [3, 5], typed: "For God", cuts: 1, textChecked: true, warned: true,
                    tries: [TestTry(startedAt: 5, finishedAt: 6)], spent: 7
                ),
                2: emptyWaiting(),
            ]
        )
        let back = try SavedTraining.decode(saved(session, run).encode())
        XCTAssertEqual(saved(session, run), back)
        var withTests = back.run
        withTests.tests = session.tests
        XCTAssertEqual(run, withTests)
        XCTAssertEqual([TestTry(startedAt: 1, finishedAt: 2)], back.tries)
        XCTAssertEqual("For Go", back.firstWords)
    }

    func testRefusesATestWaitingBehindTheOneAsked() throws {
        let session = try planned(2)
        let text = saved(session, TrainingRun(session.tests, current: 2, waiting: [1: emptyWaiting()])).encode()
        XCTAssertThrowsError(try SavedTraining.decode(text)) { XCTAssertTrue($0 is StoredDataError) }
    }

    func testKeepsAnUnansweredRunAsNils() throws {
        let session = try planned(1)
        let back = try SavedTraining.decode(saved(session).encode())
        XCTAssertEqual(TrainingRun([]), back.run)
    }

    func testBuildsTheSameTestsAgainAtEveryLevel() throws {
        var kinds = Set<TestLevel>()
        for seed in F.seeds.prefix(40) {
            // Developer mode asks level 3 in its "in order" kind too.
            let session = try planned(seed, developerMode: true)
            let again = try restored(try SavedTraining.decode(saved(session).encode()))
            XCTAssertEqual(session.id, again.id)
            XCTAssertEqual(session.tests, again.tests)
            for test in session.tests { kinds.insert(test.planned.level) }
        }
        XCTAssertEqual(Set(TestLevel.allCases), kinds)
    }

    func testKeepsATestAskedAgainAtAnotherLevelAndThePerfectRun() throws {
        let session = try planned(2)
        let first = try XCTUnwrap(session.tests.first)
        var asked = try session.again(first, .three)
        asked.standing = LevelStanding(passage: first.standing.passage, perfectRun: 2)
        let run = TrainingRun(session.tests).replace(asked)
        let again = try restored(try SavedTraining.decode(saved(session, run).encode()))
        XCTAssertEqual(run.tests, again.tests)
        XCTAssertEqual(2, again.tests.first?.standing.perfectRun)
    }

    func testFailsWhenAPassageIsGone() throws {
        let session = try planned(3)
        let gone = session.tests.first?.planned.passageId
        let left = try library().filter { $0.id != gone }
        XCTAssertThrowsError(try restored(saved(session), left)) { XCTAssertTrue($0 is InvalidValue) }
    }

    func testRefusesTextThatIsNotASavedSession() {
        XCTAssertThrowsError(try SavedTraining.decode("{\"sessionId\":\"x\"}")) { XCTAssertTrue($0 is StoredDataError) }
    }
}
