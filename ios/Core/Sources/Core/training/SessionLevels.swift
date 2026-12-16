/// How training moves a passage's levels: down when the person steps back, up when a run earns it.
public enum SessionLevels {
    /// `passage` stepped back to `level`, or to its highest level earned when that is lower: asked
    /// there from now on, and the levels above it to be earned again.
    public static func stepBack(_ passage: Passage, _ level: PassageLevel) -> Passage {
        let back = min(level, passage.maxLevel)
        var stepped = passage
        stepped.level = back
        stepped.maxLevel = back
        stepped.levelUpAvailable = false
        stepped.levelReachedAt = passage.levelReachedAt.filter { $0.key <= back }
        return stepped
    }

    /// `passage` trained at the level it has earned and not yet taken; the same passage when none
    /// is offered.
    public static func take(_ passage: Passage) -> Passage {
        guard passage.levelUpAvailable, passage.level < passage.maxLevel else { return passage }
        var taken = passage
        taken.level = passage.maxLevel
        taken.levelUpAvailable = false
        return taken
    }

    /// `passage` after a session, with `history` holding its tests: the next level earned at
    /// `now` once its perfect run reaches `TestRules.perfectRunToLevelUp`, and taken at once when
    /// `autoLevelUp` is on, else offered. The same passage when nothing is earned.
    public static func afterSession(_ passage: Passage, _ history: [HistoryEntry], autoLevelUp: Bool, now: Int64) -> Passage {
        guard let earned = PassageLevel(rawValue: passage.maxLevel.rawValue + 1),
            PerfectRun.of(history, passage) >= TestRules.perfectRunToLevelUp
        else { return passage }
        var raised = passage
        raised.maxLevel = earned
        raised.level = autoLevelUp ? earned : passage.level
        raised.levelUpAvailable = !autoLevelUp
        raised.levelReachedAt[earned] = now
        return raised
    }
}
