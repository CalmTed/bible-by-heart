import Foundation

/// Restores a backup file the person picked: a copy of this app's database. The file is copied
/// into the caches folder on a worker first, then handed to `Storage.restore`, which checks it.
public enum BackupRestore {
    /// The name the picked file is copied under in the caches folder.
    static let copyName = "bible-by-heart-restore.file"

    /// Restores the file at `source` over the whole state. The result reaches `onResult` on the
    /// main thread; on a failure the state stays as it was.
    public static func start(
        _ storage: Storage,
        source: URL,
        caches: URL,
        executor: TaskExecutor = TaskExecutor.forApp(),
        onResult: @escaping @Sendable (Result<Void, any Error>) -> Void
    ) {
        let copy = caches.appendingPathComponent(copyName)
        let done: @Sendable (Result<Void, any Error>) -> Void = { result in
            try? FileManager.default.removeItem(at: copy)
            onResult(result)
        }
        executor.run({ try copyFile(source, to: copy) }) { copied in
            switch copied {
            case .success: storage.restore(copy, onResult: done)
            case .failure: done(copied)
            }
        }
    }

    /// Runs on a worker: copies `source` to `copy`, replacing an earlier copy.
    private static func copyFile(_ source: URL, to copy: URL) throws {
        let files = FileManager.default
        try files.createDirectory(at: copy.deletingLastPathComponent(), withIntermediateDirectories: true)
        try? files.removeItem(at: copy)
        try files.copyItem(at: source, to: copy)
    }
}
