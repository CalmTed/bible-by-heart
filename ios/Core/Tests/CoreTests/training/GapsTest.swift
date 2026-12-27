import Core
import XCTest

final class GapsTest: XCTestCase {
    // "and" twice, a lone dash, and the bank in alphabetical order.
    private let gaps = Gaps(["Love", "and", "peace", "-", "and", "joy."], missing: [1, 4, 3, 5])

    func testIsFilledInTheOrderOfThePassage() {
        XCTAssertEqual([1, 3, 4, 5], gaps.order)
    }

    func testAGapTakesItsWordOrTheSameWordStandingElsewhere() {
        XCTAssertTrue(gaps.fits(0, 1))
        XCTAssertTrue(gaps.fits(0, 4))
        XCTAssertFalse(gaps.fits(0, 5))
        XCTAssertFalse(gaps.fits(4, 5))
    }

    func testAWordWithNoLettersFitsOnlyItsOwnGap() {
        XCTAssertTrue(gaps.fits(1, 3))
        XCTAssertFalse(gaps.fits(1, 1))
    }

    func testTheBankLosesTheWordsUsed() {
        XCTAssertEqual([1, 3, 5], gaps.bank([4]))
    }

    // Phrases from word 2 to the end of the asked part at word 8; words 0, 1 and 8 are not asked.
    private let words = ["So", "then:", "and", "he", "said,", "and", "he", "said.", "Amen."]
    private var phrases: Gaps { Gaps.ofPhrases(words, firsts: [5, 2], end: 8) }

    func testAPhraseReachesToTheNextPhraseOrTheEndOfTheAskedPart() {
        XCTAssertEqual([2, 5], phrases.order)
        XCTAssertEqual(2..<5, phrases.span(2))
        XCTAssertEqual(5..<8, phrases.span(5))
        XCTAssertEqual("and he said,", phrases.text(2))
        XCTAssertEqual("and he said.", phrases.text(5))
    }

    func testEveryWordOfAPhraseStandsInItsGap() {
        XCTAssertEqual([nil, nil, 0, 0, 0, 1, 1, 1, nil], words.indices.map(phrases.gapOf))
        XCTAssertEqual([0, 1, 2, 3, nil], [1, 3, 4, 5, 0].map(gaps.gapOf))
    }

    func testAGapTakesItsPhraseOrOneThatReadsTheSame() {
        XCTAssertTrue(phrases.fits(0, 2))
        XCTAssertTrue(phrases.fits(0, 5))
        XCTAssertTrue(phrases.fits(1, 2))
        XCTAssertFalse(Gaps.ofPhrases(words, firsts: [2, 4], end: 8).fits(0, 4))
    }
}
