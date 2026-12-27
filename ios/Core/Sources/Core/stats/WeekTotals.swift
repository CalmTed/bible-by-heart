/// How much was trained on one `date`, in the metric the totals were asked in; `trained` when any
/// test counts for that day, even one that adds nothing to the total.
public struct DayTotal: Hashable, Sendable {
    public let date: LocalDate
    public let total: Int
    public let trained: Bool

    public init(date: LocalDate, total: Int, trained: Bool) {
        self.date = date
        self.total = total
        self.trained = trained
    }
}

/// What was trained on each day of one or more weeks. Error counts are never part of it.
public enum WeekTotals {
    private static let msPerMinute: Int64 = 60_000

    /// Monday to Sunday of the `weeks` up to the one `today` falls in, each day with its total in `metric`: the
    /// verses of every test's passage (a passage tested twice counts twice), the minutes of every
    /// try rounded up once for the whole day, or the sessions trained in. A deleted passage keeps
    /// its address, so its tests still count their verses. For verses, `history` holds the tests
    /// of those weeks.
    public static func of(_ history: HistoryDays, _ passages: [Passage], _ metric: WeeklyMetric, today: LocalDate, weeks: Int = 1) throws
        -> [DayTotal]
    {
        let first = firstDay(today, weeks: weeks)
        return try days(history, passages, metric, (0..<weeks * 7).map { first.plusDays(Int64($0)) })
    }

    /// The Monday the `weeks` up to the week of `today` begin with.
    public static func firstDay(_ today: LocalDate, weeks: Int) -> LocalDate { monday(today).plusDays(-Int64(7 * (weeks - 1))) }

    /// The Monday of the week `day` falls in.
    public static func monday(_ day: LocalDate) -> LocalDate {
        // 1970-01-01, epoch day 0, was a Thursday: three days after a Monday.
        let sinceMonday = (day.epochDay + 3) % 7
        return day.plusDays(-(sinceMonday < 0 ? sinceMonday + 7 : sinceMonday))
    }

    /// Each of `dates` with its total in `metric`, counted as `of` counts a week's days. For
    /// verses, `history` holds the tests of `dates`.
    public static func days(_ history: HistoryDays, _ passages: [Passage], _ metric: WeeklyMetric, _ dates: [LocalDate]) throws
        -> [DayTotal]
    {
        let byId = Dictionary(passages.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        return try dates.map { date in
            let time = history.time[date]
            let total: Int
            switch metric {
            case .verses:
                total = try history.testsOn(date).reduce(0) { sum, tested in
                    sum + tested.value * (byId[tested.key].map { $0.address.verseCount(Numbering.of($0.translationId)) } ?? 0)
                }
            case .minutes:
                let ms = time ?? 0
                total = Int(ms <= 0 ? 0 : (ms + msPerMinute - 1) / msPerMinute)
            case .sessions:
                total = history.sessionsByDay[date] ?? 0
            }
            return DayTotal(date: date, total: total, trained: time != nil)
        }
    }
}
