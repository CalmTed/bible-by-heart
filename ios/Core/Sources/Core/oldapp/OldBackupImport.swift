import Foundation

/// Restores a backup file the old app exported (`.bbhbackup`, or a `.json` copy of one) over the
/// whole state. The file is either the envelope the old app wrote (`app`, `exportedAt`,
/// `stateVersion`, and the state under `state`), or a bare state; any version the old app wrote
/// is converted forward by `OldStateConverter`.
///
/// The converted records go into a new database beside the live one, which replaces the live one
/// only when every record reads back as written (see `OldAppMove.store`). On any failure the state
/// stays as it was. The move of the old app's own data is marked done in the new database, so the
/// old app's files are never moved over the restored state.
public enum OldBackupImport {
    /// The log tag of a restore of a backup the old app exported.
    static let oldBackupTag = "oldbackup"

    /// The state in the text of a backup file: the envelope's `state`, or the text itself when it is a bare state.
    static func stateOf(_ content: String) throws -> JsonObject {
        guard case .object(let parsed) = try Json.decode(content) else { throw OldStateException("the backup is not an object") }
        if case .object(let state) = parsed["state"] { return state }
        return parsed
    }

    /// Replaces the whole state with the old state in `content`, converted at `now`. The work runs
    /// on the storage's executor; `onResult` gets the outcome on the main thread.
    @discardableResult
    public static func restore(
        _ storage: Storage,
        content: String,
        now: Int64,
        onResult: @escaping @Sendable (Result<Void, any Error>) -> Void
    ) -> TaskExecutor.Task {
        storage.replaceState(
            oldBackupTag,
            { staging in
                let data = try OldStateConverter.convert(try stateOf(content), now: now)
                let db = try Database.open(staging, schema: AppSchema.schema, with: storage.openFile)
                defer { db.close() }
                let parts = Storage.Parts(db, clock: { now })
                try parts.inTransaction {
                    try OldAppMove.store(parts, data)
                    try parts.device.setOldAppMovedAt(now)
                }
            }, onResult: onResult)
    }
}
