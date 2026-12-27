/// Where a `passage` stands in its levels as the session starts: the levels it has earned, and
/// its `perfectRun`, the latest tests in a row passed with no error at its highest level.
public struct LevelStanding: Hashable, Sendable {
    public let passage: Passage
    public let perfectRun: Int

    public init(passage: Passage, perfectRun: Int) {
        self.passage = passage
        self.perfectRun = perfectRun
    }

    /// The highest level the history has earned.
    public var reached: PassageLevel { passage.maxLevel }

    /// The level earned and not yet taken, while a test is asked at `chosen` below it; nil when
    /// there is none.
    public func ready(_ chosen: PassageLevel) -> PassageLevel? { SavedPassageEdit.ready(passage, chosen) }

    /// How many more perfect tests in a row at `chosen` earn the next level; nil when `chosen` is
    /// not the highest level earned, or that is the last level.
    public func runsLeft(_ chosen: PassageLevel) -> Int? {
        guard chosen == reached, reached != .five else { return nil }
        return max(TestRules.perfectRunToLevelUp - perfectRun, 1)
    }

    /// The standing of `passage` as `history` has it.
    public static func of(_ passage: Passage, _ history: [HistoryEntry]) -> LevelStanding {
        LevelStanding(passage: passage, perfectRun: PerfectRun.of(history, passage))
    }
}
