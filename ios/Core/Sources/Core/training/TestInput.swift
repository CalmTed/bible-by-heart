/// What a generator draws on: the library to take options from, the history to learn from, the
/// text of each passage, and the source of chance (fixed in tests).
///
/// `textOf` answers with a passage's text wherever it lives, so an ESV passage, which keeps no
/// text of its own, still has sentences.
public final class TestInput {
    /// The live passages; a deleted one is never offered as an option.
    public let passages: [Passage]
    public let history: [HistoryEntry]
    public let textOf: (Passage) -> String
    public let random: SeededRandom

    public init(
        _ passages: [Passage], _ history: [HistoryEntry], textOf: @escaping (Passage) -> String, random: SeededRandom = SeededRandom()
    ) {
        self.passages = passages.filter { !$0.deleted }
        self.history = history
        self.textOf = textOf
        self.random = random
    }

    /// A whole number from `from` to `to`, both included; `from` when the range is empty.
    public func between(_ from: Int, _ to: Int) -> Int { to <= from ? from : random.nextInt(from: from, until: to + 1) }

    /// True half of the time.
    public func coin() -> Bool { random.nextBoolean() }
}
