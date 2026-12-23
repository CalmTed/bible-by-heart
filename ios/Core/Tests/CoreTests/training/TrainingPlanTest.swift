import Core
import XCTest

final class TrainingPlanTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func john(_ maxLevel: PassageLevel = .one) throws -> Passage { try F.passage("john", try addr(42, 3, 16), maxLevel: maxLevel) }
    private func romans() throws -> Passage { try F.passage("romans", try addr(44, 5, 8)) }

    private func session(
        _ passages: [Passage],
        archiveTagIds: Set<String> = [],
        history: [HistoryEntry] = [],
        textOf: @escaping (Passage) -> String = { $0.text },
        seed: Int = 0,
        mode: TrainMode = TrainingPlan.everyPassage,
        developerMode: Bool = false
    ) throws -> TrainingPlan.Session {
        try TrainingPlan.session(
            passages, archiveTagIds: archiveTagIds, historyOf: { _ in history }, textOf: textOf, languageOf: { _ in .english },
            random: SeededRandom(seed: Int32(seed)), mode: mode, developerMode: developerMode
        )
    }

    private func tests(
        _ passages: [Passage], archiveTagIds: Set<String> = [], textOf: @escaping (Passage) -> String = { $0.text }, seed: Int = 0
    ) throws -> [AskedTest] {
        try session(passages, archiveTagIds: archiveTagIds, textOf: textOf, seed: seed).tests
    }

    private func these(_ ids: [String], _ passages: [Passage], seed: Int = 0) throws -> TrainingPlan.Session {
        try TrainingPlan.these(
            ids, passages, historyOf: { _ in [] }, textOf: { $0.text }, languageOf: { _ in .english },
            random: SeededRandom(seed: Int32(seed))
        )
    }

    private func single(_ passages: [Passage]) throws -> AskedTest {
        let asked = try tests(passages)
        XCTAssertEqual(1, asked.count)
        return try XCTUnwrap(asked.first)
    }

    func testAsksEveryPassageOnceAtLevelOne() throws {
        let asked = try tests([try john(), try romans()])
        XCTAssertEqual(["john", "romans"], Set(asked.map(\.planned.passageId)))
        XCTAssertEqual(2, asked.count)
        XCTAssertTrue(asked.allSatisfy { $0.planned.level == .l10 || $0.planned.level == .l11 })
    }

    func testAsksAPassageAtLevelTwoByPlacingItsText() throws {
        let asked = try single([try john(.two)])
        XCTAssertEqual(.l20, asked.planned.level)
        XCTAssertEqual(try addr(42, 3, 16), asked.place?.address)
        XCTAssertEqual("Text of john. It has two sentences.", asked.prompt)
    }

    func testAsksAPassageAtLevelFiveByTypingItAndCheckingIt() throws {
        let asked = try single([try john(.five)])
        XCTAssertEqual(.l50, asked.planned.level)
        XCTAssertEqual(true, asked.typing?.checked)
        XCTAssertTrue((asked.typing?.row("Te") ?? []).isEmpty)
    }

    func testAsksAPassageAtLevelFourByTypingIt() throws {
        let asked = try single([try john(.four)])
        XCTAssertEqual(.l40, asked.planned.level)
        XCTAssertTrue(["Text of john. It has two sentences.", "Text of john.", "It has two sentences."].contains(asked.typing?.text ?? ""))
        XCTAssertEqual("John 3:16", asked.prompt)
    }

    func testAsksAPassageAtLevelThreeByPuttingWordsBackThenPlacingIt() throws {
        let asked = try single([try john(.three)])
        XCTAssertEqual(.l30, asked.planned.level)
        XCTAssertEqual("Text of john. It has two sentences.", asked.prompt)
        XCTAssertEqual(["Text", "of", "john.", "It", "has", "two", "sentences."], asked.gaps?.words)
        XCTAssertEqual(asked.planned.question.missingWords, asked.gaps?.missing)
        XCTAssertEqual(try addr(42, 3, 16), asked.place?.address)
    }

    func testAsksBothKindsOfLevelTwoWhenTheLibraryOffersEnoughText() throws {
        let library = try (1...5).map { try F.passage("p\($0)", try addr(0, 1, $0), maxLevel: .two) }
        let asked = try F.seeds.prefix(20).flatMap { try tests(library, seed: $0) }
        XCTAssertEqual([.l20, .l21], Set(asked.map(\.planned.level)))
        for test in asked where test.planned.level == .l21 {
            XCTAssertEqual(Set(library.map(\.id)), test.firstWords.map { Set($0.passages.map(\.passageId)) })
            XCTAssertEqual("Text of \(test.planned.passageId). It has two sentences.", test.rightOption)
        }
    }

    func testAsksBothKindsOfLevelOneWhenTheLibraryOffersEnoughText() throws {
        let library = try (1...5).map { try F.passage("p\($0)", try addr(0, 1, $0)) }
        let levels = Set(try F.seeds.prefix(20).flatMap { try tests(library, seed: $0).map(\.planned.level) })
        XCTAssertEqual([.l10, .l11], levels)
    }

    func testChoosingTextNeverOffersAPassageWithoutText() throws {
        let library =
            try (1...4).map { try F.passage("p\($0)", try addr(0, 1, $0)) } + [try F.passage("textless", try addr(0, 1, 9), text: "")]
        for seed in F.seeds.prefix(50) {
            for asked in try tests(library, seed: seed) where asked.planned.level == .l11 {
                XCTAssertFalse(asked.planned.question.passageOptionIds.contains("textless"))
                XCTAssertTrue(asked.options.allSatisfy { !$0.isEmpty })
            }
        }
    }

    func testEachTestCarriesItsPassageStandingFromTheHistory() throws {
        let history = [F.entry("john", 1), F.entry("john", 2), F.entry("romans", 3, errorCount: 1)]
        let john = try john()
        let romans = try romans()
        let asked = try session([john, romans], history: history).tests
        var standings: [String: LevelStanding] = [:]
        for test in asked { standings[test.planned.passageId] = test.standing }
        XCTAssertEqual(LevelStanding(passage: john, perfectRun: 2), standings["john"])
        XCTAssertEqual(LevelStanding(passage: romans, perfectRun: 0), standings["romans"])
    }

    func testLeavesOutArchivedDeletedAndTextlessPassages() throws {
        var archived = try F.passage("archived", try addr(0, 1, 1))
        archived.tagIds = ["archive"]
        let deleted = try F.passage("deleted", try addr(0, 1, 2), deleted: true)
        let textless = try F.passage("textless", try addr(0, 1, 3), text: "")
        let asked = try tests([try john(), archived, deleted, textless], archiveTagIds: ["archive"])
        XCTAssertEqual(["john"], asked.map(\.planned.passageId))
    }

    func testTakesTextFromWhereItIsKept() throws {
        let esv = try F.passage("esv", try addr(42, 3, 16), text: "")
        let asked = try tests([esv], textOf: { _ in "For God so loved the world." })
        XCTAssertEqual(["For God so loved the world."], asked.map(\.prompt))
    }

    func testTakesAtMostOneSessionLength() throws {
        let many = try (1...(TrainMode.defaultSessionLength + 5)).map { try F.passage("p\($0)", try addr(0, 1, $0)) }
        XCTAssertEqual(TrainMode.defaultSessionLength, try tests(many).count)
    }

    func testOrderIsLeftToChance() throws {
        let many = try (1...8).map { try F.passage("p\($0)", try addr(0, 1, $0)) }
        let orders = Set(try F.seeds.prefix(20).map { try tests(many, seed: $0).map(\.planned.passageId) })
        XCTAssertGreaterThan(orders.count, 1)
    }

    func testAsksATestAgainAtAnotherLevelForTheSamePassageAndStanding() throws {
        let library = try (1...5).map { try F.passage("p\($0)", try addr(0, 1, $0), maxLevel: .two) }
        let session = try session(library)
        let test = try XCTUnwrap(session.tests.first)
        let lower = try session.again(test, .one)
        XCTAssertEqual(test.planned.passageId, lower.planned.passageId)
        XCTAssertEqual(.one, lower.level)
        XCTAssertEqual(test.standing, lower.standing)
        XCTAssertEqual(.two, try session.again(lower, .two).level)
    }

    func testATestCanBeAskedAgainAtTheTopLevel() throws {
        let session = try session([try john(), try romans()])
        XCTAssertEqual(.five, try session.again(try XCTUnwrap(session.tests.first), .five).level)
    }

    func testAModeTestingAtALevelAsksEveryPassageThere() throws {
        var atThree = TrainingPlan.everyPassage
        atThree.testAsLevel = .three
        let asked = try session([try john(), try romans()], mode: atThree, developerMode: true).tests
        XCTAssertEqual([.three, .three], asked.map(\.level))
    }

    func testLevelThreeAsksItsInOrderKindOnlyInDeveloperMode() throws {
        let atThree = try john(.three)
        func levels(_ developerMode: Bool) throws -> Set<TestLevel> {
            Set(try (0..<40).flatMap { try session([atThree], seed: $0, developerMode: developerMode).tests.map(\.planned.level) })
        }
        XCTAssertEqual([.l30], try levels(false))
        XCTAssertEqual([.l30, .l32], try levels(true))
        let chosen = Set(try (0..<40).flatMap { try these(["john"], [atThree], seed: $0).tests.map(\.planned.level) })
        XCTAssertEqual([.l30], chosen)
    }

    func testAsksLevelThreeInOrderByPuttingEveryPhraseBackThenPlacingIt() throws {
        let atThree = try john(.three)
        var found: AskedTest?
        for seed in 0..<40 {
            let test = try session([atThree], seed: seed, developerMode: true).tests.first
            if test?.planned.level == .l32 {
                found = test
                break
            }
        }
        let asked = try XCTUnwrap(found)
        let gaps = try XCTUnwrap(asked.gaps)
        XCTAssertTrue(asked.inOrder)
        XCTAssertEqual(["Text of john.", "It has", "two sentences."], gaps.order.map(gaps.text))
        XCTAssertEqual(Array(0...6), gaps.words.indices.filter { gaps.gapOf($0) != nil })
        XCTAssertEqual(try addr(42, 3, 16), asked.place?.address)
    }

    func testAModeTakesOnlyThePassagesItsFiltersLetThrough() throws {
        var tagged = try john()
        tagged.tagIds = ["psalms"]
        var mode = TrainingPlan.everyPassage
        mode.includeTagIds = ["psalms"]
        let asked = try session([tagged, try romans()], mode: mode).tests
        XCTAssertEqual(["john"], asked.map(\.planned.passageId))
    }

    func testASessionOfOnePassageAsksItSeveralTimesArchivedOrNot() throws {
        var archived = try john()
        archived.tagIds = ["archive"]
        let session = try these(["john"], [archived, try romans()])
        XCTAssertEqual(Array(repeating: "john", count: TrainingPlan.fewestChosenTests), session.tests.map(\.planned.passageId))
    }

    func testASessionOfChosenPassagesAsksThemInRoundsUntilEnoughAreAsked() throws {
        let library = [try john(), try romans(), try F.passage("psalm", try addr(18, 23, 1))]
        func asked(_ ids: String...) throws -> [String] { try these(ids, library).tests.map(\.planned.passageId) }
        XCTAssertEqual(["romans", "john", "romans", "john"], try asked("romans", "john"))
        let typed = [try john(.four), try F.passage("psalm", try addr(18, 23, 1), maxLevel: .four)]
        XCTAssertEqual(["psalm", "john", "psalm", "john"], try these(["psalm", "john"], typed).tests.map(\.planned.passageId))
        XCTAssertEqual(["john", "john", "john"], try asked("gone", "john", "john"))
    }

    func testRepeatingPassagesAsksEachOneInBothKinds() throws {
        let library = try (1...6).map { try F.passage("p\($0)", try addr(0, 1, $0)) }
        for count in 1...4 {
            var kinds: [String: Set<TestLevel>] = [:]
            for asked in try these(library.prefix(count).map(\.id), library).tests {
                kinds[asked.planned.passageId, default: []].insert(asked.planned.level)
            }
            XCTAssertEqual(Array(repeating: [.l10, .l11], count: count), Array(kinds.values))
        }
    }

    func testASessionAsksTheTwoKindsEvenly() throws {
        let library = try (1...10).map { try F.passage("p\($0)", try addr(0, 1, $0)) }
        for seed in F.seeds.prefix(20) {
            let levels = try tests(library, seed: seed).map(\.planned.level)
            XCTAssertEqual(levels.count / 2, levels.filter { $0 == .l10 }.count)
        }
    }

    func testASessionOfAPassageGoneOrWithoutTextAsksNothing() throws {
        let textless = try F.passage("textless", try addr(0, 1, 3), text: "")
        XCTAssertTrue(try these(["gone"], [try john()]).tests.isEmpty)
        XCTAssertTrue(try these(["textless"], [textless]).tests.isEmpty)
    }

    func testASteppedBackPassageIsAskedAtItsNewLevelWithNoRun() throws {
        let atThree = try john(.three)
        let session = try session([atThree, try romans()])
        let back = try session.steppedBack(SessionLevels.stepBack(atThree, .two))
        XCTAssertEqual(.two, back.level)
        XCTAssertEqual(.two, back.standing.reached)
        XCTAssertEqual(0, back.standing.perfectRun)
    }
}
