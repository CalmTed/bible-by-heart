/// Which levels a passage can be tested at: those it has earned, or every level a session asks
/// at in developer mode, in every build.
public enum OpenLevels {
    /// The highest level a passage that earned `earned` can be tested at.
    public static func highest(_ earned: PassageLevel, developerMode: Bool) -> PassageLevel {
        developerMode ? TrainingPlan.highestAsked : min(earned, TrainingPlan.highestAsked)
    }
}
