import Foundation

/// Every disk call a screen asks for: each runs on a worker and calls back on the main thread.
/// Built by the app with the interface language and the built-in tag's name in it; the workers
/// and the open database are one per process. The calls of each feature are added with that
/// feature.
public final class AppData: Sendable {
    /// The language the interface is in, which lists and names follow.
    public let interfaceLanguage: BookNameLanguage

    /// The built-in tag's name in the interface's language, as `TagNames` shows it.
    private let selectedTagName: String

    /// The app's version and the phone system's, which a report carries.
    private let appVersion: String
    private let systemVersion: String

    private let storage: Storage

    /// The app's caches folder, where the backup file is made and a picked file copied.
    private let caches: URL

    public init(
        interfaceLanguage: BookNameLanguage,
        selectedTagName: String,
        appVersion: String,
        systemVersion: String,
        storage: Storage,
        caches: URL
    ) {
        self.interfaceLanguage = interfaceLanguage
        self.selectedTagName = selectedTagName
        self.appVersion = appVersion
        self.systemVersion = systemVersion
        self.storage = storage
        self.caches = caches
    }

    /// Reads the stored settings, then calls `onRead` on the main thread.
    @discardableResult
    public func readSettings(_ onRead: @escaping @Sendable (Result<Settings, any Error>) -> Void) -> TaskExecutor.Task {
        storage.runFor(Storage.settingsTag, { try $0.settings.read() }, onResult: onRead)
    }

    /// Remembers that the person went on from the note about the old app's daily copy, so a later
    /// start does not show it again. A failed write only means the note comes back once more.
    public func copyNoteSeen() {
        let now = Storage.systemClock()
        storage.run({ try $0.device.setCopyNoteSeenAt(now) }) { _ in }
    }

    /// Reads the live tags (`LiveTags`), then calls `onLoaded` on the main thread.
    public func loadTags(_ onLoaded: @escaping @Sendable (Result<[Tag], any Error>) -> Void) {
        let selectedTagName = selectedTagName
        storage.runFor(Storage.passagesTag, { try LiveTags.of($0, selectedName: selectedTagName) }, onResult: onLoaded)
    }

    /// Reads the saved passage `id`, nil when it is not there, then calls `onLoaded` on the main thread.
    public func loadPassage(_ id: String, onLoaded: @escaping @Sendable (Result<Passage?, any Error>) -> Void) {
        storage.runFor(Storage.passagesTag, { try $0.passages.get(id) }, onResult: onLoaded)
    }

    /// Stores that the request to allow notifications was answered; a failed write is kept in the log.
    public func notificationsAsked() {
        let now = Storage.systemClock()
        storage.run({ try $0.device.setNotificationsAskedAt(now) }) { _ in }
    }

    /// Reads the device log, newest first, then calls `onLoaded` on the main thread.
    public func loadLog(_ onLoaded: @escaping @Sendable (Result<[LogEntry], any Error>) -> Void) {
        storage.runFor(Storage.settingsTag, { try $0.log.newest() }, onResult: onLoaded)
    }

    /// Clears the device log, then calls `onCleared` on the main thread; a failed clear is kept in the log.
    public func clearLog(_ onCleared: @escaping @Sendable () -> Void) {
        storage.runFor(Storage.settingsTag, { try $0.log.clear() }) { _ in onCleared() }
    }

    /// Makes the backup file of the whole state, then hands its place to `onReady` on the main thread.
    public func saveBackup(_ onReady: @escaping @Sendable (Result<URL, any Error>) -> Void) {
        BackupExport.start(storage, folder: BackupFile.folder(in: caches), onReady: onReady)
    }

    /// Restores the backup file at `source`, then calls `onRestored` on the main thread.
    public func restoreBackup(_ source: URL, onRestored: @escaping @Sendable (Result<Void, any Error>) -> Void) {
        BackupRestore.start(storage, source: source, caches: caches, onResult: onRestored)
    }

    /// Keeps a report of `text`, with `email` for a reply when given, written on `screen`, then
    /// calls `onKept` on the main thread. Written on the worker, so a report it refuses is a
    /// failure handed to `onKept` like a failed write. The report waits on the phone; sending
    /// the waiting reports comes with the API client.
    public func keepReport(
        _ text: String,
        email: String?,
        screen: String,
        onKept: @escaping @Sendable (Result<Void, any Error>) -> Void
    ) {
        let now = Storage.systemClock()
        let appVersion = appVersion
        let systemVersion = systemVersion
        storage.run({ parts in
            try parts.reports.keep(
                try Report.write(text: text, email: email, screen: screen, appVersion: appVersion, systemVersion: systemVersion, now: now)
            )
        }, onResult: onKept)
    }
}
