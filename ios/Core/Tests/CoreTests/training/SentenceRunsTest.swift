import Core
import XCTest

final class SentenceRunsTest: XCTestCase {
    private typealias F = GeneratorFixtures
    private let four = PassageText.sentences(GeneratorFixtures.longText)

    private func runs(_ sentences: [String], _ errorWords: [ErrorWord] = [], minCount: Int = 1) -> [ClosedRange<Int>?] {
        F.seeds.map { SentenceRuns.weighted(F.input([], seed: $0), sentences, errorWords, minCount: minCount) }
    }

    func testAOneSentencePassageGivesNoRun() {
        XCTAssertTrue(runs(Array(four.prefix(1))).allSatisfy { $0 == nil })
    }

    func testATwoSentencePassageGivesOneSentenceEitherOne() throws {
        let found = runs(Array(four.prefix(2)))
        let starts = try found.map { try XCTUnwrap($0) }
        XCTAssertTrue(starts.allSatisfy { $0.count == 1 })
        XCTAssertEqual([0, 1], Set(starts.map(\.lowerBound)))
    }

    func testWithoutAMinimumThereMayBeNoRun() {
        XCTAssertTrue(runs(four, minCount: 0).contains { $0 == nil })
        XCTAssertFalse(runs(four, minCount: 1).contains { $0 == nil })
    }

    func testALongerPassageGivesOneOrTwoSentencesNeverTheLast() throws {
        let found = try runs(four).map { try XCTUnwrap($0) }
        XCTAssertEqual([1, 2], Set(found.map(\.count)))
        XCTAssertTrue(found.allSatisfy { $0.lowerBound >= 0 && $0.upperBound < four.count - 1 })
    }

    func testASentenceWithWrongWordsStartsTheRunMoreOften() throws {
        let wrongInSecond = [ErrorWord(index: 15, given: "x", times: 10)]
        let starts = try runs(four, wrongInSecond).map { try XCTUnwrap($0).lowerBound }
        XCTAssertGreaterThan(starts.filter { $0 == 1 }.count, 2 * starts.filter { $0 == 0 }.count)
    }

    func testTheLastWordOfALaterSentenceIsNotCounted() {
        let lastWordOfSecond = SentenceRuns.wordsBefore(four, 2) - 1
        XCTAssertEqual(runs(four), runs(four, [ErrorWord(index: lastWordOfSecond, given: "x", times: 10)]))
    }

    func testWordsBeforeASentenceAreTheIndexItStartsAt() {
        XCTAssertEqual(0, SentenceRuns.wordsBefore(four, 0))
        XCTAssertEqual(13, SentenceRuns.wordsBefore(four, 1))
        XCTAssertEqual(25, SentenceRuns.wordsBefore(four, 2))
    }
}
