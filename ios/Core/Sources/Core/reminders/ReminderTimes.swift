import Foundation

/// When the reminder comes. The usual time is learned from the last month: each day trained counts
/// once, by when its first test was finished, so one long training weighs no more than a short one.
/// The time most days have near them is the usual one, and the reminder comes a little before it. A
/// reminder is never set for a day already trained.
public enum ReminderTimes {
    /// The usual time when there is no recent training to learn it from.
    public static let fallback = LocalTime(checked: 8, 0)

    private static let lookbackDays: Int64 = 30
    private static let slotMinutes = 5
    private static let nearMinutes = 45
    private static let leadMinutes = 10
    private static let searchDays = 366
    private static let dayMs: Int64 = 24 * 60 * 60 * 1000

    /// The first moment `usualTime` learns from: a test is read from a day earlier, since its last
    /// try may finish after it is stored.
    public static func lookbackStart(_ now: Int64) -> Int64 { now - (lookbackDays + 1) * dayMs }

    /// When a reminder at the usual time comes, learned from the tests of `history`, which holds
    /// at least those since `lookbackStart`, finished in the last month before `now`.
    public static func usualTime(_ history: [HistoryEntry], now: Int64, zone: TimeZone) -> LocalTime {
        let since = now - lookbackDays * dayMs
        var firstOfDays: [LocalDate: Int64] = [:]
        for finished in history.map(\.finishedAt) where finished >= since && finished <= now {
            let day = LocalDate.of(finished, in: zone)
            firstOfDays[day] = min(firstOfDays[day] ?? finished, finished)
        }
        let begun = firstOfDays.values.map { first in
            let clock = time(of: first, in: zone)
            return clock.hour * 60 + clock.minute
        }
        guard let minute = reminderMinute(begun) else { return fallback }
        return LocalTime(checked: minute / 60, minute % 60)
    }

    /// The minute of the day a reminder comes at for days whose training began at `begun`, minutes
    /// of the day too: the middle one of the largest group within `nearMinutes` of a day's time, less
    /// `leadMinutes`, down to a whole five minutes and never on the day before. Of groups as large
    /// the earliest counts; nil with no days.
    public static func reminderMinute(_ begun: [Int]) -> Int? {
        let sorted = begun.sorted()
        var group: [Int] = []
        for time in sorted {
            let near = sorted.filter { abs($0 - time) <= nearMinutes }
            if near.count > group.count { group = near }
        }
        guard !group.isEmpty else { return nil }
        let usual = group[(group.count - 1) / 2]
        return max(0, usual - leadMinutes) / slotMinutes * slotMinutes
    }

    /// The first moment after `now` at `at` on a day not in `trained`, or nil when none comes
    /// within a year.
    public static func next(_ now: Int64, zone: TimeZone, trained: TrainedDays, at: LocalTime) -> Int64? {
        var day = LocalDate.of(now, in: zone)
        for _ in 0..<searchDays {
            if !trained.contains(day), let moment = moment(day, at, in: zone), moment > now { return moment }
            day = day.plusDays(1)
        }
        return nil
    }

    /// The time of day `at` epoch milliseconds falls on in `zone`.
    public static func time(of at: Int64, in zone: TimeZone) -> LocalTime {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        let parts = calendar.dateComponents([.hour, .minute, .second], from: Date(timeIntervalSince1970: Double(at) / 1000))
        return LocalTime(checked: parts.hour ?? 0, parts.minute ?? 0, parts.second ?? 0)
    }

    /// The epoch milliseconds of `day` at `at` in `zone`; a time skipped by a clock change comes
    /// at the first moment after it.
    static func moment(_ day: LocalDate, _ at: LocalTime, in zone: TimeZone) -> Int64? {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        let start = Date(timeIntervalSince1970: Double(day.start(in: zone)) / 1000)
        guard let date = calendar.date(bySettingHour: at.hour, minute: at.minute, second: at.second, of: start) else { return nil }
        return Int64((date.timeIntervalSince1970 * 1000).rounded())
    }
}
