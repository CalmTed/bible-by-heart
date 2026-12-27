import Foundation

/// The backup file of the whole state: a copy of the database at its current version, kept in
/// the app's caches folder and handed to the share sheet under the one name `name`.
public enum BackupFile {
    /// The name the backup is kept under and shared as.
    public static let name = "bible-by-heart-backup.db"

    /// The media type of the backup: a sqlite database.
    public static let mimeType = "application/x-sqlite3"

    private static let folderName = "backup"

    /// The folder the backup file is written to, inside `caches`.
    public static func folder(in caches: URL) -> URL { caches.appendingPathComponent(folderName) }
}
