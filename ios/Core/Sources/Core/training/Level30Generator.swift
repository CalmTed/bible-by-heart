/// Level 3: some words of the passage are missing and the person puts them back from a bank.
///
/// Which words go missing grows with the perfect run. Before one, a few small islands of words;
/// after one, more of them, or most of the time in a passage of three or more sentences a whole
/// sentence or two. When the run is long enough to earn the next level, every word.
/// The missing word indexes are kept in the bank's order: alphabetical by the word.
public enum Level30Generator {
    private static let sentencesChance = 0.7
    private static let mostNeighbours = 2

    public static func create(_ input: TestInput, _ passage: Passage) -> PlannedTest {
        let words = PassageText.words(input.textOf(passage))
        // Sentences can split a word ("Hi.there"), so a count from them may pass the last word.
        let missing = words.isEmpty ? [] : missingWords(input, passage, words).filter { words.indices.contains($0) }
        return PlannedTest(
            passageId: passage.id,
            level: .l30,
            question: TestQuestion(missingWords: BankOrder.sorted(missing, passage) { words[$0] })
        )
    }

    private static func missingWords(_ input: TestInput, _ passage: Passage, _ words: [String]) -> [Int] {
        let run = PerfectRun.of(input.history, passage)
        if run == TestRules.perfectRunToLevelUp { return Array(words.indices) }
        let sentences = PassageText.sentences(input.textOf(passage))
        let errorWords = ErrorWords.of(input.history, passage.id)
        let asksSentences =
            sentences.count > 2 && run != 0
            && PassageText.joinSentences(sentences).utf16.count > TestRules.minSentenceLength
            && input.random.nextDouble() < sentencesChance
        if !asksSentences { return islands(input, words, errorWords, run) }
        return input.coin() ? weightedSentences(input, sentences, errorWords) : firstOrSecondSentence(input, sentences)
    }

    /// One or two sentences in a row, leaning toward those with wrong words.
    private static func weightedSentences(_ input: TestInput, _ sentences: [String], _ errorWords: [ErrorWord]) -> [Int] {
        guard let run = SentenceRuns.weighted(input, sentences, errorWords, minCount: 1) else { return [] }
        let first = SentenceRuns.wordsBefore(sentences, run.lowerBound)
        let count = PassageText.words(PassageText.joinSentences(Array(sentences[run]))).count
        return Array(first..<(first + count))
    }

    /// The first or the second sentence, by chance.
    private static func firstOrSecondSentence(_ input: TestInput, _ sentences: [String]) -> [Int] {
        let index = input.between(0, 1)
        let first = SentenceRuns.wordsBefore(sentences, index)
        return Array(first..<(first + PassageText.words(sentences[index]).count))
    }

    /// Small islands of words: a seed word with up to `mostNeighbours` words on each side. A
    /// seed is, by chance, a word the person got wrong (half of the time, when there are any not
    /// yet missing), a random word, or a random word with the words that look most like it in
    /// place of its neighbours. More seeds after a perfect run.
    private static func islands(_ input: TestInput, _ words: [String], _ errorWords: [ErrorWord], _ run: Int) -> [Int] {
        var missing: [Int] = []
        let seeds = run > 0 ? input.between(1, max(7, words.count / 20)) : input.between(2, max(3, words.count / 50))
        for _ in 0..<seeds {
            let after = input.between(0, mostNeighbours)
            let before = input.between(0, mostNeighbours)
            let island: [Int]
            if errorWords.contains(where: { !missing.contains($0.index) }) && input.coin() {
                let seed = errorSeed(input, errorWords)
                island = Array((seed - before)...(seed + after))
            } else if input.coin() {
                let seed = input.between(0, words.count)
                island = Array((seed - before)...(seed + after))
            } else {
                island = lookAlikes(input, words, before + after)
            }
            let added = island.filter { words.indices.contains($0) && !missing.contains($0) }
            missing += added
        }
        return missing
    }

    /// A wrong word drawn by a number up to the sum of all times wrong: the first word with at
    /// least that many times wrong before it, or else the most often wrong one.
    private static func errorSeed(_ input: TestInput, _ errorWords: [ErrorWord]) -> Int {
        let drawn = input.between(0, errorWords.reduce(0) { $0 + $1.times })
        var timesBefore = 0
        for word in errorWords {
            if timesBefore >= drawn { return word.index }
            timesBefore += word.times
        }
        return errorWords[0].index
    }

    /// A random word and the `count` words that look most like it, but not the same. The draw
    /// may fall one past the last word, and then the island is empty.
    private static func lookAlikes(_ input: TestInput, _ words: [String], _ count: Int) -> [Int] {
        let seed = input.between(0, words.count)
        guard seed < words.count else { return [] }
        let target = words[seed]
        let scored = words.indices.map { ($0, PassageText.wordSimilarity(words[$0], target)) }.filter { $0.1 < 1.0 }
        let alike = PassageList.stable(scored) { $0.1 > $1.1 }.prefix(count).map { $0.0 }
        return [seed] + alike
    }
}
