import Foundation

extension Int64 {
    /// Makes this `other` when that is larger.
    fileprivate mutating func raise(to other: Int64) { self = Swift.max(self, other) }
}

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
            // Totals not counted yet, or counted in a zone this phone cannot name, are counted anew when read.
            let zone = try device.historyDaysZone().flatMap(TimeZone.init(identifier:))
            let earlier = zone == nil ? [] : try session(entry.sessionId)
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
            if let zone, Self.movesEarlierTests(entry, earlier, zone) {
                try device.forgetHistoryDaysZone()
            } else if let zone {
                let testDay = testDay(entry.finishedAt, zone: zone) { sessionStart(earlier + [entry], otherwise: entry.startedAt) }
                let day = SqlValue.integer(testDay.epochDay)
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
                if testDay != LocalDate.of(entry.finishedAt, in: zone) {
                    try db.execute(
                        "UPDATE history_day_sessions SET late_until = max(ifnull(late_until, ?), ?) WHERE day = ? AND session_id = ?",
                        [.integer(entry.finishedAt), .integer(entry.finishedAt), day, .text(entry.sessionId)]
                    )
                }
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

    /// Whether `entry`, a test of the session of the tests `earlier`, can change the days they count
    /// for in `zone`: it began before them all, and by one start or the other the training began just
    /// before midnight.
    private static func movesEarlierTests(_ entry: HistoryEntry, _ earlier: [HistoryEntry], _ zone: TimeZone) -> Bool {
        let before = sessionStart(earlier, otherwise: entry.startedAt)
        let after = entry.startedAt
        return after < before && (lateDay(before, zone: zone) != nil || lateDay(after, zone: zone) != nil)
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
        let ids = try homes().members([passageId])
        return try entries(
            "SELECT * FROM history WHERE passage_id IN (\(Self.marks(ids.count))) ORDER BY created_at, rowid", ids.map(SqlValue.text))
    }

    /// The id of every entry.
    public func ids() throws -> [String] { try db.query("SELECT id FROM history").map { try $0.string("id") } }

    /// Those of `ids` an entry has.
    public func storedOf(_ ids: [String]) throws -> Set<String> {
        var found = Set<String>()
        for chunk in Self.chunks(ids) {
            for row in try db.query("SELECT id FROM history WHERE id IN (\(Self.marks(chunk.count)))", chunk.map(SqlValue.text)) {
                found.insert(try row.string("id"))
            }
        }
        return found
    }

    /// The entries whose id is not in `known`, in the order of `all`.
    public func except(_ known: Set<String>) throws -> [HistoryEntry] {
        var found: [HistoryEntry] = []
        for ids in Self.chunks(try ids().filter { !known.contains($0) }) {
            found += try entries(
                "SELECT * FROM history WHERE id IN (\(Self.marks(ids.count))) ORDER BY created_at, rowid", ids.map(SqlValue.text),
                homes: nil)
        }
        return Self.oldestFirst(found)
    }

    /// The entries of the session `sessionId`, in the order of `all`.
    public func session(_ sessionId: String) throws -> [HistoryEntry] {
        try entries("SELECT * FROM history WHERE session_id = ? ORDER BY created_at, rowid", [.text(sessionId)])
    }

    /// Whether `passageId` has an entry of a session other than `sessionId` made from `from` to `until`, both included.
    public func testedInOtherSession(_ passageId: String, _ sessionId: String, from: Int64, until: Int64) throws -> Bool {
        let ids = try homes().members([passageId])
        let rows = try db.query(
            "SELECT EXISTS (SELECT 1 FROM history WHERE passage_id IN (\(Self.marks(ids.count))) AND created_at BETWEEN ? AND ? "
                + "AND session_id <> ?) AS found",
            ids.map(SqlValue.text) + [.integer(from), .integer(until), .text(sessionId)]
        )
        return try rows.first?.int("found") == 1
    }

    /// The entries of `passageIds` in which a wrong word or a wrong address was given, in the order of `all`.
    public func withWrongAnswers(_ passageIds: [String]) throws -> [HistoryEntry] {
        let homes = try homes()
        var found: [HistoryEntry] = []
        for ids in Self.chunks(homes.members(passageIds)) {
            found += try entries(
                "SELECT * FROM history WHERE passage_id IN (\(Self.marks(ids.count))) AND (wrong_words <> ? OR wrong_addresses <> ?) "
                    + "ORDER BY created_at, rowid",
                ids.map(SqlValue.text) + [.text(HistoryJson.wrongWords([])), .text(HistoryJson.addresses([]))],
                homes: homes
            )
        }
        return Self.oldestFirst(found)
    }

    /// When each passage with any history was last trained, by its latest entry, the day in `zone`; by passage id.
    public func lastTrained(_ zone: TimeZone) throws -> [String: LastTrained] {
        let dayOf = dayBySession(zone)
        let homes = try homes()
        var latest: [String: (at: Int64, session: String)] = [:]
        for row in try db.query("SELECT passage_id, created_at, session_id FROM history_latest") {
            let home = homes.of(try row.string("passage_id"))
            let at = try row.int64("created_at")
            if (latest[home]?.at ?? Int64.min) < at { latest[home] = (at, try row.string("session_id")) }
        }
        var trained: [String: LastTrained] = [:]
        for (home, last) in latest { trained[home] = LastTrained(at: last.at, day: try dayOf(last.at, last.session)) }
        return trained
    }

    /// The day in `zone` an entry made at a time in a session counts for; a session is read once,
    /// only where its start matters.
    private func dayBySession(_ zone: TimeZone) -> (Int64, String) throws -> LocalDate {
        var starts: [String: Int64] = [:]
        return { at, sessionId in
            try testDay(at, zone: zone) {
                if let known = starts[sessionId] { return known }
                let start = sessionStart(try self.session(sessionId), otherwise: at)
                starts[sessionId] = start
                return start
            }
        }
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
        // A passage joined with its twins: the latest entries of them all together.
        for (home, ids) in try homes().groups() {
            for id in ids { slips[id] = nil }
            let count =
                try db.query(
                    "SELECT COUNT(*) AS slips FROM (SELECT error_count FROM history WHERE passage_id IN (\(Self.marks(ids.count))) "
                        + "ORDER BY created_at DESC, rowid DESC LIMIT \(recent)) WHERE error_count > 0",
                    ids.map(SqlValue.text)
                ).first?.int("slips") ?? 0
            if count > 0 { slips[home] = count }
        }
        return slips
    }

    /// When each test of `passageIds` was made, its day in `zone` and whether it slipped, oldest
    /// first, by passage id; a passage with no history is left out. Only small columns are read, a
    /// test's tries only soon after midnight, where its session's start matters.
    public func outcomes(_ passageIds: [String], zone: TimeZone) throws -> [String: [TestOutcome]] {
        let dayOf = dayBySession(zone)
        let homes = try homes()
        var byPassage: [String: [TestOutcome]] = [:]
        for ids in Self.chunks(homes.members(passageIds)) {
            let rows = try db.query(
                "SELECT passage_id, created_at, session_id, error_count > 0 AS slipped FROM history "
                    + "WHERE passage_id IN (\(Self.marks(ids.count))) ORDER BY created_at, rowid",
                ids.map(SqlValue.text)
            )
            for row in rows {
                let at = try row.int64("created_at")
                byPassage[homes.of(try row.string("passage_id")), default: []].append(
                    TestOutcome(at: at, day: try dayOf(at, try row.string("session_id")), slipped: try row.boolean("slipped"))
                )
            }
        }
        // Twins in two chunks come in two runs: each list is put in time order again, keeping the order of equal times.
        return byPassage.mapValues { outcomes in
            outcomes.enumerated().sorted { ($0.element.at, $0.offset) < ($1.element.at, $1.offset) }.map(\.element)
        }
    }

    /// The newest entries of `passageId`, newest first, down to and with the first for which
    /// `last` is true; every one of them when none is.
    public func newestUntil(_ passageId: String, last: (HistoryEntry) -> Bool) throws -> [HistoryEntry] {
        let homes = try homes()
        let ids = homes.members([passageId])
        var newestFirst: [HistoryEntry] = []
        // A page at a time, so a long history is not read whole for its newest entries.
        var page = 0
        while true {
            let entries = try entries(
                "SELECT * FROM history WHERE passage_id IN (\(Self.marks(ids.count))) ORDER BY created_at DESC, rowid DESC "
                    + "LIMIT \(Self.newestPage) OFFSET \(page * Self.newestPage)",
                ids.map(SqlValue.text),
                homes: homes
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
        let homes = try homes()
        let groups = homes.groups()
        var found: [HistoryEntry] = []
        for ids in Self.chunks(passageIds.filter { groups[$0] == nil }) {
            // The unary plus keeps sqlite on the session index: a passage's index reads its every entry.
            found += try entries(
                "SELECT h.* FROM history_latest l JOIN history h ON h.session_id = l.session_id AND +h.passage_id = l.passage_id "
                    + "WHERE l.passage_id IN (\(Self.marks(ids.count))) ORDER BY h.created_at, h.rowid",
                ids.map(SqlValue.text),
                homes: homes
            )
        }
        var sessions = Dictionary(grouping: found, by: \.passageId)
        // A passage joined with its twins: the session of the newest entry of them all.
        for home in Set(passageIds) {
            guard let ids = groups[home] else { continue }
            let marks = Self.marks(ids.count)
            guard
                let session = try db.query(
                    "SELECT session_id FROM history_latest WHERE passage_id IN (\(marks)) ORDER BY created_at DESC LIMIT 1",
                    ids.map(SqlValue.text)
                ).first?.string("session_id")
            else { continue }
            sessions[home] = try entries(
                "SELECT * FROM history WHERE session_id = ? AND passage_id IN (\(marks)) ORDER BY created_at, rowid",
                [.text(session)] + ids.map(SqlValue.text),
                homes: homes
            )
        }
        return sessions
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
        var lateUntil: [LocalDate: Int64] = [:]
        let byDay = try db.query(
            "SELECT day, COUNT(*) AS sessions, ifnull(MAX(late_until), 0) AS late_until FROM history_day_sessions GROUP BY day")
        for row in byDay {
            let day = LocalDate(epochDay: try row.int64("day"))
            sessionsByDay[day] = try row.int("sessions")
            let late = try row.int64("late_until")
            if late > 0 { lateUntil[day] = late }
        }
        let sessions = try db.query("SELECT COUNT(DISTINCT session_id) AS sessions FROM history_day_sessions").first?.int("sessions") ?? 0
        var tests: [LocalDate: [String: Int]] = [:]
        if let testsFrom {
            let rows = try db.query("SELECT day, passage_id, tests FROM history_days WHERE day >= ?", [.integer(testsFrom.epochDay)])
            let homes = try homes()
            for row in rows {
                tests[LocalDate(epochDay: try row.int64("day")), default: [:]][homes.of(try row.string("passage_id")), default: 0] +=
                    try row.int("tests")
            }
        }
        return HistoryDays(
            time: time, testCounts: testCounts, sessionsByDay: sessionsByDay, sessions: sessions, testsFrom: testsFrom, tests: tests,
            lateUntil: lateUntil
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
            var tests: [(passageId: String, sessionId: String, finishedAt: Int64, time: Int64)] = []
            var starts: [String: Int64] = [:]
            for row in try db.query("SELECT passage_id, session_id, created_at, tries FROM history") {
                let tries = try HistoryJson.tries(try row.string("tries"))
                let createdAt = try row.int64("created_at")
                let sessionId = try row.string("session_id")
                let startedAt = tries.first?.startedAt ?? createdAt
                starts[sessionId] = min(starts[sessionId] ?? startedAt, startedAt)
                tests.append((try row.string("passage_id"), sessionId, tries.last?.finishedAt ?? createdAt, timeMs(tries)))
            }
            // Per day and passage: the tests and their time.
            var totals: [DayPassage: (tests: Int64, time: Int64)] = [:]
            // Per day and session: when its last test of that day past midnight finished, 0 for none.
            var sessions: [DaySession: Int64] = [:]
            for test in tests {
                let testDay = testDay(test.finishedAt, zone: zone) { starts[test.sessionId] ?? test.finishedAt }
                let key = DayPassage(day: testDay.epochDay, passageId: test.passageId)
                let total = totals[key] ?? (0, 0)
                totals[key] = (total.tests + 1, total.time + test.time)
                let late = testDay == LocalDate.of(test.finishedAt, in: zone) ? 0 : test.finishedAt
                sessions[DaySession(day: testDay.epochDay, sessionId: test.sessionId), default: 0].raise(to: late)
            }
            try db.execute("DELETE FROM history_days")
            try db.execute("DELETE FROM history_day_sessions")
            for (key, total) in totals {
                try db.execute(
                    "INSERT INTO history_days (day, passage_id, tests, time_ms) VALUES (?, ?, ?, ?)",
                    [.integer(key.day), .text(key.passageId), .integer(total.tests), .integer(total.time)]
                )
            }
            for (session, lateUntil) in sessions {
                try db.execute(
                    "INSERT INTO history_day_sessions (day, session_id, late_until) VALUES (?, ?, nullif(?, 0))",
                    [.integer(session.day), .text(session.sessionId), .integer(lateUntil)]
                )
            }
            try device.setHistoryDaysZone(zone.identifier)
        }
    }

    /// Where each passage's tests count, read anew, as a sync may join passages between two reads.
    private func homes() throws -> PassageHomes { try PassageHomes.read(db) }

    /// The entries `sql` selects, each counted in its passage's home of `homes` (read anew when not
    /// given); as stored when `homes` is nil.
    private func entries(_ sql: String, _ arguments: [SqlValue] = []) throws -> [HistoryEntry] {
        try entries(sql, arguments, homes: try homes())
    }

    private func entries(_ sql: String, _ arguments: [SqlValue], homes: PassageHomes?) throws -> [HistoryEntry] {
        try db.query(sql, arguments).map { try read($0, homes) }
    }

    private func read(_ row: SqlRow, _ homes: PassageHomes?) throws -> HistoryEntry {
        let id = try row.string("id")
        let home = { (passageId: String) in homes?.of(passageId) ?? passageId }
        return HistoryEntry(
            id: id,
            createdAt: try row.int64("created_at"),
            sessionId: try row.string("session_id"),
            passageId: home(try row.string("passage_id")),
            level: try stored(TestLevel.of(try row.int("level")), "test level of history entry \(id)"),
            tries: try HistoryJson.tries(try row.string("tries")),
            question: try HistoryJson.question(try row.string("question")),
            errorCount: try row.int("error_count"),
            errorKinds: try HistoryJson.errorKinds(try row.string("error_kinds")),
            wrongAddresses: try HistoryJson.addresses(try row.string("wrong_addresses")),
            wrongPassageIds: try HistoryJson.ids(try row.string("wrong_passage_ids")).map(home),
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
