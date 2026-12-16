/// This week on home as of `today`: each day's total in `metric`, Monday to Sunday, and what the
/// summary line under the bars says of them. Error counts are never part of it.
public struct HomeWeek: Hashable, Sendable {
    public let days: [DayTotal]
    public let metric: WeeklyMetric
    public let today: LocalDate

    public init(days: [DayTotal], metric: WeeklyMetric, today: LocalDate) {
        self.days = days
        self.metric = metric
        self.today = today
    }

    /// Everything trained this week, in `metric`.
    public var total: Int { days.reduce(0) { $0 + $1.total } }

    public var daysTrained: Int { days.filter(\.trained).count }
}
