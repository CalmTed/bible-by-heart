/// Picking a run of sentences to ask, leaning toward the sentences the person gets wrong.
public enum SentenceRuns {
    /// A run of one or two sentences, at least `minCount`, or nil for none. A passage of two
    /// sentences gives at most one; a passage of one gives none. Each sentence's chance to start
    /// the run grows with the times its words were wrong. In a passage of three or more
    /// sentences the run never reaches the last one.
    public static func weighted(_ input: TestInput, _ sentences: [String], _ errorWords: [ErrorWord], minCount: Int) -> ClosedRange<Int>? {
        if sentences.count < 2 { return nil }
        let count = input.between(minCount, sentences.count == 2 ? 1 : 2)
        if count == 0 { return nil }
        let lastStart = sentences.count == 2 ? 1 : sentences.count - 1 - count
        let starts = (0...lastStart).flatMap { index in Array(repeating: index, count: timesWrong(sentences, index, errorWords) + 1) }
        let start = starts[input.between(0, starts.count - 1)]
        return start...(start + count - 1)
    }

    /// How many times the words of sentence `index` were wrong; a later sentence's last word does not count.
    public static func timesWrong(_ sentences: [String], _ index: Int, _ errorWords: [ErrorWord]) -> Int {
        let first = wordsBefore(sentences, index)
        let end = first + PassageText.words(sentences[index]).count - (index == 0 ? 0 : 1)
        return errorWords.filter { $0.index >= first && $0.index < end }.reduce(0) { $0 + $1.times }
    }

    /// How many words the sentences before `index` hold: the word index the sentence starts at.
    public static func wordsBefore(_ sentences: [String], _ index: Int) -> Int {
        PassageText.words(PassageText.joinSentences(Array(sentences[0..<index]))).count
    }
}
