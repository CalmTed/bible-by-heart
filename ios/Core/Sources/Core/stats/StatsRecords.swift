import Foundation

/// A passage that rose to `level` on `day` (at the moment `at`); its `name` as shown.
public struct LevelUp: Hashable, Sendable {
    public let name: String
    public let level: PassageLevel
    public let day: LocalDate
    public let at: Int64

    public init(name: String, level: PassageLevel, day: LocalDate, at: Int64) {
        self.name = name
        self.level = level
        self.day = day
        self.at = at
    }
}

/// The milestones of all training, for the stats screen: the way to the next one of each kind
/// (`milestones`, see `Milestone.progress`) and the `recentLevelUps`, newest first. Error counts
/// are never part of them.
public struct StatsRecords: Hashable, Sendable {
    public let milestones: [Milestone.Progress]
    public let recentLevelUps: [LevelUp]

    public init(milestones: [Milestone.Progress], recentLevelUps: [LevelUp]) {
        self.milestones = milestones
        self.recentLevelUps = recentLevelUps
    }

    /// How many level-ups the list shows.
    public static let recentLevelUpsShown = 3

    /// The records as of `now` in `zone`, of `history` and `passages`, deleted ones too; `streak`
    /// is the days in a row as of `now`. `nameOf` gives a passage's address as shown. A level-up
    /// of a deleted passage is left out.
    public static func of(
        _ history: HistoryDays,
        _ passages: [Passage],
        _ streak: Streak,
        now: Int64,
        zone: TimeZone,
        nameOf: (Passage) -> String
    ) -> StatsRecords {
        StatsRecords(
            milestones: Milestone.progress(history, passages, streak, now: now, zone: zone),
            recentLevelUps: recentLevelUps(history, passages, now: now, zone: zone, nameOf: nameOf)
        )
    }

    /// The latest level-ups of the passages not deleted, each level above the first, up to `now`.
    private static func recentLevelUps(
        _ history: HistoryDays, _ passages: [Passage], now: Int64, zone: TimeZone, nameOf: (Passage) -> String
    ) -> [LevelUp] {
        var ups: [(passage: Passage, level: PassageLevel, at: Int64, order: Int)] = []
        for passage in passages where !passage.deleted {
            // In level order, so equal moments keep one order on every run.
            for level in PassageLevel.allCases {
                guard level != .one, let at = passage.levelReachedAt[level], at <= now else { continue }
                ups.append((passage, level, at, ups.count))
            }
        }
        // Stable, as Kotlin's sortedByDescending: equal moments keep the passages' order.
        return ups.sorted { $0.at != $1.at ? $0.at > $1.at : $0.order < $1.order }
            .prefix(recentLevelUpsShown)
            .map { LevelUp(name: nameOf($0.passage), level: $0.level, day: history.dayOf($0.at, zone: zone), at: $0.at) }
    }
}
