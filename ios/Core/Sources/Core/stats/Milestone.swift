import Foundation

/// A whole number of something reached, worth celebrating on the day it is reached: days in a
/// row, verses and passages learned, hours trained, repetitions done. Nothing that can be beaten
/// later ("the longest", "the most in a day") is one. Error counts are never part of one.
public enum Milestone: Hashable, Sendable {
    /// The first day anything was trained.
    case firstTraining

    /// The days trained in a row reached a number, one of `streakDaySteps`.
    case streakDays(Int)

    /// The days trained in a row add up to whole months, one of `streakMonthSteps`; twelve of them
    /// are a year.
    case streakMonths(Int)

    /// The verses of the passages at level 5 passed a number, one of `verseSteps`.
    case versesLearned(Int)

    /// The passages at level 5 passed a number, one of `passageSteps`.
    case passagesLearned(Int)

    /// All the training together passed a number of hours, one of `hourSteps`.
    case trainingHours(Int)

    /// All the tests ever taken passed a number, one of `repetitionSteps`.
    case repetitions(Int)

    /// The way to the `next` milestone of one kind: `amount` reached of the `target` it needs, in
    /// days, verses, passages, milliseconds or tests.
    public struct Progress: Hashable, Sendable {
        public let next: Milestone
        public let amount: Int64
        public let target: Int64

        public init(_ next: Milestone, amount: Int64, target: Int64) {
            self.next = next
            self.amount = amount
            self.target = target
        }
    }

    /// The runs of days in a row counted in days; the others are whole months and years.
    public static let streakDaySteps = [10, 500, 1000]

    /// The steps of verses learned, up to near the Bible's 31 102 verses.
    public static let verseSteps = [5, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10_000, 20_000, 30_000]

    /// The steps of passages learned.
    public static let passageSteps = [5, 20, 50, 100, 200, 500, 1000]

    /// The steps of hours trained in all.
    public static let hourSteps = [1, 5, 10, 20, 50, 100, 200, 500, 1000]

    /// The steps of tests taken in all.
    public static let repetitionSteps = [100, 500, 1000, 2000, 5000, 10_000, 20_000, 50_000, 100_000]

    private static let hourMs: Int64 = 3_600_000
    private static let monthsInYear = 12

    /// The milestone reached today, `now` in `zone`, of `history` (no test after `now`) and
    /// `passages`, deleted ones too; `streak` is the days in a row as of `now`. When several are
    /// reached, the first in `allOf`'s order. Nil when none is.
    public static func of(_ history: HistoryDays, _ passages: [Passage], _ streak: Streak, now: Int64, zone: TimeZone) -> Milestone? {
        allOf(history, passages, streak, now: now, zone: zone).first
    }

    /// Every milestone reached on `today`, the day of `now` unless another is given, as `of` reads
    /// them, in this order: the first training, the days in a row, the verses, the passages, the hours, the repetitions; at most one of each
    /// kind, the largest step passed today. The passages' levels count as far as they were
    /// reached by `now`.
    public static func allOf(
        _ history: HistoryDays,
        _ passages: [Passage],
        _ streak: Streak,
        now: Int64,
        zone: TimeZone,
        today given: LocalDate? = nil
    ) -> [Milestone] {
        let today = given ?? LocalDate.of(now, in: zone)
        let before = Totals.of(history, passages, until: today, now: now, zone: zone)
        let after = Totals.of(history, passages, until: today.plusDays(1), now: now, zone: zone)
        let reached: [Milestone?] = [
            history.first == today ? Milestone.firstTraining : nil,
            streakReached(streak, today),
            passed(verseSteps, before.verses, after.verses).map { Milestone.versesLearned($0) },
            passed(passageSteps, before.passages, after.passages).map { Milestone.passagesLearned($0) },
            passed(hourSteps, before.timeMs, after.timeMs, unit: hourMs).map { Milestone.trainingHours($0) },
            passed(repetitionSteps, before.tests, after.tests).map { Milestone.repetitions($0) },
        ]
        return reached.compactMap { $0 }
    }

