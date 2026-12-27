/// Level 5: the person types the passage, asked as level 4 asks it.
public enum Level50Generator {
    public static func create(_ input: TestInput, _ passage: Passage) -> PlannedTest {
        Level40Generator.create(input, passage, level: .l50)
    }
}
