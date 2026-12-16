import Core
import XCTest

final class Level11GeneratorTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func john() throws -> Passage { try F.passage("j", try addr(42, 3, 16), text: F.longText) }
    private func library() throws -> [Passage] {
        [
            try john(), try F.passage("a", try addr(42, 3, 17)), try F.passage("b", try addr(42, 1, 1)),
            try F.passage("c", try addr(44, 8, 28)),
        ]
    }

    func testOffersFourDifferentPassagesOneOfThemTheRightOne() throws {
        let library = try library()
        for seed in F.seeds {
            let test = Level11Generator.create(F.input(library, seed: seed), library[0])
            XCTAssertEqual(.l11, test.level)
            XCTAssertEqual("j", test.passageId)
            let options = test.question.passageOptionIds
            XCTAssertEqual(["j", "a", "b", "c"], Set(options))
            XCTAssertEqual(TestRules.optionCount, options.count)
            XCTAssertTrue(test.question.addressOptions.isEmpty)
        }
    }

    func testTheRightPassageIsNotAlwaysInTheSamePlace() throws {
        let library = try library()
        let places = Set(
            F.seeds.map { seed in
                Level11Generator.create(F.input(library, seed: seed), library[0]).question.passageOptionIds.firstIndex(of: "j")
            })
        XCTAssertEqual([0, 1, 2, 3], places)
    }

    func testTooFewPassagesInTheTranslationMakeItALevel10Test() throws {
        let mixed = Array(try library().prefix(3)) + [try F.passage("u", try addr(44, 8, 28), translationId: ShippedTranslations.turkoniak)]
        for seed in F.seeds {
            let test = Level11Generator.create(F.input(mixed, seed: seed), mixed[0])
            XCTAssertEqual(.l10, test.level)
            XCTAssertTrue(test.question.passageOptionIds.isEmpty)
            XCTAssertEqual(TestRules.optionCount, test.question.addressOptions.count)
        }
    }

    func testADeletedPassageDoesNotCountAndIsNeverOffered() throws {
        let withDeleted = Array(try library().prefix(3)) + [try F.passage("c", try addr(44, 8, 28), deleted: true)]
        for seed in F.seeds {
            XCTAssertEqual(.l10, Level11Generator.create(F.input(withDeleted, seed: seed), withDeleted[0]).level)
        }
    }

    func testOnlyPassagesOfTheSameTranslationAreOffered() throws {
        let passages = try library() + [try F.passage("u", try addr(42, 3, 18), translationId: ShippedTranslations.turkoniak)]
        for seed in F.seeds {
            XCTAssertFalse(Level11Generator.create(F.input(passages, seed: seed), passages[0]).question.passageOptionIds.contains("u"))
        }
    }

    func testWrongOptionsComeFromThePassagesNearestInTheBible() throws {
        let nearby = try (1...20).map { try F.passage("n\($0)", try addr(42, 3, $0 + 16)) }
        let passages = [try john(), try F.passage("g", try addr(0, 1, 1))] + nearby
        for seed in F.seeds {
            XCTAssertFalse(Level11Generator.create(F.input(passages, seed: seed), passages[0]).question.passageOptionIds.contains("g"))
        }
    }

    func testAPassageStartingOnTheSameVerseIsNeverAWrongOption() throws {
        let passages = try library() + [try F.passage("r", try addr(42, 3, 16, 3, 17))]
        for seed in F.seeds {
            XCTAssertFalse(Level11Generator.create(F.input(passages, seed: seed), passages[0]).question.passageOptionIds.contains("r"))
        }
    }

    func testWithoutAPerfectRunTheWholeTextIsShown() throws {
        let library = try library()
        for seed in F.seeds {
            XCTAssertNil(Level11Generator.create(F.input(library, seed: seed), library[0]).question.sentences)
        }
    }

    func testAfterAPerfectRunAPartWithinTheLongestOptionIsShown() throws {
        let library = try library()
        let most = PassageText.sentences(F.longText).count
        for seed in F.seeds {
            let range = try XCTUnwrap(
                Level11Generator.create(F.input(library, F.perfectRun("j"), seed: seed), library[0]).question.sentences)
            XCTAssertGreaterThanOrEqual(range.lowerBound, 0)
            XCTAssertLessThan(range.upperBound, most)
        }
    }
}
