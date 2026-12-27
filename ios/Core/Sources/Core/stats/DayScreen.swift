/// Where the day screen goes: to the nearest day trained before or after the one shown, known only
/// once that day's summary is loaded. The screen draws it.
public enum DayScreen {
    /// Whether `summary`, an answer of a load, is of `day`, the day shown: an answer for a day
    /// left since is not shown.
    public static func shows(_ summary: DaySummary, on day: LocalDate) -> Bool { summary.day == day }

    /// The nearest day trained before (or, `forward`, after) `day`, by its loaded `summary`; nil
    /// when there is none, or `summary` is not of `day` yet.
    public static func neighbour(_ day: LocalDate, _ summary: DaySummary?, forward: Bool) -> LocalDate? {
        guard let summary, summary.day == day else { return nil }
        return forward ? summary.dayAfter : summary.dayBefore
    }

    /// Whether `a` and `b` are of one Monday-to-Sunday week, so the week strip stands between them.
    public static func sameWeek(_ a: LocalDate, _ b: LocalDate) -> Bool { WeekTotals.monday(a) == WeekTotals.monday(b) }

    /// The day a saved day screen showed, `saved` as it wrote it; `today` when none was saved.
    public static func day(saved: String?, today: LocalDate) -> LocalDate { saved.flatMap(LocalDate.parse) ?? today }

    /// The Monday-to-Sunday week that holds `day`, for the week strip.
    public static func week(_ day: LocalDate) -> [LocalDate] {
        let monday = WeekTotals.monday(day)
        return (0..<7).map { monday.plusDays(Int64($0)) }
    }
}
