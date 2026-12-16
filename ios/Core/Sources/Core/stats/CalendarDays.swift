import Foundation

/// What the calendar shows: the `time` trained on each day, and each month's totals from the
/// `history` of every day, its tests included, and the `passages`, deleted ones too (nil when they
/// could not be read).
public final class CalendarDays: Sendable {
    public let time: TrainedTime
    private let history: HistoryDays
    private let passages: [Passage]?

    public init(_ history: HistoryDays, _ passages: [Passage]?) {
        self.history = history
        self.passages = passages
        time = TrainedTime.of(history)
    }

    /// What was trained in `month`.
    public func totals(_ month: YearMonth) throws -> MonthTotals { try MonthTotals.of(history, passages, month) }

    /// Reads the calendar's days in `zone`. Disk work: run it through `Storage`.
    public static func load(_ parts: Storage.Parts, zone: TimeZone) throws -> CalendarDays {
        let history = try parts.history.days(zone, testsFrom: .min)
        // When a stored passage cannot be read, the verses are left out rather than the calendar.
        let passages: [Passage]?
        do {
            passages = try parts.passages.allWithDeleted()
        } catch is StoredDataError {
            passages = nil
        }
        return CalendarDays(history, passages)
    }
}
