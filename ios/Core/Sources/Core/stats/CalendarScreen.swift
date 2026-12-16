/// Where the calendar goes: the arrows and a sideways swipe go to the nearest month before or
/// after with a day trained, and nowhere until the days are known. The screen draws it.
public enum CalendarScreen {
    /// The nearest month before (or, `forward`, after) `month` with a day trained in `time`; nil
    /// when there is none or the days are not loaded yet.
    public static func neighbour(_ month: YearMonth, _ time: TrainedTime?, forward: Bool) -> YearMonth? {
        guard let time else { return nil }
        return forward ? time.monthAfter(month) : time.monthBefore(month)
    }

    /// The month a saved calendar showed, `saved` as it wrote it; `now` when none was saved.
    public static func month(saved: String?, now: YearMonth) -> YearMonth { saved.flatMap(YearMonth.parse) ?? now }
}
