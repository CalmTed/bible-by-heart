/// What was trained in one month: the time its tests took, the verses tested (nil when the
/// passages could not be read), the sessions and the days trained. Error counts are never part of it.
public struct MonthTotals: Hashable, Sendable {
    public let timeMs: Int64
    public let verses: Int?
    public let sessions: Int
    public let daysTrained: Int

    public init(timeMs: Int64, verses: Int?, sessions: Int, daysTrained: Int) {
        self.timeMs = timeMs
        self.verses = verses
        self.sessions = sessions
        self.daysTrained = daysTrained
    }

    /// The totals of `month` from `history`, whose tests cover the month, each day counted as
    /// home counts a week's days; verses from `passages`, deleted ones too, as their tests still
    /// count. A session over midnight counts on both its days, as on home.
    public static func of(_ history: HistoryDays, _ passages: [Passage]?, _ month: YearMonth) throws -> MonthTotals {
        let dates = month.days
        let sessions = try WeekTotals.days(history, [], .sessions, dates)
        return MonthTotals(
            timeMs: dates.reduce(0) { $0 + (history.time[$1] ?? 0) },
            verses: try passages.map { try WeekTotals.days(history, $0, .verses, dates).reduce(0) { $0 + $1.total } },
            sessions: sessions.reduce(0) { $0 + $1.total },
            daysTrained: sessions.filter(\.trained).count
        )
    }
}
