import Foundation

/// Opens a sqlite database file and brings it up to a `Schema`. The schema version is stored in
/// the file's own `user_version` header. Disk work: call it on the task executor, never on the
/// main thread.
public enum Database {
    /// Added to the database's name for the copy kept before a migration.
    private static let snapshotSuffix = ".before-migration"

    /// Opens `file` through `open`, creating it when missing, and runs the migrations it still
    /// needs. Each migration runs in its own transaction together with the version it sets, so a
    /// failure or a killed process leaves the file at the last version that finished, and the
    /// next open continues from there. Before the first migration of an existing database, a copy
    /// of the file at its last version is kept beside it; if the copy cannot be kept, no
    /// migration runs. On a failure the file is closed and the error is thrown.
    public static func open(
        _ file: URL,
        schema: Schema,
        with open: (URL) throws -> SqlDatabase
    ) throws -> SqlDatabase {
        // sqlite creates the file but not its folder, which a fresh install does not have yet.
        try FileManager.default.createDirectory(at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
        let db = try open(file)
        do {
            let current = try db.version()
            let pending = try schema.pendingFrom(current)
            if !pending.isEmpty && current > 0 { try keepCopy(db, at: snapshotFile(file)) }
            for (version, migration) in pending {
                try db.inTransaction { () throws in
                    for statement in migration.statements { try db.execute(statement) }
                    try db.setVersion(version)
                }
            }
        } catch {
            db.close()
            throw error
        }
        return db
    }

    /// The copy kept beside `file` before a migration; it is replaced by the next one.
    public static func snapshotFile(_ file: URL) -> URL {
        file.deletingLastPathComponent().appendingPathComponent(file.lastPathComponent + snapshotSuffix)
    }

    /// Keeps a consistent copy of `db` at `target`, replacing the copy there. The copy is written
    /// to a temporary file beside `target` and moved over it, so `target` is either the previous
    /// copy or the new one, never half written.
    public static func keepCopy(_ db: SqlDatabase, at target: URL) throws {
        let files = FileManager.default
        let temp = target.deletingLastPathComponent().appendingPathComponent(target.lastPathComponent + ".tmp")
        try? files.removeItem(at: temp)
        defer { try? files.removeItem(at: temp) }
        try db.writeCopy(to: temp)
        try replace(target, with: temp)
    }

    /// Puts the file `source` in the place of `target`, a file or nothing. A folder in its place
    /// is never replaced.
    static func replace(_ target: URL, with source: URL) throws {
        let files = FileManager.default
        var isFolder: ObjCBool = false
        if files.fileExists(atPath: target.path, isDirectory: &isFolder) {
            if isFolder.boolValue { throw DatabaseError.file("a folder is where the copy goes: \(target.lastPathComponent)") }
            _ = try files.replaceItemAt(target, withItemAt: source)
        } else {
            try files.moveItem(at: source, to: target)
        }
    }

    /// Deletes the journal and the write-ahead files sqlite keeps beside `file`. A journal left
    /// behind would be applied to a different database put in place of `file`, so it goes with it.
    public static func deleteSidecars(_ file: URL) {
        for suffix in ["-journal", "-wal", "-shm"] {
            try? FileManager.default.removeItem(at: URL(fileURLWithPath: file.path + suffix))
        }
    }
}
