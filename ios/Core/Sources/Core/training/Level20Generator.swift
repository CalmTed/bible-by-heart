/// Level 2, first kind: the person reads the passage and finds its address in the address
/// picker. Once the passage has a perfect run, the test may show only a run of its sentences.
public enum Level20Generator {
    public static func create(_ input: TestInput, _ passage: Passage) -> PlannedTest {
        PlannedTest(passageId: passage.id, level: .l20, question: TestQuestion(sentences: partToAsk(input, passage)))
    }

    /// A run of sentences anywhere in the passage, or nil for the whole passage: always before a
    /// perfect run, and when the run drawn is empty, too short to ask, or covers every sentence.
    private static func partToAsk(_ input: TestInput, _ passage: Passage) -> ClosedRange<Int>? {
        let sentences = PassageText.sentences(input.textOf(passage))
        let start = sentences.count > 1 ? input.between(0, sentences.count - 1) : 0
        let end = sentences.count > 1 ? input.between(start, sentences.count) : sentences.count
        let whole =
            PerfectRun.of(input.history, passage) == 0
            || PassageText.joinSentences(Array(sentences[start..<end])).utf16.count < TestRules.minSentenceLength
            || (start == 0 && end == sentences.count)
        return whole ? nil : start...(end - 1)
    }
}
