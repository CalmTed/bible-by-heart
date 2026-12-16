import Foundation

/// How long a passage rests before training brings it again, read from its history alone. A day
/// trained with no slip, once at least `growsFrom` of its rest has passed, lengthens the rest to
/// the next of `days`; a day with any slip shortens it to the one before; both start the new rest
/// that day. A clean day sooner changes nothing: the rest runs on from where it began. A
/// passage's first day trained starts it at the first. Repeating a passage every so many days,
/// set by the person, takes its place (`RepeatEvery`).
public enum SpacedGap {
    /// The rests in days, shortest first; the last one is never lengthened.
    public static let days = [1, 3, 7, 14, 30, 60, 120, 240, 365]

    /// The share of its rest after which a clean day lengthens it. Under 1, so a passage a
    /// session takes a little before its turn, to mix in some not due, still grows.
    public static let growsFrom = 0.5

    /// Where a passage stands: its rest `days` at `step`, begun on `restFrom`, and `lastDay`, the
    /// last day it was trained, which is never before it.
    public struct Standing: Hashable, Sendable {
        public let step: Int
        public let restFrom: LocalDate
        public let lastDay: LocalDate

        public init(step: Int, restFrom: LocalDate, lastDay: LocalDate? = nil) {
            self.step = step
            self.restFrom = restFrom
            self.lastDay = lastDay ?? restFrom
        }

        /// The rest in days.
        public var days: Int { SpacedGap.days[step] }

        /// The first day the passage is due again.
        public var dueDay: LocalDate { restFrom.plusDays(Int64(days)) }

        /// Whether the passage is due on `today`.
        public func dueOn(_ today: LocalDate) -> Bool { today >= dueDay }

        /// How much of its rest has passed on `today`: 0 the day it began, 1 the day it is due,
        /// more when overdue.
        public func restPassed(_ today: LocalDate) -> Double { share(restFrom, today) }

        /// How much of its rest has gone by on `today` since it was last trained.
        public func sinceTrained(_ today: LocalDate) -> Double { share(lastDay, today) }

        private func share(_ from: LocalDate, _ today: LocalDate) -> Double {
            Double(max(today.epochDay - from.epochDay, 0)) / Double(days)
        }
    }

    /// The standing after the tests `outcomes` of one passage, in `zone`; nil when it has none.
    public static func of(_ outcomes: [TestOutcome], _ zone: TimeZone) -> Standing? {
        let byDay = Dictionary(grouping: outcomes) { LocalDate.of($0.at, in: zone) }
        var standing: Standing?
        for day in byDay.keys.sorted() {
            standing = after(standing, day, slipped: byDay[day]?.contains { $0.slipped } ?? false)
        }
        return standing
    }

    /// The standing after a day trained, `day`, `slipped` or clean, from `before` (nil for never
    /// trained).
    public static func after(_ before: Standing?, _ day: LocalDate, slipped: Bool) -> Standing {
        guard let before else { return Standing(step: 0, restFrom: day) }
        if slipped { return Standing(step: max(before.step - 1, 0), restFrom: day) }
        if before.restPassed(day) >= growsFrom { return Standing(step: min(before.step + 1, days.count - 1), restFrom: day) }
        return Standing(step: before.step, restFrom: before.restFrom, lastDay: day)
    }

    /// The rest in days a passage's tests `outcomes` in `zone` lengthened to in the session from
    /// `sessionStart` to `sessionEnd`: nil when the session did not lengthen it.
    public static func grewTo(_ outcomes: [TestOutcome], _ sessionStart: Int64, _ sessionEnd: Int64, _ zone: TimeZone) -> Int? {
        let before = of(outcomes.filter { $0.at < sessionStart }, zone)
        guard let after = of(outcomes.filter { $0.at <= sessionEnd }, zone), let earlier = before, after.step > earlier.step else {
            return nil
        }
        return after.days
    }
}
