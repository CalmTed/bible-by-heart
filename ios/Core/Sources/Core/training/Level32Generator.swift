/// Level 3's "in order" kind: the passage cut into `Phrases`, every phrase missing, put back in
/// order from a bank.
///
/// The whole passage is asked while it holds at most `mostPhrases` phrases; a longer one asks a
/// run of whole sentences that holds about that many, its first sentence drawn leaning toward
/// those with wrong words. The question's missing words are the phrases' first words, in the
/// bank's order: alphabetical by the phrase.
public enum Level32Generator {
    public static let mostPhrases = 12

    public static func create(_ input: TestInput, _ passage: Passage) -> PlannedTest {
        let text = input.textOf(passage)
        let words = PassageText.words(text)
        let range = Phrases.of(words).count <= mostPhrases ? nil : sentenceRun(input, passage, text, words)
        let asked = Phrases.wordsOf(text, range)
        let phrases = Phrases.within(words, asked.lowerBound, asked.upperBound)
        return PlannedTest(
            passageId: passage.id,
            level: .l32,
            question: TestQuestion(
                missingWords: BankOrder.sorted(phrases, passage) { phraseText(words, $0) }.map(\.lowerBound), sentences: range)
        )
    }

    /// A run of sentences of `text` starting at one drawn with a chance that grows with the times
    /// its words were wrong, and taking the sentences after it while the run holds at most
    /// `mostPhrases` phrases; at least its first sentence, however long.
    private static func sentenceRun(_ input: TestInput, _ passage: Passage, _ text: String, _ words: [String]) -> ClosedRange<Int>? {
        let sentences = PassageText.sentences(text)
        if sentences.isEmpty { return nil }
        let errorWords = ErrorWords.of(input.history, passage.id)
        let starts = sentences.indices.flatMap { index in
            Array(repeating: index, count: SentenceRuns.timesWrong(sentences, index, errorWords) + 1)
        }
        let start = starts[input.between(0, starts.count - 1)]
        var end = start
        while end + 1 < sentences.count {
            let covered = Phrases.wordsOf(text, start...(end + 1))
            if Phrases.within(words, covered.lowerBound, covered.upperBound).count > mostPhrases { break }
            end += 1
        }
        return start...end
    }

    private static func phraseText(_ words: [String], _ phrase: ClosedRange<Int>) -> String {
        words[phrase].joined(separator: " ")
    }
}
