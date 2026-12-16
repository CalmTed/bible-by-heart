import Foundation

/// What home shows besides its ways on: whether there are passages to train and the days
/// trained in a row.
public struct HomeSummary: Hashable, Sendable {
    public var hasPassages: Bool
    public var streak: Streak

    public init(hasPassages: Bool, streak: Streak) {
        self.hasPassages = hasPassages
        self.streak = streak
    }

    /// The summary of `history`, the days trained in `zone`, as of `now`. When only the old
    /// app's daily copy was moved, made at `copiedAt` and moved at `movedAt`, the time between
    /// them counts as trained, so the person keeps the days in a row they had.
    public static func of(
        _ history: HistoryDays,
        hasPassages: Bool,
        copiedAt: Int64?,
        movedAt: Int64?,
        now: Int64,
        zone: TimeZone
    ) -> HomeSummary {
        let kept = copiedAt.flatMap { copied in movedAt.map { OldAppCopy.keptSpan(copiedAt: copied, movedAt: $0) } }
        let today = LocalDate.of(now, in: zone)
        return HomeSummary(hasPassages: hasPassages, streak: TrainedDays.of(history, zone, kept: kept).streak(today))
    }
}
