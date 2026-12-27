import Foundation

/// A value sqlite stores in a column or takes as an argument.
public enum SqlValue: Hashable, Sendable {
    case null
    case integer(Int64)
    case real(Double)
    case text(String)
}

/// One row of a query: its columns by name, as sqlite named them.
public struct SqlRow: Hashable, Sendable {
    public let columns: [String: SqlValue]

    public init(_ columns: [String: SqlValue]) { self.columns = columns }

    // Reading a column by name. A column the query did not name is a mistake in the app's own
    // SQL; a null read as a value is stored data the app never writes.

    public func stringOrNil(_ column: String) throws(StoredDataError) -> String? {
        switch try value(column) {
        case .null: nil
        case .text(let text): text
        case let other: throw StoredDataError("\(column) is not text: \(other)")
        }
    }

    public func string(_ column: String) throws(StoredDataError) -> String {
        guard let text = try stringOrNil(column) else { throw StoredDataError("\(column) is null") }
        return text
    }

    public func int64OrNil(_ column: String) throws(StoredDataError) -> Int64? {
        switch try value(column) {
        case .null: nil
        case .integer(let number): number
        case let other: throw StoredDataError("\(column) is not a whole number: \(other)")
        }
    }

    public func int64(_ column: String) throws(StoredDataError) -> Int64 {
        guard let number = try int64OrNil(column) else { throw StoredDataError("\(column) is null") }
        return number
    }

    public func intOrNil(_ column: String) throws(StoredDataError) -> Int? {
        guard let number = try int64OrNil(column) else { return nil }
        guard number >= Int64(Int32.min), number <= Int64(Int32.max) else { throw StoredDataError("\(column) is too large: \(number)") }
        return Int(number)
    }

    public func int(_ column: String) throws(StoredDataError) -> Int {
        guard let number = try intOrNil(column) else { throw StoredDataError("\(column) is null") }
        return number
    }

    public func boolean(_ column: String) throws(StoredDataError) -> Bool { try int(column) != 0 }

    private func value(_ column: String) throws(StoredDataError) -> SqlValue {
        guard let value = columns[column] else { throw StoredDataError("no column \(column)") }
        return value
    }
}

/// An open sqlite database, as the stores and the migration runner use it. On the phone it is
/// `SqliteDatabase`; the Windows tests use a twin. One database is used by one thread at a time:
/// `Storage` runs every touch of it on its executor under one lock.
public protocol SqlDatabase: AnyObject {
    /// The schema version kept in the file's own `user_version` header.
    func version() throws(DatabaseError) -> Int

    func setVersion(_ version: Int) throws(DatabaseError)

    /// Runs one statement; sqlite runs only the first statement of a string.
    func execute(_ sql: String, _ arguments: [SqlValue]) throws(DatabaseError)

    func query(_ sql: String, _ arguments: [SqlValue]) throws(DatabaseError) -> [SqlRow]

    /// Runs `work` in one transaction, which may sit inside another. If `work` throws, none of
    /// its writes are kept; nor are any of the outer transaction's, at its end, even when the
    /// outer work catches the failure and goes on.
    func inTransaction<T>(_ work: () throws -> T) throws -> T

    /// Writes a consistent copy of the database to `target`, a new file, at its current version.
    func writeCopy(to target: URL) throws(DatabaseError)

    func close()
}

extension SqlDatabase {
    public func execute(_ sql: String) throws(DatabaseError) { try execute(sql, []) }

    public func query(_ sql: String) throws(DatabaseError) -> [SqlRow] { try query(sql, []) }
}

// Binding the app's values: an absent one is null, a flag is 0 or 1, as sqlite stores them.
extension SqlValue {
    static func of(_ text: String?) -> SqlValue { text.map(SqlValue.text) ?? .null }

    static func of(_ number: Int?) -> SqlValue { number.map { .integer(Int64($0)) } ?? .null }

    static func of(_ number: Int64?) -> SqlValue { number.map(SqlValue.integer) ?? .null }

    static func of(_ flag: Bool) -> SqlValue { .integer(flag ? 1 : 0) }
}
