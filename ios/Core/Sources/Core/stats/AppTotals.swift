import Foundation

/// How many tests were taken at one passage level and how long they took in all.
public struct LevelTotal: Hashable, Sendable {
    public let tests: Int
    public let timeMs: Int64

    public init(_ tests: Int, _ timeMs: Int64) {
        self.tests = tests
        self.timeMs = timeMs
    }
}

/// An average over the days trained, never over the ones skipped. `changePercent` says how far
/// this month moved it: (now − before) / before, the average before this month as the base; nil
/// when nothing was trained before this month, so a first month never reads as a change.
public struct Average: Hashable, Sendable {
    public let ms: Int64
    public let changePercent: Int?

    public init(_ ms: Int64, _ changePercent: Int?) {
        self.ms = ms
        self.changePercent = changePercent
    }
}

/// The totals of all training, for the stats screen. Error counts are never part of them.
///
/// `score` grows as passages climb levels: each passage adds its verses × (its highest level − 1)
/// × 2. `scoreChange` is how much it grew over the last month, the score now against the score at
/// the same moment of the month before.
public struct AppTotals: Hashable, Sendable {
    public let timeMs: Int64
    public let sessions: Int
    public let dayAverage: Average
    public let score: Int
    public let scoreChange: Int

    public init(timeMs: Int64, sessions: Int, dayAverage: Average, score: Int, scoreChange: Int) {
        self.timeMs = timeMs
        self.sessions = sessions
        self.dayAverage = dayAverage
        self.score = score
        self.scoreChange = scoreChange
    }

    private static let scorePerLevel = 2
    private static let millisPerDay: Int64 = 86_400_000

    /// The totals of `history` and `passages` as of `now` in `zone`. A deleted passage's tests
    /// still count; the deleted passage itself adds nothing to the score.
    public static func of(_ history: HistoryDays, _ passages: [Passage], now: Int64, zone: TimeZone) -> AppTotals {
        let monthStart = YearMonth.of(LocalDate.of(now, in: zone)).atDay(1)
        let score = score(passages, at: now)
        return AppTotals(
            timeMs: history.time.values.reduce(0, +),
            sessions: history.sessions,
            dayAverage: average(history.time) { $0 < monthStart },
            score: score,
            scoreChange: score - Self.score(passages, at: monthBefore(now, zone))
        )
    }

    private static func average(_ totals: [LocalDate: Int64], beforeThisMonth: (LocalDate) -> Bool) -> Average {
        let now = average(totals.values.reduce(0, +), totals.count)
        let before = totals.filter { beforeThisMonth($0.key) }.values
        let then = average(before.reduce(0, +), before.count)
        if then == 0 { return Average(now, nil) }
        return Average(now, Int((100.0 * Double(now - then) / Double(then) + 0.5).rounded(.down)))
    }

    private static func average(_ sum: Int64, _ count: Int) -> Int64 { count == 0 ? 0 : sum / Int64(count) }

    /// The score as it stood at `at`: the passages added by then, at the levels reached by then.
    static func score(_ passages: [Passage], at: Int64) -> Int {
        passages.filter { !$0.deleted && $0.createdAt < at }.reduce(0) { sum, passage in
            let level = passage.levelReachedAt.filter { $0.value < at }.keys.map(\.number).max() ?? 1
            return sum + passage.address.verseCount(Numbering.of(passage.translationId)) * (level - 1) * scorePerLevel
        }
    }

    /// The same wall-clock time in `zone` a month before `now`, as Android's `minusMonths` gives
    /// it: a day the month before does not have becomes its last.
    private static func monthBefore(_ now: Int64, _ zone: TimeZone) -> Int64 {
        let date = LocalDate.of(now, in: zone)
        let sinceMidnight = now + offset(zone, now) - date.epochDay * millisPerDay
        let wall = date.plusMonths(-1).epochDay * millisPerDay + sinceMidnight
        // The zone's offset at that wall time, found from a guess a day's offset apart at most.
        let guess = wall - offset(zone, wall)
        return wall - offset(zone, guess)
    }

    private static func offset(_ zone: TimeZone, _ at: Int64) -> Int64 {
        Int64(zone.secondsFromGMT(for: Date(timeIntervalSince1970: Double(at) / 1000))) * 1000
    }
}
