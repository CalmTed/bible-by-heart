/// Level 2, second kind: the person reads the address and finds the passage by typing its first
/// words; the passages that start so are offered as they type. The test itself carries nothing
/// more than its level.
///
/// Its options come only from the library, counted inside the passage's own translation: when
/// that cannot offer `TestRules.optionCount` passages, the test becomes level 2's first kind,
/// which needs no library.
public enum Level21Generator {
    public static func create(_ input: TestInput, _ passage: Passage) -> PlannedTest {
        let sameTranslation = input.passages.filter { $0.translationId == passage.translationId }.count
        guard sameTranslation >= TestRules.optionCount else { return Level20Generator.create(input, passage) }
        return PlannedTest(passageId: passage.id, level: .l21, question: TestQuestion())
    }
}
