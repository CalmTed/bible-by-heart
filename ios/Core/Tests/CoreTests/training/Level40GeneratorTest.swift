import Core
import XCTest

final class Level40GeneratorTest: XCTestCase {
    private typealias F = GeneratorFixtures
    private let sentenceCount = PassageText.sentences(GeneratorFixtures.longText).count

    private func john() throws -> Passage { try F.passage("j", try addr(42, 3, 16), text: F.longText, maxLevel: .four) }
    private func run(_ length: Int) -> [HistoryEntry] { length == 0 ? [] : F.perfectRun("j", length, .l40) }

    private func questions(_ history: [HistoryEntry] = []) throws -> [TestQuestion] {
        let john = try john()
        return F.seeds.map { Level40Generator.create(F.input([john], history, seed: $0), john).question }
    }

    func testAsksAtLevelFourAboutThePassageWithNoWordsMissing() throws {
        let john = try john()
        for seed in F.seeds {
            let test = Level40Generator.create(F.input([john], seed: seed), john)
            XCTAssertEqual(.l40, test.level)
            XCTAssertEqual("j", test.passageId)
            XCTAssertTrue(test.question.missingWords.isEmpty)
        }
    }

    func testLevelFiveAsksTheSameWayAtLevelFive() throws {
        let john = try john()
        for seed in F.seeds {
            let four = Level40Generator.create(F.input([john], seed: seed), john)
            let five = Level50Generator.create(F.input([john], seed: seed), john)
            XCTAssertEqual(.l50, five.level)
            XCTAssertEqual(four.question, five.question)
        }
    }

    func testARunOfOneOrTwoSentencesOrTheWholePassageNeverReachingTheLastSentence() throws {
        let asked = try questions(run(1)).map(\.sentences)
        XCTAssertTrue(asked.contains { $0 == nil })
        XCTAssertTrue(asked.contains { $0?.count == 1 })
        XCTAssertTrue(asked.contains { $0?.count == 2 })
        XCTAssertTrue(asked.compactMap { $0 }.allSatisfy { $0.lowerBound >= 0 && $0.upperBound < sentenceCount - 1 })
    }

    func testAPartMayBeAskedEvenBeforeAPerfectRun() throws {
        XCTAssertTrue(try questions().contains { $0.sentences != nil })
    }

    func testTheTestThatWouldCompleteTheRunToTheNextLevelAsksTheWholePassage() throws {
        XCTAssertTrue(try questions(run(TestRules.perfectRunToLevelUp - 1)).allSatisfy { $0.sentences == nil })
        XCTAssertTrue(try questions(run(TestRules.perfectRunToLevelUp)).allSatisfy { $0.sentences == nil })
        XCTAssertTrue(try questions(run(TestRules.perfectRunToLevelUp - 2)).contains { $0.sentences != nil })
    }

    func testAPerfectRunAtALowerLevelDoesNotCount() throws {
        let lowerRun = F.perfectRun("j", TestRules.perfectRunToLevelUp, .l30)
        XCTAssertTrue(try questions(lowerRun).contains { $0.sentences != nil })
    }

    func testASentenceWithWrongWordsIsAskedMoreOften() throws {
        let wrong = [F.entry("j", 100, .l40, errorCount: 1, wrongWords: Array(repeating: WrongWord(index: 15, given: "x"), count: 10))]
        let withErrors = try questions(wrong).filter { $0.sentences?.lowerBound == 1 }.count
        let without = try questions().filter { $0.sentences?.lowerBound == 1 }.count
        XCTAssertGreaterThan(withErrors, 2 * without, "\(withErrors) vs \(without)")
    }

    func testALongPassageStartsFromTheAddressOrTheFirstWordsByChance() throws {
        let shown = try questions().map(\.showsAddress)
        XCTAssertTrue(shown.contains(true))
        XCTAssertTrue(shown.contains(false))
    }

    func testAPassageOfAFewWordsAlwaysStartsFromTheAddress() throws {
        let short = try F.passage("s", try addr(42, 11, 35), text: "Jesus wept. Amen amen.", maxLevel: .four)
        XCTAssertEqual(PassageText.firstFewWords, PassageText.words(short.text).count)
        for seed in F.seeds {
            XCTAssertEqual(true, Level40Generator.create(F.input([short], seed: seed), short).question.showsAddress)
        }
    }

    func testAOneSentencePassageIsAskedWhole() throws {
        let one = try F.passage("o", try addr(42, 11, 35), text: "For God so loved the world.", maxLevel: .four)
        for seed in F.seeds {
            XCTAssertNil(Level40Generator.create(F.input([one], seed: seed), one).question.sentences)
        }
    }

    func testAnEmptyTextIsAskedWholeFromTheAddress() throws {
        let empty = try F.passage("e", try addr(42, 11, 35), text: "", maxLevel: .four)
        for seed in F.seeds {
            let question = Level40Generator.create(F.input([empty], seed: seed), empty).question
            XCTAssertNil(question.sentences)
            XCTAssertEqual(true, question.showsAddress)
        }
    }
}