    /// The way to the next milestone of each kind as of `now` in `zone`, in `allOf`'s order
    /// without the first training; a kind past its last step is left out.
    public static func progress(_ history: HistoryDays, _ passages: [Passage], _ streak: Streak, now: Int64, zone: TimeZone) -> [Progress] {
        let today = LocalDate.of(now, in: zone)
        let totals = Totals.of(history, passages, until: today.plusDays(1), now: now, zone: zone)
        let lastDay = streak.today ? today : today.plusDays(-1)
        let first = lastDay.plusDays(-Int64(streak.days - 1))
        let ways: [Progress?] = [
            streakSteps(first, streak.days + 1).first { $0.days > streak.days }
                .map { Progress($0.milestone, amount: Int64(streak.days), target: Int64($0.days)) },
            next(verseSteps, totals.verses).map { Progress(.versesLearned($0), amount: totals.verses, target: Int64($0)) },
            next(passageSteps, totals.passages).map { Progress(.passagesLearned($0), amount: totals.passages, target: Int64($0)) },
            next(hourSteps, totals.timeMs, unit: hourMs).map {
                Progress(.trainingHours($0), amount: totals.timeMs, target: Int64($0) * hourMs)
            },
            next(repetitionSteps, totals.tests).map { Progress(.repetitions($0), amount: totals.tests, target: Int64($0)) },
        ]
        return ways.compactMap { $0 }
    }

    /// The months of the runs counted in months: one, six, then every whole year.
    public static func streakMonthSteps(upTo: Int) -> [Int] {
        [1, 6] + Array(stride(from: monthsInYear, through: upTo, by: monthsInYear))
    }

    /// The streak step `streak` closes today; a step counts only on a day trained.
    private static func streakReached(_ streak: Streak, _ today: LocalDate) -> Milestone? {
        if !streak.today || streak.days == 0 { return nil }
        let first = today.plusDays(-Int64(streak.days - 1))
        return streakSteps(first, streak.days).first { $0.days == streak.days }?.milestone
    }

    /// The streak steps of a run that began on `first`, each with the days in a row it needs,
    /// fewest first, at least up to `days`: a month closes the day before the starting date comes
    /// again, so a run that began on the 5th closes its first month on the 4th of the next.
    private static func streakSteps(_ first: LocalDate, _ days: Int) -> [(milestone: Milestone, days: Int)] {
        let months = streakMonthSteps(upTo: days / 365 * monthsInYear + monthsInYear).map { months in
            (milestone: Milestone.streakMonths(months), days: Int(first.plusMonths(months).epochDay - first.epochDay))
        }
        let inDays = streakDaySteps.map { (milestone: Milestone.streakDays($0), days: $0) }
        // Stable, as Kotlin's sortedBy: a step of days and one of months the same length keep this order.
        return (inDays + months).enumerated()
            .sorted { $0.element.days != $1.element.days ? $0.element.days < $1.element.days : $0.offset < $1.offset }
            .map(\.element)
    }

    /// The largest of `steps`, in units of `unit`, above `before` and at most `after`.
    private static func passed(_ steps: [Int], _ before: Int64, _ after: Int64, unit: Int64 = 1) -> Int? {
        steps.last { Int64($0) * unit > before && Int64($0) * unit <= after }
    }

    /// The first of `steps`, in units of `unit`, above `amount`.
    private static func next(_ steps: [Int], _ amount: Int64, unit: Int64 = 1) -> Int? {
        steps.first { Int64($0) * unit > amount }
    }
}

/// What the milestones count up to a moment: verses and passages at level 5, time trained and
/// tests taken.
private struct Totals {
    let verses: Int64
    let passages: Int64
    let timeMs: Int64
    let tests: Int64

    /// The totals of the days of `history` before `until` and of the passages, not deleted, that
    /// had reached level 5 on one of them in `zone`, by `now`.
    static func of(_ history: HistoryDays, _ passages: [Passage], until: LocalDate, now: Int64, zone: TimeZone) -> Totals {
        let learned = passages.filter { passage in
            guard !passage.deleted, passage.level == .five, let reached = passage.levelReachedAt[.five] else { return false }
            return reached <= now && history.dayOf(reached, zone: zone) < until
        }
        return Totals(
            verses: learned.reduce(0) { $0 + Int64($1.address.verseCount(Numbering.of($1.translationId))) },
            passages: Int64(learned.count),
            timeMs: history.time.filter { $0.key < until }.values.reduce(0, +),
            tests: history.testCounts.filter { $0.key < until }.values.reduce(0) { $0 + Int64($1) }
        )
    }
}
