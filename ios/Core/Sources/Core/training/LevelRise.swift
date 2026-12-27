/// How far levels rise by themselves: up to `target` when `automatic`, else not at all, each level
/// earned being offered instead. A level earned past the target waits: the passage stays where it
/// is, nothing offers the level, and the person can still pick it by hand, which is never undone.
public struct LevelRise: Hashable, Sendable {
    public let automatic: Bool
    public let target: PassageLevel

    public init(automatic: Bool, target: PassageLevel) {
        self.automatic = automatic
        self.target = target
    }

    public static func of(_ settings: Settings) -> LevelRise {
        LevelRise(automatic: settings.autoLevelUp, target: (settings.levelTarget ?? .unchosen).level)
    }

    /// Whether a passage that earned `level` moves to it by itself.
    public func takes(_ level: PassageLevel) -> Bool { automatic && level <= target }

    /// Whether the level `passage` earned and did not take waits past the target.
    private func waits(_ passage: Passage) -> Bool { automatic && passage.levelUpAvailable && passage.maxLevel > target }

    /// `passage` as a screen shows it: a level that waits past the target is not offered. Never stored.
    public func shown(_ passage: Passage) -> Passage {
        guard waits(passage) else { return passage }
        var shown = passage
        shown.levelUpAvailable = false
        return shown
    }

    /// `passage` at the level it earned and did not take, when it rises to it by itself; else the same passage.
    public func raised(_ passage: Passage) -> Passage { takes(passage.maxLevel) ? SessionLevels.take(passage) : passage }

    /// Raises every passage whose level waited and no longer does. Disk work: run it through `Storage`.
    public static func raiseWaiting(_ parts: Storage.Parts, _ rise: LevelRise) throws {
        for passage in try parts.passages.all() {
            let raised = rise.raised(passage)
            if raised != passage { try parts.passages.save(raised) }
        }
    }
}
