import Core
import XCTest

final class PhrasesTest: XCTestCase {
    private func phrases(_ text: String) -> [String] {
        let words = PassageText.words(text)
        return Phrases.of(words).map { words[$0].joined(separator: " ") }
    }

    func testAPhraseEndsWhereAWordEndsInPunctuation() {
        XCTAssertEqual(
            ["The Lord is my shepherd;", "I shall not want.", "He maketh me lie down."],
            phrases("The Lord is my shepherd; I shall not want. He maketh me lie down.")
        )
    }

    func testAOneWordPieceJoinsTheNextOneAndTheLastJoinsTheOneBefore() {
        XCTAssertEqual(
            ["Behold, I stand at the door,", "and knock,", "my friend,", "and wait. Amen."],
            phrases("Behold, I stand at the door, and knock, my friend, and wait. Amen.")
        )
    }

    func testALongPieceIsCutIntoNearEqualParts() {
        let text = "In the beginning was the Word and the Word was with God and the Word was God."
        let cut = phrases(text)
        XCTAssertEqual(3, cut.count)
        XCTAssertTrue(cut.allSatisfy { (Phrases.fewestWords...Phrases.mostWords).contains(PassageText.words($0).count) })
        XCTAssertEqual(text, cut.joined(separator: " "))
    }

    func testAShortTextStillGivesThreePhrases() {
        XCTAssertEqual(["Jesus", "wept", "today."], phrases("Jesus wept today."))
        XCTAssertEqual(["Rejoice", "evermore."], phrases("Rejoice evermore."))
        XCTAssertEqual(["Amen."], phrases("Amen."))
        XCTAssertEqual([], phrases(""))
    }

    func testPhrasesCoverEveryWordOnceInOrder() {
        let words = PassageText.words(GeneratorFixtures.longText)
        let ranges = Phrases.of(words)
        XCTAssertEqual(Array(words.indices), ranges.flatMap { Array($0) })
        XCTAssertTrue(ranges.allSatisfy { (Phrases.fewestWords...Phrases.mostWords).contains($0.count) })
    }

    func testPhrasesWithinAPartAreIndexesIntoTheWholeText() {
        let words = PassageText.words("One two three. Four five, six seven eight.")
        XCTAssertEqual([3...4, 5...5, 6...7], Phrases.within(words, 3, 8))
    }

    func testTheWordsOfASentenceRange() {
        let text = "One two three. Four five, six. Seven eight."
        XCTAssertEqual(0..<8, Phrases.wordsOf(text, nil))
        XCTAssertEqual(3..<6, Phrases.wordsOf(text, 1...1))
        XCTAssertEqual(3..<8, Phrases.wordsOf(text, 1...2))
        // A range past the last sentence covers no word.
        XCTAssertTrue(Phrases.wordsOf(text, 5...6).isEmpty)
    }
}
