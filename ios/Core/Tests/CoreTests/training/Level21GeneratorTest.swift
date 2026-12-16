import Core
import XCTest

final class Level21GeneratorTest: XCTestCase {
    private typealias F = GeneratorFixtures

    private func library() throws -> [Passage] {
        [
            try F.passage("j", try addr(42, 3, 16), text: F.longText), try F.passage("a", try addr(42, 3, 17)),
            try F.passage("b", try addr(42, 1, 1)), try F.passage("c", try addr(44, 8, 28)),
        ]
    }

    func testAsksToFindThePassageByTheAddressAndCarriesNothingElse() throws {
        let library = try library()
        for seed in F.seeds {
            XCTAssertEqual(
                PlannedTest(passageId: "j", level: .l21, question: TestQuestion()),
                Level21Generator.create(F.input(library, seed: seed), library[0]))
        }
    }

    func testTooFewPassagesInTheTranslationMakeItALevel20Test() throws {
        let mixed = Array(try library().prefix(3)) + [try F.passage("u", try addr(44, 8, 28), translationId: ShippedTranslations.turkoniak)]
        for seed in F.seeds {
            XCTAssertEqual(.l20, Level21Generator.create(F.input(mixed, seed: seed), mixed[0]).level)
        }
    }

    func testADeletedPassageDoesNotCount() throws {
        let withDeleted = Array(try library().prefix(3)) + [try F.passage("c", try addr(44, 8, 28), deleted: true)]
        for seed in F.seeds {
            XCTAssertEqual(.l20, Level21Generator.create(F.input(withDeleted, seed: seed), withDeleted[0]).level)
        }
    }
}
