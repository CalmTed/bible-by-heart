import Foundation

/// A run of days in a row: how many (`days`) and the `last` of them.
public struct Run: Hashable, Sendable {
    public let days: Int
    public let last: LocalDate

    public init(_ days: Int, last: LocalDate) {
        self.days = days
        self.last = last
    }
}

/// The calendar days the person trained on, in their own time zone (see `HistoryEntry.day`).
public struct TrainedDays: Sendable {
    private let days: Set<LocalDate>

    /// How many days were trained in all.
    public var count: Int { days.count }

    /// Whether the person trained on `day`.
    public func contains(_ day: LocalDate) -> Bool { days.contains(day) }

    /// The run of days in a row that ends today or yesterday, so a streak stays alive until a
    /// whole day is missed. `Streak.today` says whether today is already part of it.
    public func streak(_ today: LocalDate) -> Streak {
        let trainedToday = days.contains(today)
        var day = trainedToday ? today : today.plusDays(-1)
        var length = 0
        while days.contains(day) {
            length += 1
            day = day.plusDays(-1)
        }
        return Streak(length, today: trainedToday)
    }

    /// The longest run of days in a row anywhere in the history, the latest one of the longest;
    /// nil with no days.
    public func bestRun() -> Run? {
        var best: Run?
        for day in days.sorted() where !days.contains(day.plusDays(-1)) {
            var length = 1
            while days.contains(day.plusDays(Int64(length))) { length += 1 }
            if best == nil || length >= (best?.days ?? 0) { best = Run(length, last: day.plusDays(Int64(length - 1))) }
        }
        return best
    }

    /// The days of `history`, in `zone`. `kept` is time to count as trained although no test is
    /// recorded in it (see `OldAppCopy.keptSpan`): every day it touches counts.
    public static func of(_ history: HistoryDays, _ zone: TimeZone, kept: ClosedRange<Int64>? = nil) -> TrainedDays {
        var days = Set(history.time.keys)
        if let kept {
            var day = LocalDate.of(kept.lowerBound, in: zone)
            let last = LocalDate.of(kept.upperBound, in: zone)
            while day <= last {
                days.insert(day)
                day = day.plusDays(1)
            }
        }
        return TrainedDays(days: days)
    }
}
