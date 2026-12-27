/// Level 1, second kind: the person reads the address and picks the passage's text among
/// `TestRules.optionCount` passages of the same translation, the ones nearest to it in the Bible
/// the most likely. Once the passage has a perfect run, every option shows the same part.
///
/// Its options come only from the library, counted inside the passage's own translation: when
/// that cannot offer enough of them, the test becomes level 1's first kind, which needs no
/// library.
public enum Level11Generator {
    /// How many of the nearest passages the wrong options are drawn from.
    private static let nearestPool = TestRules.optionCount * 4

    private static let otherBook = 1_000_000
    private static let otherDetail = 100_000

    public static func create(_ input: TestInput, _ passage: Passage) -> PlannedTest {
        let sameTranslation = input.passages.filter { $0.translationId == passage.translationId }
        guard sameTranslation.count >= TestRules.optionCount else { return Level10Generator.create(input, passage) }

        let verseCount = passage.address.verseCount(Numbering.of(passage.translationId))
        let nearest = PassageList.stable(sameTranslation.filter { $0.address.distance(to: passage.address) != 0 }) {
            remoteness($0, passage, verseCount) < remoteness($1, passage, verseCount)
        }.prefix(nearestPool)
        let wrong = nearest.filter { $0.id != passage.id }.shuffled(by: input.random).prefix(TestRules.optionCount - 1)
        let options = (Array(wrong) + [passage]).shuffled(by: input.random)

        let mostSentences = options.map { PassageText.sentences(input.textOf($0)).count }.max() ?? 0
        let range: ClosedRange<Int>?
        if PerfectRun.of(input.history, passage) == 0 || mostSentences == 0 {
            range = nil
        } else {
            let start = input.between(0, mostSentences - 1)
            range = start...(input.between(start + 1, mostSentences) - 1)
        }

        return PlannedTest(
            passageId: passage.id, level: .l11, question: TestQuestion(passageOptionIds: options.map(\.id), sentences: range))
    }

    /// How unlike `target` a passage is: another book outweighs everything else together.
    private static func remoteness(_ other: Passage, _ target: Passage, _ targetVerseCount: Int) -> Int {
        var weight = 0
        if other.address.book != target.address.book { weight += otherBook }
        if other.address.startChapter != target.address.startChapter { weight += otherDetail }
        if other.address.startVerse != target.address.startVerse { weight += otherDetail }
        if other.address.verseCount(Numbering.of(other.translationId)) != targetVerseCount { weight += otherDetail }
        return weight
    }
}
