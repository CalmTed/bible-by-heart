import Core
import Foundation
import XCTest

final class Level32GeneratorTest: XCTestCase {
    private typealias F = GeneratorFixtures

    // Twelve sentences of about three phrases each: far more phrases than one test asks.
    private let longText = (1...12).map { "Sentence \($0) begins here, it goes on a little, and it ends now." }.joined(separator: " ")

    private func psalm() throws -> Passage { try F.passage("p", try addr(18, 78, 1), text: longText, maxLevel: .three) }

    func testAShortPassageIsAskedWholeEveryPhraseMissingInTheBanksAlphabeticalOrder() throws {
        let john = try F.passage("j", try addr(42, 3, 16), text: F.longText, maxLevel: .three)
        let words = PassageText.words(F.longText)
        let phrases = Phrases.of(words)
        XCTAssertLessThanOrEqual(phrases.count, Level32Generator.mostPhrases)
        for seed in F.seeds.prefix(20) {
            let test = Level32Generator.create(F.input([john], seed: seed), john)
            XCTAssertEqual(.l32, test.level)
            XCTAssertNil(test.question.sentences)
            let missing = test.question.missingWords
            XCTAssertEqual(Set(phrases.map(\.lowerBound)), Set(missing))
            let texts = try missing.map { first in words[try XCTUnwrap(phrases.first { $0.lowerBound == first })].joined(separator: " ") }
            XCTAssertEqual(texts.sorted { $0.compare($1, locale: Locale.current) == .orderedAscending }, texts)
        }
    }

    func testALongPassageAsksARunOfWholeSentencesOfAtMostTheMostPhrases() throws {
        let psalm = try psalm()
        let words = PassageText.words(longText)
        for seed in F.seeds {
            let test = Level32Generator.create(F.input([psalm], seed: seed), psalm)
            let range = try XCTUnwrap(test.question.sentences)
            let asked = Phrases.wordsOf(longText, range)
            let phrases = Phrases.within(words, asked.lowerBound, asked.upperBound)
            XCTAssertTrue((1...Level32Generator.mostPhrases).contains(phrases.count))
            XCTAssertEqual(Set(phrases.map(\.lowerBound)), Set(test.question.missingWords))
            // Three phrases a sentence: four sentences from where the run starts, fewer only at the end.
            XCTAssertEqual(min(4, 12 - range.lowerBound), range.count)
        }
    }

    func testTheRunLeansTowardTheSentencesWithWrongWords() throws {
        let psalm = try psalm()
        // Word 97 stands in the eighth sentence: it was wrong many times.
        let wrong = (1...30).map { F.entry("p", Int64($0), .l30, errorCount: 1, wrongWords: [WrongWord(index: 97, given: "x")]) }
        func asksWord97(_ history: [HistoryEntry], _ seed: Int) throws -> Bool {
            let range = try XCTUnwrap(Level32Generator.create(F.input([psalm], history, seed: seed), psalm).question.sentences)
            return Phrases.wordsOf(longText, range).contains(97)
        }
        let withErrors = try F.seeds.filter { try asksWord97(wrong, $0) }.count
        let without = try F.seeds.filter { try asksWord97([], $0) }.count
        XCTAssertGreaterThan(withErrors, without * 2, "\(withErrors) vs \(without)")
    }

    func testAOneSentencePassageLongerThanTheMostIsStillAskedWhole() throws {
        let text = (1...20).map { "and then \($0) more" }.joined(separator: ", ") + "."
        let single = try F.passage("s", try addr(1, 1, 1), text: text, maxLevel: .three)
        let test = Level32Generator.create(F.input([single]), single)
        XCTAssertEqual(0...0, test.question.sentences)
        XCTAssertEqual(20, test.question.missingWords.count)
    }
}
