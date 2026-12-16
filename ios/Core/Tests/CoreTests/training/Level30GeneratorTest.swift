import Core
import XCTest

final class Level30GeneratorTest: XCTestCase {
    private typealias F = GeneratorFixtures
    private let wordCount = PassageText.words(GeneratorFixtures.longText).count

    private func john() throws -> Passage { try F.passage("j", try addr(42, 3, 16), text: F.longText, maxLevel: .three) }
    private func run(_ length: Int) -> [HistoryEntry] { length == 0 ? [] : F.perfectRun("j", length, .l30) }

    private func missing(_ history: [HistoryEntry], _ seed: Int) throws -> [Int] {
        let john = try john()
        return Level30Generator.create(F.input([john], history, seed: seed), john).question.missingWords
    }

    func testAsksAtLevelThreeWithDistinctWordsOfThePassage() throws {
        let john = try john()
        for length in [0, 1, 2, 4] {
            for seed in F.seeds {
                let test = Level30Generator.create(F.input([john], run(length), seed: seed), john)
                XCTAssertEqual(.l30, test.level)
                XCTAssertEqual("j", test.passageId)
                let words = test.question.missingWords
                XCTAssertTrue(words.allSatisfy { (0..<wordCount).contains($0) })
                XCTAssertEqual(words.count, Set(words).count)
            }
        }
    }

    func testTheTestThatCompletesTheRunToTheNextLevelAsksEveryWord() throws {
        for seed in F.seeds {
            XCTAssertEqual(Set(0..<wordCount), Set(try missing(run(TestRules.perfectRunToLevelUp), seed)))
        }
    }

    func testMissingWordsComeInTheBanksAlphabeticalOrderWhateverTheirCase() throws {
        let short = try F.passage("s", try addr(42, 11, 35), text: "world Son and God.", maxLevel: .three)
        let test = Level30Generator.create(F.input([short], F.perfectRun("s", 4, .l30)), short)
        XCTAssertEqual([2, 3, 1, 0], test.question.missingWords)
    }

    func testBeforeAPerfectRunAFewSmallIslandsGoMissing() throws {
        let sizes = try F.seeds.map { try missing([], $0).count }
        XCTAssertTrue(sizes.allSatisfy { $0 <= 3 * 5 })
        XCTAssertTrue(sizes.contains { $0 > 0 })
    }

    func testAfterAPerfectRunTheFirstOrSecondSentenceOrBothMayGoMissingWhole() throws {
        let asked = try F.seeds.map { Set(try missing(run(1), $0)) }
        XCTAssertTrue(asked.contains(Set(0..<13)))
        XCTAssertTrue(asked.contains(Set(13..<25)))
        XCTAssertTrue(asked.contains(Set(0..<25)))
    }

    func testAPerfectRunAtALowerLevelDoesNotCount() throws {
        let lowerRun = F.perfectRun("j", 4, .l20)
        for seed in F.seeds {
            XCTAssertLessThanOrEqual(try missing(lowerRun, seed).count, 3 * 5)
        }
    }

    func testWordsTheyGotWrongGoMissingMoreOften() throws {
        let wrong = [F.entry("j", 100, .l30, errorCount: 1, wrongWords: Array(repeating: WrongWord(index: 30, given: "x"), count: 5))]
        let withErrors = try F.seeds.filter { try missing(wrong, $0).contains(30) }.count
        let without = try F.seeds.filter { try missing([], $0).contains(30) }.count
        XCTAssertGreaterThan(withErrors, 2 * without, "\(withErrors) vs \(without)")
    }

    func testAWordSplitBetweenSentencesNeverAsksPastTheLastWord() throws {
        let joined = try F.passage(
            "h", try addr(42, 11, 35), text: "Hi.there friend.and.so. Next one here.now. Third one.is.long here.", maxLevel: .three
        )
        let count = PassageText.words(joined.text).count
        for seed in F.seeds {
            let test = Level30Generator.create(F.input([joined], F.perfectRun("h", 1, .l30), seed: seed), joined)
            XCTAssertTrue(test.question.missingWords.allSatisfy { (0..<count).contains($0) })
        }
    }

    func testAnEmptyTextAsksNoWords() throws {
        let empty = try F.passage("e", try addr(42, 11, 35), text: "", maxLevel: .three)
        for seed in F.seeds {
            XCTAssertTrue(Level30Generator.create(F.input([empty], seed: seed), empty).question.missingWords.isEmpty)
        }
    }
}
