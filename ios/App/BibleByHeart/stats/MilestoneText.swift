import Core

/// What a milestone is called: its plain `name`, and its `celebration` where it is reached.
@MainActor
enum MilestoneText {
    private static let monthsInYear = 12

    /// `milestone` celebrated in words: "100 verses learned!".
    static func celebration(_ strings: Strings, _ milestone: Milestone) -> String {
        milestone == .firstTraining
            ? strings("home_milestone_first_training") : strings.format("milestone_reached", name(strings, milestone))
    }

    /// `milestone` in words: "100 verses learned"; a run of twelve months and its multiples in years.
    static func name(_ strings: Strings, _ milestone: Milestone) -> String {
        switch milestone {
        case .firstTraining: strings("home_milestone_first_training")
        case .streakDays(let days): strings.plural("milestone_days", days)
        case .streakMonths(let months) where months % monthsInYear == 0: strings.plural("milestone_years", months / monthsInYear)
        case .streakMonths(let months): strings.plural("milestone_months", months)
        case .versesLearned(let verses): strings.plural("milestone_verses", verses)
        case .passagesLearned(let passages): strings.plural("milestone_passages", passages)
        case .trainingHours(let hours): strings.plural("milestone_hours", hours)
        case .repetitions(let tests): strings.plural("milestone_repetitions", tests)
        }
    }
}
