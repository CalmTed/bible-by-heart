/// The numbers every test generator shares.
public enum TestRules {
    /// How many options a choosing test offers, the right one among them.
    public static let optionCount = 4

    /// A part of a passage shorter than this many characters is too short to be asked alone.
    public static let minSentenceLength = 20

    /// An option showing a passage's text shows at most about this many characters of it.
    public static let optionTextMaxLength = 50

    /// How many perfect tests in a row earn the next level.
    public static let perfectRunToLevelUp = 4

    /// How many sentences on each side of an asked part are shown around it while it is typed.
    public static let contextSentences = 3

    /// How many times a level 5 check that misses cuts the text back before a miss is a wrong
    /// answer; a part of more than two sentences earns one more for each sentence past two.
    public static let checkCuts = 5
}
