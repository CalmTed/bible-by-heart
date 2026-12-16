/// The device's log, never synced. Only the newest `kept` entries stay: each append drops the
/// older ones in the same transaction, so the table never grows past that. Disk work: run it on
/// the task executor, through `Storage`.
public final class LogStore {
    /// How many of the newest entries the log keeps.
    public static let kept = 500

    private let db: SqlDatabase

    init(_ db: SqlDatabase) { self.db = db }

    /// Adds `entry` and drops the entries older than the newest `kept`.
    public func append(_ entry: LogEntry) throws {
        try db.inTransaction {
            try db.execute(
                "INSERT INTO app_log (id, created_at, kind, tag, message) VALUES (?, ?, ?, ?, ?)",
                [.text(entry.id), .integer(entry.createdAt), .text(entry.kind.rawValue), .text(entry.tag), .text(entry.message)]
            )
            try db.execute(
                "DELETE FROM app_log WHERE rowid IN (SELECT rowid FROM app_log ORDER BY rowid DESC LIMIT -1 OFFSET \(Self.kept))"
            )
        }
    }

    /// The kept entries, newest first.
    public func newest() throws -> [LogEntry] {
        try db.query("SELECT * FROM app_log ORDER BY rowid DESC").map { row in
            let kind = try row.string("kind")
            return LogEntry(
                id: try row.string("id"),
                createdAt: try row.int64("created_at"),
                kind: try stored(LogKind(rawValue: kind), "log kind \(kind)"),
                tag: try row.string("tag"),
                message: try row.string("message")
            )
        }
    }

    /// Drops every entry.
    public func clear() throws {
        try db.execute("DELETE FROM app_log")
    }
}
