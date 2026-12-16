import Foundation

/// When the reminder comes. The usual time is learned from the last month of training: the hour
/// trained in most often, then the five-minute slot in that hour, and the reminder comes ten
/// minutes before that slot. A reminder is never set for a day already trained.
public enum ReminderTimes {
    /// The usual time when there is no recent training to learn it from.
    public static let fallback = LocalTime(checked: 8, 0)

    private static let lookbackDays: Int64 = 30
    private static let slotMinutes = 5
    private static let leadMinutes = 10
    private static let searchDays = 366
    private static let dayMs: Int64 = 24 * 60 * 60 * 1000

    /// The first moment `usualTime` learns from: a test is read from a day earlier, since its last
    /// try may finish after it is stored.
    public static func lookbackStart(_ now: Int64) -> Int64 { now - (lookbackDays + 1) * dayMs }

    /// The usual time of day the person trains, learned from the tests of `history`, which holds
    /// at least those since `lookbackStart`, finished in the last month before `now`.
    public static func usualTime(_ history: [HistoryEntry], now: Int64, zone: TimeZone) -> LocalTime {
        let since = now - lookbackDays * dayMs
        let times = history.map(finishedAt).filter { $0 >= since && $0 <= now }.map { time(of: $0, in: zone) }
        guard let hour = mostCommon(times.map(\.hour)),
            let slot = mostCommon(times.filter { $0.hour == hour }.map { $0.minute / slotMinutes })
        else { return fallback }
        return LocalTime(checked: hour, max(0, slot * slotMinutes - leadMinutes))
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

    private static func finishedAt(_ entry: HistoryEntry) -> Int64 { entry.tries.last?.finishedAt ?? entry.createdAt }

    /// The value that comes up most; a tie goes to the smaller value, so the result is always the same.
    private static func mostCommon(_ values: [Int]) -> Int? {
        var counts: [Int: Int] = [:]
        for value in values { counts[value, default: 0] += 1 }
        return counts.min { a, b in a.value != b.value ? a.value > b.value : a.key < b.key }?.key
    }
}
