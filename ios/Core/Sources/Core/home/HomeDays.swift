/// The days trained as home shows them as of `today`: the `form` that fits how much the person
/// trains, each of its `days` with its total in `metric`, whole weeks from Monday to Sunday, and
/// what the summary line under them says. Error counts are never part of it.
public struct HomeDays: Hashable, Sendable {
    public let form: DaysForm
    public let days: [DayTotal]
    public let metric: WeeklyMetric
    public let today: LocalDate

    public init(form: DaysForm, days: [DayTotal], metric: WeeklyMetric, today: LocalDate) {
        self.form = form
        self.days = days
        self.metric = metric
        self.today = today
    }

    /// Everything trained on the days shown, in `metric`.
    public var total: Int { days.reduce(0) { $0 + $1.total } }

    public var daysTrained: Int { days.filter(\.trained).count }

    /// From this day on `of` needs the tests of every day.
    public static func testsFrom(_ today: LocalDate) -> LocalDate {
        WeekTotals.firstDay(today, weeks: DaysForm.allCases.map(\.weeks).max() ?? 1)
    }

    /// The days of `history` up to `today`, counted in `metric` as `WeekTotals.of` counts them.
    public static func of(_ history: HistoryDays, _ passages: [Passage], _ metric: WeeklyMetric, today: LocalDate) throws -> HomeDays {
        let form = DaysForm.of(Set(history.time.keys), today: today)
        return HomeDays(
            form: form, days: try WeekTotals.of(history, passages, metric, today: today, weeks: form.weeks), metric: metric, today: today)
    }
}
