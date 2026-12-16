/// A database's tables, described as the ordered list of migrations that builds them. The
/// schema version is the number of migrations: a fresh install runs all of them, an older
/// database runs only those after its own version. A migration, once shipped, never changes;
/// a change to the tables is a migration added at the end.
public struct Schema: Sendable {
    public let migrations: [Migration]

    public init(_ migrations: [Migration]) { self.migrations = migrations }

    public var version: Int { migrations.count }

    /// The migrations a database at `current` still needs, each with the version it brings the
    /// database to. A database newer than this schema was written by a later app version and is
    /// refused, because running this version's code on it could damage it.
    public func pendingFrom(_ current: Int) throws(DatabaseError) -> [(version: Int, migration: Migration)] {
        guard current >= 0 else { throw .negativeVersion(current) }
        guard current <= version else { throw .newer(found: current, known: version) }
        return migrations.dropFirst(current).enumerated().map { (version: current + $0.offset + 1, migration: $0.element) }
    }

    /// This schema as it stood at `version`: its first `version` migrations; nil for a version it
    /// never had.
    public func upTo(_ version: Int) -> Schema? {
        guard (0...self.version).contains(version) else { return nil }
        return Schema(Array(migrations.prefix(version)))
    }
}

/// One step of a `Schema`: SQL statements run together, all or none. Each statement is its own
/// argument: sqlite runs only the first statement of a string.
public struct Migration: Equatable, Sendable {
    public let statements: [String]

    public init(_ statements: String...) { self.statements = statements }
}

/// A database that cannot be opened as the app's.
public enum DatabaseError: Error, Equatable, CustomStringConvertible {
    /// Written by a later app version, at schema version `found`, newer than the `known` one.
    case newer(found: Int, known: Int)
    /// A version header below zero, which sqlite never writes.
    case negativeVersion(Int)
    /// The copy kept before a migration, or another file the database needs, could not be written.
    case file(String)
    /// sqlite refused a statement or a call, with its message.
    case sqlite(code: Int32, message: String)

    public var description: String {
        switch self {
        case .newer(let found, let known): "database version \(found) is newer than this app's schema version \(known)"
        case .negativeVersion(let version): "a database version is never negative: \(version)"
        case .file(let reason): reason
        case .sqlite(let code, let message): "sqlite \(code): \(message)"
        }
    }
}
