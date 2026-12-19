import Foundation

/// What was trained on each calendar day, in one time zone: every screen that counts days, time
/// or sessions reads them from here. A test counts for its day (`testDay`) with all its tries (`timeMs`).
/// Counted from the history rows by `of`, or read from the totals stored beside them by
/// `HistoryStore.days`; both give the same.
public struct HistoryDays: Hashable, Sendable {
    /// Every day with any test, with the time its tests took in milliseconds.
    public var time: [LocalDate: Int64]
    /// How many tests each day trained had, every day included.
    public var testCounts: [LocalDate: Int]
    /// The sessions with a test on each day trained; a session over midnight counts on both days.
    public var sessionsByDay: [LocalDate: Int]
    /// The sessions in all, each once.
    public var sessions: Int
    /// From this day on, `tests` holds every day trained; nil when it holds none.
    public var testsFrom: LocalDate?
    /// How many tests each passage had on a day, by passage id, for the days from `testsFrom`.
    public var tests: [LocalDate: [String: Int]]
    /// When the last test of each day that ran past midnight finished; a day that ended in time is left out.
    public var lateUntil: [LocalDate: Int64]

    public static let empty = HistoryDays(time: [:], testCounts: [:], sessionsByDay: [:], sessions: 0, testsFrom: nil, tests: [:])

    public init(
        time: [LocalDate: Int64],
        testCounts: [LocalDate: Int],
        sessionsByDay: [LocalDate: Int],
        sessions: Int,
        testsFrom: LocalDate?,
        tests: [LocalDate: [String: Int]],
        lateUntil: [LocalDate: Int64] = [:]
    ) {
        self.time = time
        self.testCounts = testCounts
        self.sessionsByDay = sessionsByDay
        self.sessions = sessions
        self.testsFrom = testsFrom
        self.tests = tests
        self.lateUntil = lateUntil
    }

    /// The days trained, oldest first.
    public var days: [LocalDate] { time.keys.sorted() }

    /// The first day trained; nil with no training.
    public var first: LocalDate? { time.keys.min() }

    /// The first moment after `day` in `zone`: midnight, or the end of the training that ran past it.
    public func endOf(_ day: LocalDate, zone: TimeZone) -> Int64 {
        lateUntil[day].map { $0 + 1 } ?? day.plusDays(1).start(in: zone)
    }

    /// The day the moment `at` counts for in `zone`, such as a level reached then.
    public func dayOf(_ at: Int64, zone: TimeZone) -> LocalDate {
        let day = LocalDate.of(at, in: zone)
        let before = day.plusDays(-1)
        return lateUntil[before] != nil && at < endOf(before, zone: zone) ? before : day
    }

    /// How many tests each passage had on `day`, by passage id; `day` must be one `tests` covers.
    public func testsOn(_ day: LocalDate) throws(InvalidValue) -> [String: Int] {
        guard let testsFrom, day >= testsFrom else { throw InvalidValue("the tests of \(day) were not read") }
        return tests[day] ?? [:]
    }

    /// These days as if the tests `removed`, every one counted here, never happened. `testsFrom`
    /// covers each of their days. `sessionOf` gives every test of a session, so a session keeps a
    /// day while another of its tests is on it.
    public func without(
        _ removed: [HistoryEntry],
        zone: TimeZone,
        sessionOf: @escaping (String) throws -> [HistoryEntry]
    ) throws -> HistoryDays {
        if removed.isEmpty { return self }
        let testDays = TestDays(zone, sessionOf)
        var kept = self
        for entry in removed {
            let day = try testDays.of(entry)
            guard let testsFrom, day >= testsFrom else { throw InvalidValue("the tests of \(day) were not read") }
            guard var byPassage = kept.tests[day], let tests = byPassage[entry.passageId], let count = kept.testCounts[day] else {
                throw InvalidValue("a removed test of \(day) was not counted")
            }
            byPassage[entry.passageId] = tests == 1 ? nil : tests - 1
            kept.time[day, default: 0] -= entry.timeMs()
            kept.testCounts[day] = count == 1 ? nil : count - 1
            if byPassage.isEmpty {
                kept.tests[day] = nil
                kept.time[day] = nil
            } else {
                kept.tests[day] = byPassage
            }
        }
        let removedIds = Set(removed.map(\.id))
        for (sessionId, gone) in Dictionary(grouping: removed, by: \.sessionId) {
            let left = try sessionOf(sessionId).filter { !removedIds.contains($0.id) }
            if left.isEmpty { kept.sessions -= 1 }
            for (day, goneOnDay) in try Dictionary(grouping: gone, by: testDays.of) {
                let leftOnDay = try left.filter { try testDays.of($0) == day }
                if goneOnDay.contains(where: { $0.finishedAt == lateUntil[day] }) {
                    kept.lateUntil[day] = leftOnDay.map(\.finishedAt).filter { LocalDate.of($0, in: zone) != day }.max()
                }
                if !leftOnDay.isEmpty { continue }
                guard let sessions = kept.sessionsByDay[day] else { throw InvalidValue("a removed session of \(day) was not counted") }
                kept.sessionsByDay[day] = sessions == 1 ? nil : sessions - 1
            }
        }
        return kept
    }

    /// The days of `history`, which holds every test of its sessions, in `zone`, the tests of every day included.
    public static func of(_ history: [HistoryEntry], zone: TimeZone) -> HistoryDays {
        var time: [LocalDate: Int64] = [:]
        var sessions: [LocalDate: Set<String>] = [:]
        var tests: [LocalDate: [String: Int]] = [:]
        var lateUntil: [LocalDate: Int64] = [:]
        let starts = Dictionary(grouping: history, by: \.sessionId).mapValues { sessionStart($0, otherwise: 0) }
        for entry in history {
            let day = testDay(entry.finishedAt, zone: zone) { starts[entry.sessionId] ?? entry.startedAt }
            if day != LocalDate.of(entry.finishedAt, in: zone) { lateUntil[day] = max(lateUntil[day] ?? 0, entry.finishedAt) }
            time[day, default: 0] += entry.timeMs()
            sessions[day, default: []].insert(entry.sessionId)
            tests[day, default: [:]][entry.passageId, default: 0] += 1
        }
        return HistoryDays(
            time: time,
            testCounts: tests.mapValues { $0.values.reduce(0, +) },
            sessionsByDay: sessions.mapValues(\.count),
            sessions: Set(history.map(\.sessionId)).count,
            testsFrom: .min,
            tests: tests,
            lateUntil: lateUntil
        )
    }
}
