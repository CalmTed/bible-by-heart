import Foundation

/// Makes the backup file of the whole state.
public enum BackupExport {
    /// Makes the backup file from the stores in `storage` on its worker, then hands its place to
    /// `onReady` on the main thread. A failure reaches `onReady` too.
    public static func start(
        _ storage: Storage, folder: URL,
        onReady: @escaping @Sendable (Result<URL, any Error>) -> Void
    ) {
        _ = storage.runFor(Storage.backupTag, { parts in try write(parts, folder: folder) }, onResult: onReady)
    }

    /// Writes the copy into `folder` under `BackupFile.name`, replacing the copy made before. The
    /// copy is written beside it first and moved into place, so a reader never sees half of it.
    static func write(_ parts: Storage.Parts, folder: URL) throws -> URL {
        let files = FileManager.default
        try files.createDirectory(at: folder, withIntermediateDirectories: true)
        let target = folder.appendingPathComponent(BackupFile.name)
        let temp = folder.appendingPathComponent(BackupFile.name + ".tmp")
        try? files.removeItem(at: temp)
        defer { try? files.removeItem(at: temp) }
        try parts.copy(to: temp)
        try? files.removeItem(at: target)
        try files.moveItem(at: temp, to: target)
        return target
    }
}
