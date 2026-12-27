import Core

extension Strings {
    /// `ms` as a person reads a duration, in the units `shownDuration` picks: "45 s",
    /// "1 min 5 s" or "2 h 5 min".
    func duration(_ ms: Int64) -> String {
        let shown = shownDuration(ms)
        if shown.hours > 0 { return format("duration_hours_minutes", shown.hours, shown.minutes) }
        if shown.minutes > 0 { return format("duration_minutes_seconds", shown.minutes, shown.seconds) }
        return format("duration_seconds", shown.seconds)
    }
}
