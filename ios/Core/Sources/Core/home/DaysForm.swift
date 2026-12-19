/// The forms home shows the days trained in, the smallest first; each covers the `weeks` up to
/// this one. Which of them fits how much the person trains is decided by `of` alone.
public enum DaysForm: Int, CaseIterable, Sendable {
    /// A bar a day, this week only.
    case week

    /// A heatmap with a row a week.
    case month

    /// A heatmap with a column a week, as on the stats screen.
    case months

    public var weeks: Int {
        switch self {
        case .week: 1
        case .month: 5
        case .months: 16
        }
    }

    /// How many days up to today are looked at to choose this form.
    public var period: Int { weeks * Self.daysAWeek }

    private static let daysAWeek = 7
    private static let percent = 100

    /// A form comes once at least this share of its period's days, in percent, were trained.
    private static let comesAt = 34

    /// A form that came stays while at least this share, in percent, is trained. The room under
    /// `comesAt` takes several days to cross, so the form never turns there and back from one day
    /// to the next.
    private static let staysAt = 25

    /// The form that fits a person who trained on `trained`, as of `today`: the biggest that comes
    /// or stays (see `comesAt`, `staysAt`), followed from the first day trained on, so the same
    /// days always give the same form and nothing has to be stored.
    public static func of(_ trained: Set<LocalDate>, today: LocalDate) -> DaysForm {
        guard var day = trained.min() else { return .week }
        var counts = allCases.map { _ in 0 }
        var form = DaysForm.week
        while day <= today {
            for f in allCases {
                if trained.contains(day) { counts[f.rawValue] += 1 }
                if trained.contains(day.plusDays(-Int64(f.period))) { counts[f.rawValue] -= 1 }
            }
            form =
                allCases.last { next in
                    let share = next.rawValue <= form.rawValue ? staysAt : comesAt
                    return counts[next.rawValue] * percent >= share * next.period
                } ?? .week
            day = day.plusDays(1)
        }
        return form
    }
}
