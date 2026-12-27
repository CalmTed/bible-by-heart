/// Level 4: the person types the passage. Level 5 asks the same way, so it is made here too.
///
/// The test may ask only one or two sentences in a row, leaning toward those with wrong words;
/// the test that would complete the run to the next level asks the whole passage. A passage of
/// more than `PassageText.firstFewWords` words starts, by chance, from its address or from its
/// first words; a shorter one always from its address.
public enum Level40Generator {
    public static func create(_ input: TestInput, _ passage: Passage, level: TestLevel = .l40) -> PlannedTest {
        let text = input.textOf(passage)
        let lastBeforeLevelUp = PerfectRun.of(input.history, passage) >= TestRules.perfectRunToLevelUp - 1
        let sentences =
            lastBeforeLevelUp
            ? nil
            : SentenceRuns.weighted(input, PassageText.sentences(text), ErrorWords.of(input.history, passage.id), minCount: 0)
        let showsAddress = PassageText.words(text).count <= PassageText.firstFewWords || input.coin()
        return PlannedTest(passageId: passage.id, level: level, question: TestQuestion(showsAddress: showsAddress, sentences: sentences))
    }
}
