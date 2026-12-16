import Core
import XCTest

final class Level10GeneratorTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func john316() throws -> Address { try addr(42, 3, 16) }
    private func john() throws -> Passage { try F.passage("j", try john316(), text: F.longText) }
    private func options(_ passages: [Passage], _ history: [HistoryEntry] = [], seed: Int, _ asked: Passage) -> [Address] {
        Level10Generator.create(F.input(passages, history, seed: seed), asked).question.addressOptions
    }

    func testOffersFourDifferentAddressesOneOfThemTheRightOne() throws {
        let john = try john()
        for seed in F.seeds {
            let test = Level10Generator.create(F.input([john], seed: seed), john)
            XCTAssertEqual(.l10, test.level)
            XCTAssertEqual("j", test.passageId)
            let options = test.question.addressOptions
            XCTAssertEqual(TestRules.optionCount, options.count)
            XCTAssertEqual(options.count, Set(options).count)
            XCTAssertTrue(options.contains(try john316()))
        }
    }

    func testTheRightAddressIsNotAlwaysInTheSamePlace() throws {
        let john = try john()
        let places = Set(try F.seeds.map { seed in options([john], seed: seed, john).firstIndex(of: try john316()) })
        XCTAssertEqual([0, 1, 2, 3], places)
    }

    func testMadeUpAddressesExistInTheTranslationAndKeepASingleVerseSingle() throws {
        let john = try john()
        let numbering = Numbering.of(ShippedTranslations.kjv)
        for seed in F.seeds {
            for option in options([john], seed: seed, john) {
                XCTAssertLessThanOrEqual(option.startChapter, numbering.chapterCount(option.book))
                XCTAssertLessThanOrEqual(option.startVerse, numbering.lastVerse(option.book, option.startChapter))
                XCTAssertNil(option.endChapter)
            }
        }
    }

    func testMadeUpAddressesForARangeAreRangesThatExist() throws {
        let psalm = try F.passage("p", try addr(18, 23, 1, 23, 6))
        let numbering = Numbering.of(ShippedTranslations.kjv)
        var ranges = 0
        for seed in F.seeds {
            for option in options([psalm], seed: seed, psalm) {
                guard let endChapter = option.endChapter, let endVerse = option.endVerse else { continue }
                ranges += 1
                XCTAssertLessThanOrEqual(endChapter, numbering.chapterCount(option.book))
                XCTAssertLessThanOrEqual(endVerse, numbering.lastVerse(option.book, endChapter))
            }
        }
        XCTAssertGreaterThan(ranges, F.seeds.count * 2)
    }

    func testMostMadeUpAddressesStayInTheSameBook() throws {
        let john = try john()
        let target = try john316()
        let decoys = F.seeds.flatMap { seed in options([john], seed: seed, john).filter { $0 != target } }
        XCTAssertGreaterThan(decoys.filter { $0.book == target.book }.count, decoys.count / 2)
        XCTAssertTrue(decoys.contains { $0.book != target.book })
    }

    func testAnAddressMistakenForThePassageBeforeIsOfferedOften() throws {
        let john = try john()
        let mistaken = try addr(42, 3, 18)
        let history = [F.entry("j", 1, errorCount: 1, wrongAddresses: [mistaken])]
        let offered = F.seeds.filter { options([john], history, seed: $0, john).contains(mistaken) }.count
        XCTAssertGreaterThan(offered, F.seeds.count / 2)
    }

    func testAPassageOfTheSameLengthInTheSameBookIsOfferedOften() throws {
        let john = try john()
        let john11 = try F.passage("o", try addr(42, 1, 1))
        let offered = F.seeds.filter { options([john, john11], seed: $0, john).contains(john11.address) }.count
        XCTAssertGreaterThan(offered, F.seeds.count / 3)
    }

    func testADeletedPassageIsNeverOffered() throws {
        let john = try john()
        let gone = try F.passage("o", try addr(42, 1, 1), deleted: true)
        for seed in F.seeds {
            XCTAssertFalse(options([john, gone], seed: seed, john).contains(gone.address))
        }
    }

    func testWithoutAPerfectRunTheWholePassageIsAsked() throws {
        let john = try john()
        for seed in F.seeds {
            XCTAssertNil(Level10Generator.create(F.input([john], seed: seed), john).question.sentences)
        }
    }

    func testAfterAPerfectRunAPartIsSometimesAskedNeverTheOpeningAndNeverTooShort() throws {
        let john = try john()
        let sentences = PassageText.sentences(F.longText)
        let ranges = F.seeds.compactMap { seed in
            Level10Generator.create(F.input([john], F.perfectRun("j"), seed: seed), john).question.sentences
        }
        XCTAssertFalse(ranges.isEmpty)
        XCTAssertLessThan(ranges.count, F.seeds.count)
        for range in ranges {
            XCTAssertGreaterThanOrEqual(range.lowerBound, 1)
            XCTAssertLessThan(range.upperBound, sentences.count)
            XCTAssertGreaterThanOrEqual(PassageText.rangeText(F.longText, range).utf16.count, TestRules.minSentenceLength)
        }
    }

    func testAOneSentencePassageIsAlwaysAskedWhole() throws {
        let short = try F.passage("s", try john316(), text: "For God so loved the world.")
        for seed in F.seeds {
            XCTAssertNil(Level10Generator.create(F.input([short], F.perfectRun("s"), seed: seed), short).question.sentences)
        }
    }
}
