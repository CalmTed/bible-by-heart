/// What the levels' sheet of a training test offers: the levels that can be picked and the one
/// ready to take. The sheet draws them; this says which.
public enum LevelSheet {
    /// The highest level the person can pick for `test`, as `OpenLevels` says: the highest earned
    /// that a session can ask at, or in `developerMode` every level a session can ask at.
    public static func pickable(_ test: AskedTest, developerMode: Bool) -> PassageLevel {
        OpenLevels.highest(test.standing.reached, developerMode: developerMode)
    }

    /// The level ready to take for `test`, offered only once the session can ask at it.
    public static func ready(_ test: AskedTest) -> PassageLevel? {
        guard let ready = test.standing.ready(test.level), ready <= TrainingPlan.highestAsked else { return nil }
        return ready
    }
}
