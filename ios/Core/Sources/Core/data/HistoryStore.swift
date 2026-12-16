import Foundation

/// The history of finished tests. Entries are only appended: sqlite refuses changing or
/// deleting one. Beside the entries it keeps each day's totals, counted in one time zone, so a
/// screen that counts days reads a row a day instead of every entry, and each passage's newest
/// entry's session and time, so a screen asking when a passage was last trained or what its last
/// session was reads a row a passage. Disk work: run it on the task executor, through `Storage`.
public final class HistoryStore {
    /// The entries `newestUntil` reads at once; a session rarely trains a passage more often.
    private static let newestPage = 16

    /// The most passage ids one query names, well under sqlite's limit of query arguments.
    private static let idsAtOnce = 500

    private let db: SqlDatabase
    private let device: DeviceStore

    init(_ db: SqlDatabase, device: DeviceStore) {
        self.db = db
        self.device = device
    }

    /// Adds `entry` and counts it into its day's totals. An entry with the same id already stored
    /// is refused with an error, and nothing of it is kept.
    public func append(_ entry: HistoryEntry) throws {
        try db.inTransaction {
            try db.execute(
                "INSERT INTO history (id, created_at, session_id, passage_id, level, tries, question, error_count, "
                    + "error_kinds, wrong_addresses, wrong_passage_ids, wrong_words) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                [
                    .text(entry.id), .integer(entry.createdAt), .text(entry.sessionId), .text(entry.passageId),
                    .of(entry.level.code), .text(HistoryJson.tries(entry.tries)), .text(HistoryJson.question(entry.question)),
                    .of(entry.errorCount), .text(HistoryJson.errorKinds(entry.errorKinds)),
                    .text(HistoryJson.addresses(entry.wrongAddresses)), .text(HistoryJson.ids(entry.wrongPassageIds)),
                    .text(HistoryJson.wrongWords(entry.wrongWords)),
                ]
            )
            // Totals not counted yet, or counted in a zone this phone cannot name, are counted anew when read.
            if let zone = try device.historyDaysZone().flatMap(TimeZone.init(identifier:)) {
                let day = SqlValue.integer(testDay(entry.tries, createdAt: entry.createdAt, zone: zone).epochDay)
                let time = SqlValue.integer(timeMs(entry.tries))
                try db.execute(
                    "UPDATE history_days SET tests = tests + 1, time_ms = time_ms + ? WHERE day = ? AND passage_id = ?",
                    [time, day, .text(entry.passageId)]
                )
                try db.execute(
                    "INSERT OR IGNORE INTO history_days (day, passage_id, tests, time_ms) VALUES (?, ?, 1, ?)",
                    [day, .text(entry.passageId), time]
                )
                try db.execute(
                    "INSERT OR IGNORE INTO history_day_sessions (day, session_id) VALUES (?, ?)",
                    [day, .text(entry.sessionId)]
                )
            }
            // An entry made at the same time as the newest one was added after it, so it is newer.
            try db.execute(
                "UPDATE history_latest SET session_id = ?, created_at = ? WHERE passage_id = ? AND created_at <= ?",
                [.text(entry.sessionId), .integer(entry.createdAt), .text(entry.passageId), .integer(entry.createdAt)]
            )
            try db.execute(
                "INSERT OR IGNORE INTO history_latest (passage_id, session_id, created_at) VALUES (?, ?, ?)",
                [.text(entry.passageId), .text(entry.sessionId), .integer(entry.createdAt)]
            )
        }
    }

    /// Every entry, oldest first; entries made in the same millisecond in the order added.
    public func all() throws -> [HistoryEntry] { try entries("SELECT * FROM history ORDER BY created_at, rowid") }

    /// The entries made at `from` or later, in the order of `all`.
    public func since(_ from: Int64) throws -> [HistoryEntry] {
        try entries("SELECT * FROM history WHERE created_at >= ? ORDER BY created_at, rowid", [.integer(from)])
    }

    /// The entries made from `from` up to, not including, `until`, in the order of `all`.
    public func between(_ from: Int64, _ until: Int64) throws -> [HistoryEntry] {
        try entries(
            "SELECT * FROM history WHERE created_at >= ? AND created_at < ? ORDER BY created_at, rowid",
            [.integer(from), .integer(until)]
        )
    }

    /// The entries of `passageId`, in the order of `all`.
    public func ofPassage(_ passageId: String) throws -> [HistoryEntry] {
        try entries("SELECT * FROM history WHERE passage_id = ? ORDER BY created_at, rowid", [.text(passageId)])
    }

    /// The entries of the session `sessionId`, in the order of `all`.
    public func session(_ sessionId: String) throws -> [HistoryEntry] {
        try entries("SELECT * FROM history WHERE session_id = ? ORDER BY created_at, rowid", [.text(sessionId)])
    }

    /// Whether `passageId` has an entry of a session other than `sessionId` made from `from` to `until`, both included.
    public func testedInOtherSession(_ passageId: String, _ sessionId: String, from: Int64, until: Int64) throws -> Bool {
        let rows = try db.query(
            "SELECT EXISTS (SELECT 1 FROM history WHERE passage_id = ? AND created_at BETWEEN ? AND ? AND session_id <> ?) AS found",
            [.text(passageId), .integer(from), .integer(until), .text(sessionId)]
        )
        return try rows.first?.int("found") == 1
    }

    /// The entries of `passageIds` in which a wrong word or a wrong address was given, in the order of `all`.
    public func withWrongAnswers(_ passageIds: [String]) throws -> [HistoryEntry] {
        var found: [HistoryEntry] = []
        for ids in Self.chunks(passageIds) {
            found += try entries(
                "SELECT * FROM history WHERE passage_id IN (\(Self.marks(ids.count))) AND (wrong_words <> ? OR wrong_addresses <> ?) "
                    + "ORDER BY created_at, rowid",
                ids.map(SqlValue.text) + [.text(HistoryJson.wrongWords([])), .text(HistoryJson.addresses([]))]
            )
        }
        return Self.oldestFirst(found)
    }

    /// When each passage with any history was last trained: the time of its latest entry, by passage id.
    public func lastTrainedAt() throws -> [String: Int64] {
        var times: [String: Int64] = [:]
        for row in try db.query("SELECT passage_id, created_at FROM history_latest") {
            times[try row.string("passage_id")] = try row.int64("created_at")
        }
        return times
    }

    /// How many of each passage's `recent` latest entries have any error, by passage id; a passage
    /// none of whose latest entries has one is left out.
    public func recentSlips(_ recent: Int) throws -> [String: Int] {
        // A passage at a time: its latest entries are read by rowid off its index, never its whole history.
        let rows = try db.query(
            "SELECT l.passage_id AS passage_id, (SELECT COUNT(*) FROM history h WHERE h.error_count > 0 AND h.rowid IN "
                + "(SELECT rowid FROM history WHERE passage_id = l.passage_id ORDER BY created_at DESC, rowid DESC LIMIT \(recent))) AS slips "
                + "FROM history_latest l"
        )
        var slips: [String: Int] = [:]
        for row in rows {
            let count = try row.int("slips")
            if count > 0 { slips[try row.string("passage_id")] = count }
        }
        return slips
    }

    /// When each test of `passageIds` was made and whether it slipped, oldest first, by passage id;
    /// a passage with no history is left out. Only two small columns are read, never a test's tries.
    public func outcomes(_ passageIds: [String]) throws -> [String: [TestOutcome]] {
        var byPassage: [String: [TestOutcome]] = [:]
        for ids in Self.chunks(passageIds) {
            let rows = try db.query(
                "SELECT passage_id, created_at, error_count > 0 AS slipped FROM history WHERE passage_id IN (\(Self.marks(ids.count))) "
                    + "ORDER BY created_at, rowid",
                ids.map(SqlValue.text)
            )
            for row in rows {
                byPassage[try row.string("passage_id"), default: []].append(
                    TestOutcome(at: try row.int64("created_at"), slipped: try row.boolean("slipped"))
                )
            }
        }
        return byPassage
    }

    /// The newest entries of `passageId`, newest first, down to and with the first for which
    /// `last` is true; every one of them when none is.
    public func newestUntil(_ passageId: String, last: (HistoryEntry) -> Bool) throws -> [HistoryEntry] {
        var newestFirst: [HistoryEntry] = []
        // A page at a time, so a long history is not read whole for its newest entries.
        var page = 0
        while true {
            let entries = try entries(
                "SELECT * FROM history WHERE passage_id = ? ORDER BY created_at DESC, rowid DESC "
                    + "LIMIT \(Self.newestPage) OFFSET \(page * Self.newestPage)",
                [.text(passageId)]
            )
            for entry in entries {
                newestFirst.append(entry)
                if last(entry) { return newestFirst }
            }
            if entries.count < Self.newestPage { return newestFirst }
            page += 1
        }
    }

    /// The entries of each of `passageIds` in the session it was last trained in, oldest first, by
    /// passage id; a passage with no history is left out. The session is that of the passage's
    /// newest entry.
    public func latestSessions(_ passageIds: [String]) throws -> [String: [HistoryEntry]] {
        var found: [HistoryEntry] = []
        for ids in Self.chunks(passageIds) {
            // The unary plus keeps sqlite on the session index: a passage's index reads its every entry.
            found += try entries(
                "SELECT h.* FROM history_latest l JOIN history h ON h.session_id = l.session_id AND +h.passage_id = l.passage_id "
                    + "WHERE l.passage_id IN (\(Self.marks(ids.count))) ORDER BY h.created_at, h.rowid",
                ids.map(SqlValue.text)
            )
        }
        return Dictionary(grouping: found, by: \.passageId)
    }

    /// The days trained in `zone`, with each passage's tests on the days from `testsFrom` on (on
    /// none when nil). Totals counted in another zone are first counted anew from every entry.
    public func days(_ zone: TimeZone, testsFrom: LocalDate?) throws -> HistoryDays {
        if try device.historyDaysZone() != zone.identifier { try recount(zone) }
        var time: [LocalDate: Int64] = [:]
        var testCounts: [LocalDate: Int] = [:]
        for row in try db.query("SELECT day, SUM(time_ms) AS time_ms, SUM(tests) AS tests FROM history_days GROUP BY day") {
            let day = LocalDate(epochDay: try row.int64("day"))
            time[day] = try row.int64("time_ms")
            testCounts[day] = try row.int("tests")
        }
        var sessionsByDay: [LocalDate: Int] = [:]
        for row in try db.query("SELECT day, COUNT(*) AS sessions FROM history_day_sessions GROUP BY day") {
            sessionsByDay[LocalDate(epochDay: try row.int64("day"))] = try row.int("sessions")
        }
        let sessions = try db.query("SELECT COUNT(DISTINCT session_id) AS sessions FROM history_day_sessions").first?.int("sessions") ?? 0
        var tests: [LocalDate: [String: Int]] = [:]
        if let testsFrom {
            let rows = try db.query("SELECT day, passage_id, tests FROM history_days WHERE day >= ?", [.integer(testsFrom.epochDay)])
            for row in rows {
                tests[LocalDate(epochDay: try row.int64("day")), default: [:]][try row.string("passage_id")] = try row.int("tests")
            }
        }
        return HistoryDays(
            time: time, testCounts: testCounts, sessionsByDay: sessionsByDay, sessions: sessions, testsFrom: testsFrom, tests: tests
        )
    }

    /// Counts every entry's day in `zone` anew, all or nothing, and keeps `zone` as the zone of the totals.
    private func recount(_ zone: TimeZone) throws {
        try db.inTransaction {
            struct DayPassage: Hashable {
                let day: Int64
                let passageId: String
            }
            struct DaySession: Hashable {
                let day: Int64
                let sessionId: String
            }
            // Per day and passage: the tests and their time.
            var totals: [DayPassage: (tests: Int64, time: Int64)] = [:]
            var sessions = Set<DaySession>()
            for row in try db.query("SELECT passage_id, session_id, created_at, tries FROM history") {
                let tries = try HistoryJson.tries(try row.string("tries"))
                let day = testDay(tries, createdAt: try row.int64("created_at"), zone: zone).epochDay
                let key = DayPassage(day: day, passageId: try row.string("passage_id"))
                let total = totals[key] ?? (0, 0)
                totals[key] = (total.tests + 1, total.time + timeMs(tries))
                sessions.insert(DaySession(day: day, sessionId: try row.string("session_id")))
            }
            try db.execute("DELETE FROM history_days")
            try db.execute("DELETE FROM history_day_sessions")
            for (key, total) in totals {
                try db.execute(
                    "INSERT INTO history_days (day, passage_id, tests, time_ms) VALUES (?, ?, ?, ?)",
                    [.integer(key.day), .text(key.passageId), .integer(total.tests), .integer(total.time)]
                )
            }
            for session in sessions {
                try db.execute(
                    "INSERT INTO history_day_sessions (day, session_id) VALUES (?, ?)",
                    [.integer(session.day), .text(session.sessionId)]
                )
            }
            try device.setHistoryDaysZone(zone.identifier)
        }
    }

    private func entries(_ sql: String, _ arguments: [SqlValue] = []) throws -> [HistoryEntry] {
        try db.query(sql, arguments).map(read)
    }

    private func read(_ row: SqlRow) throws -> HistoryEntry {
        let id = try row.string("id")
        return HistoryEntry(
            id: id,
            createdAt: try row.int64("created_at"),
            sessionId: try row.string("session_id"),
            passageId: try row.string("passage_id"),
            level: try stored(TestLevel.of(try row.int("level")), "test level of history entry \(id)"),
            tries: try HistoryJson.tries(try row.string("tries")),
            question: try HistoryJson.question(try row.string("question")),
            errorCount: try row.int("error_count"),
            errorKinds: try HistoryJson.errorKinds(try row.string("error_kinds")),
            wrongAddresses: try HistoryJson.addresses(try row.string("wrong_addresses")),
            wrongPassageIds: try HistoryJson.ids(try row.string("wrong_passage_ids")),
            wrongWords: try HistoryJson.wrongWords(try row.string("wrong_words"))
        )
    }

    /// `ids` without repeats, in groups one query can name.
    private static func chunks(_ ids: [String]) -> [[String]] {
        var seen = Set<String>()
        let distinct = ids.filter { seen.insert($0).inserted }
        return stride(from: 0, to: distinct.count, by: idsAtOnce).map { Array(distinct[$0..<min($0 + idsAtOnce, distinct.count)]) }
    }

    private static func marks(_ count: Int) -> String { Array(repeating: "?", count: count).joined(separator: ", ") }

    /// `entries` from several queries in the order of `all`: oldest first, each query's order kept
    /// among entries made at the same time.
    private static func oldestFirst(_ entries: [HistoryEntry]) -> [HistoryEntry] {
        entries.enumerated().sorted { ($0.element.createdAt, $0.offset) < ($1.element.createdAt, $1.offset) }.map(\.element)
    }
}
