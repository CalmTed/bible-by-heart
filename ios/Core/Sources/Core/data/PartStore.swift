/// The records of one part (passages, tags or train modes) in their table. Disk work: run it on
/// the task executor, through `Storage`.
///
/// A deleted record stays as a tombstone, so the deletion reaches the other devices; reading
/// skips tombstones. Every write sets the record's `updatedAt` to the store's clock, and always
/// past the time it had: a phone clock set back never makes a newer change look older in a sync.
public final class PartStore<T: Sendable> {
    private let db: SqlDatabase
    private let clock: @Sendable () -> Int64
    private let table: String
    private let rows: PartRows<T>
    private let writes: LocalWrites

    init(_ db: SqlDatabase, clock: @escaping @Sendable () -> Int64, table: String, rows: PartRows<T>, writes: LocalWrites = LocalWrites()) {
        self.db = db
        self.clock = clock
        self.table = table
        self.rows = rows
        self.writes = writes
    }

    /// Every record that is not deleted, in the order they were first saved.
    public func all() throws -> [T] { try query("SELECT * FROM \(table) WHERE deleted = 0 ORDER BY rowid") }

    /// Every record, tombstones too, in the order they were first saved: for counting what a
    /// deleted record still stands for, such as the verses of its passage's tests.
    public func allWithDeleted() throws -> [T] { try query("SELECT * FROM \(table) ORDER BY rowid") }

    /// Whether there is no record that is not deleted; reads no record.
    public func isEmpty() throws -> Bool {
        try db.query("SELECT 1 AS live FROM \(table) WHERE deleted = 0 LIMIT 1").isEmpty
    }

    /// The record with `id`; nil when there is none or it is deleted.
    public func get(_ id: String) throws -> T? {
        try query("SELECT * FROM \(table) WHERE id = ? AND deleted = 0", .text(id)).first
    }

    /// Stores `record` as a live record, new or replacing the one with its id, and returns it as
    /// stored, with its new `updatedAt`. A tombstone with that id comes back to life.
    @discardableResult
    public func save(_ record: T) throws -> T {
        try db.inTransaction {
            let id = rows.id(record)
            let stored = try storedUpdatedAt(id)
            let saved = rows.live(record, next(after: stored))
            let columns = try rows.write(saved)
            let values = columns.map(\.1)
            if stored == nil {
                let names = columns.map(\.0).joined(separator: ", ")
                let marks = Array(repeating: "?", count: columns.count).joined(separator: ", ")
                try db.execute("INSERT INTO \(table) (\(names)) VALUES (\(marks))", values)
            } else {
                let assignments = columns.map { "\($0.0) = ?" }.joined(separator: ", ")
                try db.execute("UPDATE \(table) SET \(assignments) WHERE id = ?", values + [.text(id)])
            }
            writes.add()
            return saved
        }
    }

    /// Stores `record` as it came from the account, with its own `updatedAt`, deletion and the record
    /// it was joined into, new or replacing the one with its id.
    public func putSynced(_ record: T) throws {
        try db.inTransaction {
            let id = rows.id(record)
            let columns = try rows.write(record)
            let values = columns.map(\.1)
            if try storedUpdatedAt(id) == nil {
                let names = columns.map(\.0).joined(separator: ", ")
                let marks = Array(repeating: "?", count: columns.count).joined(separator: ", ")
                try db.execute("INSERT INTO \(table) (\(names)) VALUES (\(marks))", values)
            } else {
                let assignments = columns.map { "\($0.0) = ?" }.joined(separator: ", ")
                try db.execute("UPDATE \(table) SET \(assignments) WHERE id = ?", values + [.text(id)])
            }
        }
    }

    /// Marks the record with `id` deleted. False when there is no live record with that id.
    @discardableResult
    public func delete(_ id: String) throws -> Bool {
        try db.inTransaction {
            // Only the flag and the time are read, so a record whose other columns are unreadable can still be deleted.
            let rows = try db.query("SELECT deleted, updated_at FROM \(table) WHERE id = ?", [.text(id)])
            guard let row = rows.first else { return false }
            if try row.boolean("deleted") { return false }
            try db.execute(
                "UPDATE \(table) SET deleted = 1, updated_at = ? WHERE id = ?",
                [.integer(next(after: try row.int64("updated_at"))), .text(id)]
            )
            writes.add()
            return true
        }
    }

    private func storedUpdatedAt(_ id: String) throws -> Int64? {
        try db.query("SELECT updated_at FROM \(table) WHERE id = ?", [.text(id)]).first?.int64("updated_at")
    }

    private func next(after stored: Int64?) -> Int64 {
        let now = clock()
        if let stored, stored >= now { return stored + 1 }
        return now
    }

    private func query(_ sql: String, _ arguments: SqlValue...) throws -> [T] {
        try db.query(sql, arguments).map(rows.read)
    }
}
