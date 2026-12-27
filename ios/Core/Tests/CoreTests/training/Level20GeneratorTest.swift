import Core
import XCTest

final class Level20GeneratorTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func john() throws -> Passage { try F.passage("j", try addr(42, 3, 16), text: F.longText) }
    private func part(_ passage: Passage, seed: Int) -> ClosedRange<Int>? {
        Level20Generator.create(F.input([passage], F.perfectRun(passage.id), seed: seed), passage).question.sentences
    }

    func testAsksTheAddressOfTheWholePassageBeforeAPerfectRun() throws {
        let john = try john()
        for seed in F.seeds {
            let test = Level20Generator.create(F.input([john], seed: seed), john)
            XCTAssertEqual(.l20, test.level)
            XCTAssertEqual("j", test.passageId)
            XCTAssertNil(test.question.sentences)
            XCTAssertTrue(test.question.addressOptions.isEmpty)
            XCTAssertTrue(test.question.passageOptionIds.isEmpty)
        }
    }

    func testAfterAPerfectRunSometimesAsksAPartAndSometimesTheWhole() throws {
        let john = try john()
        let ranges = F.seeds.map { part(john, seed: $0) }
        XCTAssertTrue(ranges.contains { $0 == nil })
        XCTAssertTrue(ranges.contains { $0 != nil })
    }

    func testAPartIsARunOfSentencesInsideThePassageLongEnoughAndNeverAllOfThem() throws {
        let john = try john()
        let count = PassageText.sentences(F.longText).count
        for seed in F.seeds {
            guard let range = part(john, seed: seed) else { continue }
            XCTAssertGreaterThanOrEqual(range.lowerBound, 0)
            XCTAssertLessThan(range.upperBound, count)
            XCTAssertTrue(range.lowerBound > 0 || range.upperBound < count - 1)
            XCTAssertGreaterThanOrEqual(PassageText.rangeText(F.longText, range).utf16.count, TestRules.minSentenceLength)
        }
    }

    func testAPartMayStartAtTheFirstSentenceOrAtALaterOne() throws {
        let john = try john()
        let starts = Set(F.seeds.compactMap { part(john, seed: $0)?.lowerBound })
        XCTAssertTrue(starts.contains(0))
        XCTAssertTrue(starts.contains { $0 > 0 })
    }

    func testAOneSentencePassageIsAlwaysAskedWhole() throws {
        let short = try F.passage("s", try addr(42, 11, 35), text: "And Jesus wept over the city that day.")
        for seed in F.seeds { XCTAssertNil(part(short, seed: seed)) }
    }

    func testPartsTooShortToAskLeaveThePassageWhole() throws {
        let choppy = try F.passage("c", try addr(42, 11, 35), text: "Jesus wept. He did. Amen.")
        for seed in F.seeds { XCTAssertNil(part(choppy, seed: seed)) }
    }

    func testAnEmptyTextIsAskedWhole() throws {
        let empty = try F.passage("e", try addr(42, 11, 35), text: "")
        for seed in F.seeds { XCTAssertNil(part(empty, seed: seed)) }
    }
}
