import Foundation

/// Anonymous statistics, off until the person turns them on: once a day the totals of the days that
/// are over go to bbh-api, which adds them to everybody's. No account, id, passage or text goes with
/// them. A phone that syncs sends none, as the account's tests are counted there.
///
/// Days are UTC days by the time a test finished, as the server counts the synced accounts' days;
/// they are not the days the person sees. The one thing stored is the first day not sent yet, nil
/// while the statistics are off: a day is taken off the phone's list before it is sent, so that no
/// day is ever counted twice.
public enum AnonymousStatistics {
    /// How many days back a phone that was offline still sends; the server takes no older ones.
    public static let daysBack: Int64 = 30

    /// What was done on `day`.
    public struct Day: Hashable, Sendable {
        public let day: LocalDate
        public let tests: Int
        public let trainings: Int
        public let reached: Int

        public init(day: LocalDate, tests: Int, trainings: Int, reached: Int) {
            self.day = day
            self.tests = tests
            self.trainings = trainings
            self.reached = reached
        }
    }

    /// The `days` to send, and where to begin again (`from`) when they could not go.
    public struct Taken: Hashable, Sendable {
        public let from: LocalDate
        public let until: LocalDate
        public let days: [Day]
    }

    public static func utcDay(_ at: Int64) -> LocalDate { LocalDate.of(at, in: .gmt) }

    /// The first day whose totals are to go on `today`, when none has gone since `from`.
    public static func firstDay(from: LocalDate, today: LocalDate) -> LocalDate { max(from, today.plusDays(-daysBack)) }

    /// The totals of each day from `from` until the day before `today`, the earliest first; a day
    /// without a test is left out. A passage counts on the day it first reached `target`, also when
    /// it was deleted since; one joined into another does not, as the one it became carries on.
    public static func days(
        tests: [HistoryEntry], passages: [Passage], target: PassageLevel, from: LocalDate, today: LocalDate
    ) -> [Day] {
        let reachedOn = passages.filter { $0.joinedInto == nil }.compactMap { $0.levelReachedAt[target].map(utcDay) }
        let reached = Dictionary(grouping: reachedOn) { $0 }.mapValues(\.count)
        return Dictionary(grouping: tests) { utcDay($0.createdAt) }
            .filter { day, _ in day >= from && day < today }
            .sorted { $0.key < $1.key }
            .map { day, done in
                Day(day: day, tests: done.count, trainings: Set(done.map(\.sessionId)).count, reached: reached[day] ?? 0)
            }
    }

    /// Whether the person turned them on. Disk work: run it through `Storage`.
    public static func isOn(_ parts: Storage.Parts) throws -> Bool { try parts.device.statisticsFrom() != nil }

    /// Turns them on, beginning with today, or off. Disk work: run it through `Storage`.
    public static func turn(_ parts: Storage.Parts, on: Bool, now: Int64) throws {
        try parts.inTransaction {
            if try on != isOn(parts) { try parts.device.setStatisticsFrom(on ? utcDay(now) : nil) }
        }
    }

    /// Takes the days to send off the phone's list; nil when there are none. While the phone syncs
    /// the list begins tomorrow, so that no day the account has is sent once sync is off again. Disk
    /// work: run it through `Storage`.
    public static func take(_ parts: Storage.Parts, now: Int64) throws -> Taken? {
        try parts.inTransaction {
            guard let from = try parts.device.statisticsFrom() else { return nil }
            let today = utcDay(now)
            if try parts.device.syncChoice() == .on {
                let tomorrow = today.plusDays(1)
                if from != tomorrow { try parts.device.setStatisticsFrom(tomorrow) }
                return nil
            }
            guard from < today else {
                // Only a clock that was ahead leaves a day this far off; waiting for it would send nothing for as long.
                if from > today.plusDays(1) { try parts.device.setStatisticsFrom(today) }
                return nil
            }
            try parts.device.setStatisticsFrom(today)
            let first = firstDay(from: from, today: today)
            let tests = try parts.history.since(first.start(in: .gmt))
            let target = LevelRise.of(try parts.settings.read()).target
            let due = days(tests: tests, passages: try parts.passages.allWithDeleted(), target: target, from: first, today: today)
            return due.isEmpty ? nil : Taken(from: first, until: today, days: due)
        }
    }

    /// Puts the days of `taken` back on the list, unless it was changed since. Disk work: run it through `Storage`.
    public static func giveBack(_ parts: Storage.Parts, _ taken: Taken) throws {
        try parts.inTransaction {
            if try parts.device.statisticsFrom() == taken.until { try parts.device.setStatisticsFrom(taken.from) }
        }
    }

    /// Sends `days`; false when they surely were not counted, so they can go another time. The server
    /// is asked first whether it answers, so a phone that is offline finds out before anything is
    /// sent; after that a lost answer counts as sent. The call blocks: run it on the task executor.
    public static func send(_ api: ApiClient, _ days: [Day]) -> Bool {
        guard case .ok = api.call(.get, .healthcheck) else { return false }
        switch api.call(.post, .statisticsAdd, body: body(days)) {
        case .ok, .noAnswer: return true
        // Days the server cannot take, as when the phone's clock is wrong, would be refused every time.
        case .refused(let status, _): return status == 400
        case .incompatible: return false
        }
    }

    public static func body(_ days: [Day]) -> JsonValue {
        var body = JsonObject()
        body["days"] = .array(
            days.map { done in
                var day = JsonObject()
                day["day"] = .string(done.day.description)
                day["tests"] = .integer(Int64(done.tests))
                day["trainings"] = .integer(Int64(done.trainings))
                day["reached"] = .integer(Int64(done.reached))
                return .object(day)
            })
        return .object(body)
    }
}
