import Foundation

/// Restores a backup file the person picked: a copy of this app's database, or a file the old app
/// exported. The file is copied into the caches folder on a worker first; a database goes to
/// `Storage.restore`, anything else is read as the old app's backup by `OldBackupImport`.
public enum BackupRestore {
    /// The name the picked file is copied under in the caches folder.
    static let copyName = "bible-by-heart-restore.file"

    /// What the picked file holds: a database copy, or the text of an old-app backup.
    private enum Kind: Sendable {
        case database
        case oldApp(String)
    }

    /// Restores the file at `source` over the whole state; an old-app backup is converted at
    /// `now`. The result reaches `onResult` on the main thread; on a failure the state stays as
    /// it was.
    public static func start(
        _ storage: Storage,
        source: URL,
        caches: URL,
        now: Int64,
        executor: TaskExecutor = TaskExecutor.forApp(),
        onResult: @escaping @Sendable (Result<Void, any Error>) -> Void
    ) {
        let copy = caches.appendingPathComponent(copyName)
        let done: @Sendable (Result<Void, any Error>) -> Void = { result in
            try? FileManager.default.removeItem(at: copy)
            onResult(result)
        }
        executor.run({ try copyAndRead(source, to: copy) }) { read in
            switch read {
            case .success(.database): storage.restore(copy, onResult: done)
            case .success(.oldApp(let text)): OldBackupImport.restore(storage, content: text, now: now, onResult: done)
            case .failure(let error): done(.failure(error))
            }
        }
    }

    /// Runs on a worker: copies `source` to `copy`, replacing an earlier copy, and says what it holds.
    private static func copyAndRead(_ source: URL, to copy: URL) throws -> Kind {
        let files = FileManager.default
        try files.createDirectory(at: copy.deletingLastPathComponent(), withIntermediateDirectories: true)
        try? files.removeItem(at: copy)
        try files.copyItem(at: source, to: copy)
        if try startsAsDatabase(copy) { return .database }
        guard let text = String(data: try Data(contentsOf: copy), encoding: .utf8) else {
            throw OldStateException("the backup file is not text")
        }
        return .oldApp(text)
    }

    private static func startsAsDatabase(_ file: URL) throws -> Bool {
        let handle = try FileHandle(forReadingFrom: file)
        defer { try? handle.close() }
        return try handle.read(upToCount: Storage.sqliteHeader.count) == Storage.sqliteHeader
    }
}
