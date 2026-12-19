import Foundation

/// How long before midnight a training still counts for the day it began on, as a whole.
let lateStartMs: Int64 = 5 * 60_000

/// How long after its start a late training keeps the day it began on. A training left open and
/// gone on with later than that counts for the day it went on.
let lateTrainingMs: Int64 = 3 * 3_600_000

/// The calendar day, in the person's own time zone `zone`, a test finished at `finishedAt` counts
/// for: the day it finished on, or the day before when its training began in the last
/// `lateStartMs` of that day, for `lateTrainingMs` from its start. `sessionStart` gives when the
/// training began; it is asked only for a test finished soon after midnight. Days are dates, never
/// spans of milliseconds: a day around a daylight-saving change lasts 23 or 25 hours, and a test
/// late in the evening counts for that evening wherever the phone is.
func testDay(_ finishedAt: Int64, zone: TimeZone, sessionStart: () throws -> Int64) rethrows -> LocalDate {
    let day = LocalDate.of(finishedAt, in: zone)
    if finishedAt - day.start(in: zone) >= lateTrainingMs { return day }
    let start = try sessionStart()
    if finishedAt - start >= lateTrainingMs { return day }
    return lateDay(start, zone: zone) ?? day
}

/// The day a training begun at `start` counts for as a whole; nil when it did not begin just before midnight.
func lateDay(_ start: Int64, zone: TimeZone) -> LocalDate? {
    let day = LocalDate.of(start, in: zone)
    return day.plusDays(1).start(in: zone) - start <= lateStartMs ? day : nil
}

extension HistoryEntry {
    /// When the test began.
    var startedAt: Int64 { tries.first?.startedAt ?? createdAt }

    /// When the test finished: its last try's end.
    var finishedAt: Int64 { tries.last?.finishedAt ?? createdAt }
}

/// When the training of the tests `session` began: the earliest first try among them; `otherwise`
/// with no tests. A missed test comes back later in its training, so the first one finished is not
/// always the first one asked.
func sessionStart(_ session: [HistoryEntry], otherwise: Int64) -> Int64 { session.map(\.startedAt).min() ?? otherwise }

/// The days tests count for in `zone`, by `testDay`; `sessionOf` gives every test of a session.
final class TestDays {
    private let zone: TimeZone
    private let sessionOf: (String) throws -> [HistoryEntry]
    private var starts: [String: Int64] = [:]

    init(_ zone: TimeZone, _ sessionOf: @escaping (String) throws -> [HistoryEntry]) {
        self.zone = zone
        self.sessionOf = sessionOf
    }

    func of(_ test: HistoryEntry) throws -> LocalDate {
        try testDay(test.finishedAt, zone: zone) {
            if let known = starts[test.sessionId] { return known }
            let start = sessionStart(try sessionOf(test.sessionId), otherwise: test.startedAt)
            starts[test.sessionId] = start
            return start
        }
    }
}
