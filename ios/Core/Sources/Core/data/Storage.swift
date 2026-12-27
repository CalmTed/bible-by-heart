import Foundation

/// The app's stored state, one store per part. The stores are reached only inside `run`, which
/// does the work on the task executor and hands the result back on the main thread, so no disk
/// work ever runs on the main thread.
///
/// The database is opened, and migrated, by the first work that needs it, on a worker thread.
/// A failure to open reaches that work's result, and the next work tries again.
public final class Storage: @unchecked Sendable {
    /// Opens a database file, creating it when missing: sqlite on the phone.
    public typealias Open = @Sendable (URL) throws -> SqlDatabase

    /// The name of the app's database file.
    public static let fileName = "bible-by-heart.db"

    /// The log tag of the errors `run` keeps.
    private static let storageTag = "storage"
    /// The log tag of the settings feature, for `runFor` and `logEvent`.
    public static let settingsTag = "settings"
    /// The log tag of the passages feature, for `runFor` and `logEvent`.
    public static let passagesTag = "passages"
    /// The log tag of the training history: each test and step back kept in it.
    public static let historyTag = "history"
    /// The log tag of sync with the account: each run's end.
    public static let syncTag = "sync"
    /// The log tag of training sessions: their ends, levels taken and the summaries read.
    public static let trainingTag = "training"
    /// The log tag of fetched passage texts.
    public static let translationsTag = "translations"
    /// The log tag of the move of the old app's data.
    public static let oldAppTag = "oldapp"
    /// The log tag of the backup file made for the share sheet.
    public static let backupTag = "backup"

    /// The first bytes of every sqlite database file.
    static let sqliteHeader = Data("SQLite format 3\u{0}".utf8)
    /// Added to the database's name for the copy of a restore's file while it is checked.
    private static let restoreSuffix = ".restore"
    /// Added to the database's name for the copy of the state kept before a restore.
    private static let beforeRestoreSuffix = ".before-restore"

    private let file: URL
    private let executor: TaskExecutor
    private let clock: @Sendable () -> Int64
    let openFile: Open

    /// Every touch of the database runs under this lock, so a restore never swaps the file under a work.
    private let lock = NSLock()
    private var parts: Parts?

    public init(
        file: URL,
        executor: TaskExecutor,
        clock: @escaping @Sendable () -> Int64 = Storage.systemClock,
        open: @escaping Open
    ) {
        self.file = file
        self.executor = executor
        self.clock = clock
        self.openFile = open
    }

    /// The phone's time in epoch milliseconds.
    public static let systemClock: @Sendable () -> Int64 = { Int64((Date().timeIntervalSince1970 * 1000).rounded(.down)) }

    /// The copy of the state kept beside `file` before a restore replaces it.
    public static func beforeRestoreFile(_ file: URL) -> URL { sibling(file, beforeRestoreSuffix) }

    /// The silent copy of the state kept beside `file` before another account's records leave it.
    static func otherAccountFile(_ file: URL) -> URL { sibling(file, ".other-account") }

    /// Runs `work` with the stores on a worker thread; its result arrives on the main thread. A
    /// failed work also leaves an error in the device log.
    @discardableResult
    public func run<T: Sendable>(
        _ work: @escaping @Sendable (Parts) throws -> T,
        onResult: @escaping @Sendable (Result<T, any Error>) -> Void
    ) -> TaskExecutor.Task {
        runFor(Self.storageTag, work, onResult: onResult)
    }

    /// As `run`, for the work of a feature: a failed work is kept in the device log under `tag`,
    /// the feature's tag, instead of the storage's.
    @discardableResult
    public func runFor<T: Sendable>(
        _ tag: String,
        _ work: @escaping @Sendable (Parts) throws -> T,
        onResult: @escaping @Sendable (Result<T, any Error>) -> Void
    ) -> TaskExecutor.Task {
        let wrote = Wrote()
        return executor.run({
            try self.locked {
                let parts = try self.openParts()
                let before = parts.writes.count
                defer { wrote.value = parts.writes.count != before }
                return try work(parts)
            }
        }) { result in
            if case .failure(let error) = result { self.logError(tag, error) }
            onResult(result)
            if wrote.value { self.onLocalWrite() }
        }
    }

    /// Whether a work wrote a record that a sync sends, handed from its worker to the main thread.
    private final class Wrote: @unchecked Sendable {
        var value = false
    }

    /// Called on the main thread after a work of `run` wrote a record that a sync sends (see
    /// `LocalWrites`); a sync's own writes, through `runHere`, never call it. Set once for the process.
    public var onLocalWrite: @Sendable () -> Void {
        get { hookLock.withLock { localWrite } }
        set { hookLock.withLock { localWrite = newValue } }
    }

    private let hookLock = NSLock()
    private var localWrite: @Sendable () -> Void = {}

    /// Runs `work` with the stores on this thread, which is a worker already, and returns its result:
    /// for work that waits on the network between pieces of disk work, as a sync does, so the lock is
    /// never held while it waits.
    public func runHere<T>(_ work: (Parts) throws -> T) throws -> T {
        try locked { try work(try openParts()) }
    }

    /// Replaces the whole state with the database file `source`, which may be an older version of
    /// this schema. The file is copied, checked and migrated first, so the state is replaced only
    /// when that copy opens, passes sqlite's quick check and migrates. The state as it was is kept
    /// beside the database first. On a failure the state stays as it was, and the failure reaches
    /// `onResult`.
    @discardableResult
    public func restore(_ source: URL, onResult: @escaping @Sendable (Result<Void, any Error>) -> Void) -> TaskExecutor.Task {
        restoreState(Self.backupTag, { staging in try self.copyBackup(source, to: staging) }, onResult: onResult)
    }

    /// As `replaceState`, for a restored backup: it never brings a sign-in, what was synced, nor a yes
    /// to anonymous statistics. The phone keeps its own, and its sync starts over from the backup,
    /// which wins.
    @discardableResult
    public func restoreState(
        _ tag: String,
        _ fill: @escaping @Sendable (_ staging: URL) throws -> Void,
        onResult: @escaping @Sendable (Result<Void, any Error>) -> Void
    ) -> TaskExecutor.Task {
        replaceState(
            tag,
            { staging in
                try fill(staging)
                let own = try? self.openParts()
                let session = (try? own?.device.accountSession()) ?? nil
                let syncChoice = (try? own?.device.syncChoice()) ?? nil
                let syncedAt = (try? own?.device.syncedAt()) ?? nil
                let statisticsFrom = (try? own?.device.statisticsFrom()) ?? nil
                let accounts = (try? own?.sync.accounts()) ?? [:]
                let db = try Database.open(staging, schema: AppSchema.schema, with: self.openFile)
                defer { db.close() }
                let restored = Parts(db, clock: self.clock)
                try restored.inTransaction {
                    try restored.device.setAccountSession(session)
                    try restored.device.forgetSync()
                    if let syncChoice { try restored.device.setSyncChoice(syncChoice) }
                    if let syncedAt { try restored.device.setSyncedAt(syncedAt) }
                    try restored.device.setStatisticsFrom(statisticsFrom)
                    try restored.sync.restored(over: accounts)
                }
            }, onResult: onResult)
    }

    /// Replaces the whole state with the one `fill` writes: `fill` gets a staging file and leaves a
    /// finished database there (a copy of a backup, or a new one written with the current schema).
    /// The state is replaced only when `fill` returns; a failure leaves the state as it was, and
    /// reaches `onResult`. A failure is kept in the device log under `tag`. `after` runs on the worker
    /// once the state is replaced.
    @discardableResult
    public func replaceState(
        _ tag: String,
        _ fill: @escaping @Sendable (_ staging: URL) throws -> Void,
        after: @escaping @Sendable () -> Void = {},
        onResult: @escaping @Sendable (Result<Void, any Error>) -> Void
    ) -> TaskExecutor.Task {
        executor.run({
            try self.locked {
                try self.replace(with: fill)
                after()
            }
        }) { result in
            if case .failure(let error) = result { self.logError(tag, error) }
            onResult(result)
        }
    }

    /// Replaces the whole state with an empty one, as a new install has; see `replaceState`. It
    /// keeps only when the old app's data was moved, so that data is never moved in again. A
    /// failure is kept in the device log under `tag`.
    @discardableResult
    public func wipe(_ tag: String, onResult: @escaping @Sendable (Result<Void, any Error>) -> Void) -> TaskExecutor.Task {
        replaceState(
            tag,
            { staging in
                let oldAppMovedAt = (try? self.openParts().device.oldAppMovedAt()) ?? nil
                let db = try Database.open(staging, schema: AppSchema.schema, with: self.openFile)
                defer { db.close() }
                if let oldAppMovedAt { try Parts(db, clock: self.clock).device.setOldAppMovedAt(oldAppMovedAt) }
            }, after: { try? FileManager.default.removeItem(at: Self.otherAccountFile(self.file)) }, onResult: onResult)
    }

    /// Removes every test from the history, with all that is counted from it, and keeps everything
    /// else: the state is replaced by a copy without them; see `replaceState`. What was synced of it is
    /// forgotten, so a phone that syncs again gets the account's history back.
    @discardableResult
    public func removeHistory(onResult: @escaping @Sendable (Result<Void, any Error>) -> Void) -> TaskExecutor.Task {
        replaceState(
            Self.historyTag,
            { staging in
                try self.openParts().copy(to: staging)
                let db = try Database.open(staging, schema: AppSchema.schema, with: self.openFile)
                defer { db.close() }
                try AppSchema.dropHistory(db)
                let parts = Parts(db, clock: self.clock)
                try parts.sync.forget(.history)
                try parts.device.forgetSyncedAt()
            }, onResult: onResult)
    }

    /// Takes another account's records off this phone (see `AppSchema.dropRecords`): the state as it
    /// was is kept first, in a silent copy beside the database that the next such removal replaces;
    /// see `replaceState`.
    @discardableResult
    public func removeOtherAccount(onResult: @escaping @Sendable (Result<Void, any Error>) -> Void) -> TaskExecutor.Task {
        replaceState(
            Self.syncTag,
            { staging in
                let parts = try self.openParts()
                try parts.keepCopy(at: Self.otherAccountFile(self.file))
                try parts.copy(to: staging)
                let db = try Database.open(staging, schema: AppSchema.schema, with: self.openFile)
                defer { db.close() }
                try AppSchema.dropRecords(db, phoneSettings: SyncForm.phoneSettings.map(\.rawValue))
                // As on a new phone that signs in: «Selected» is made again.
                try Parts(db, clock: self.clock).device.forgetSelectedTag()
            }, onResult: onResult)
    }

    /// Deletes every passage as a person deletes one: their history stays and still counts.
    @discardableResult
    public func removePassages(onResult: @escaping @Sendable (Result<Void, any Error>) -> Void) -> TaskExecutor.Task {
        runFor(
            Self.passagesTag,
            { parts in
                try parts.inTransaction {
                    for passage in try parts.passages.all() { try parts.passages.delete(passage.id) }
                }
            }, onResult: onResult)
    }

    /// Keeps an event of a feature in the device log. `message` is a short fixed phrase, never
    /// passage text or a token: the log is stored unchecked.
    public func logEvent(_ tag: String, _ message: String) {
        keep(.event, tag, message)
    }

    /// Keeps `error` in the device log by its type alone: a message can hold passage text, and
    /// the log is stored unchecked. A failure to keep it is dropped, since nothing is left to
    /// report it to.
    public func logError(_ tag: String, _ error: any Error) {
        keep(.error, tag, String(describing: type(of: error)))
    }

    /// Runs on the worker thread under `lock`; see `replaceState`.
    private func replace(with fill: (URL) throws -> Void) throws {
        let staging = Self.sibling(file, Self.restoreSuffix)
        Self.deleteDatabase(staging)
        Self.deleteDatabase(Database.snapshotFile(staging))
        defer {
            Self.deleteDatabase(staging)
            Self.deleteDatabase(Database.snapshotFile(staging))
        }
        try fill(staging)
        // A live database that cannot be opened has no state to keep; the replacement takes its place.
        if let live = try? openParts() { try live.keepCopy(at: Self.beforeRestoreFile(file)) }
        parts?.close()
        parts = nil
        Database.deleteSidecars(file)
        try Database.replace(file, with: staging)
    }

    /// Copies the backup `source` to `staging`, and checks it is a whole database; see `restore`.
    private func copyBackup(_ source: URL, to staging: URL) throws {
        try FileManager.default.copyItem(at: source, to: staging)
        try Self.checkHeader(staging)
        let db = try Database.open(staging, schema: AppSchema.schema, with: openFile)
        defer { db.close() }
        let verdict = try db.query("PRAGMA quick_check").first?.stringOrNil("quick_check")
        if verdict != "ok" { throw DatabaseError.file("the backup file is damaged") }
    }

    /// Refuses a file that does not start with sqlite's header. Sqlite itself would take an empty
    /// or foreign file for a new database and empty the state, so the header is checked first.
    private static func checkHeader(_ source: URL) throws {
        let handle = try FileHandle(forReadingFrom: source)
        defer { try? handle.close() }
        let head = try handle.read(upToCount: sqliteHeader.count) ?? Data()
        if head != sqliteHeader { throw DatabaseError.file("the backup file is not a database") }
    }

    /// Opens the database on first use. Called only under `lock`.
    private func openParts() throws -> Parts {
        if let parts { return parts }
        let opened = Parts(try Database.open(file, schema: AppSchema.schema, with: openFile), clock: clock)
        parts = opened
        return opened
    }

    private func locked<T>(_ work: () throws -> T) throws -> T {
        lock.lock()
        defer { lock.unlock() }
        return try work()
    }

    private func keep(_ kind: LogKind, _ tag: String, _ message: String) {
        let entry = LogEntry(id: RecordId.random(), createdAt: clock(), kind: kind, tag: tag, message: message)
        executor.run({ try self.locked { try self.openParts().log.append(entry) } }) { _ in }
    }

    private static func sibling(_ file: URL, _ suffix: String) -> URL {
        file.deletingLastPathComponent().appendingPathComponent(file.lastPathComponent + suffix)
    }

    /// Deletes the database `file` with the journal files sqlite keeps beside it.
    private static func deleteDatabase(_ file: URL) {
        try? FileManager.default.removeItem(at: file)
        Database.deleteSidecars(file)
    }

    /// The stores of every part. A write that spans parts runs in `inTransaction` so it is stored
    /// whole or not at all.
    public final class Parts {
        public let settings: SettingsStore
        public let passages: PartStore<Passage>
        public let tags: PartStore<Tag>
        public let trainModes: PartStore<TrainMode>
        public let device: DeviceStore
        public let history: HistoryStore
        public let passageTexts: PassageTextStore
        public let reports: ReportStore
        public let log: LogStore
        public let sync: SyncStore
        /// The records written here that a sync sends; see `Storage.onLocalWrite`.
        public let writes = LocalWrites()
        private let db: SqlDatabase

        public init(_ db: SqlDatabase, clock: @escaping @Sendable () -> Int64) {
            self.db = db
            settings = SettingsStore(db, clock: clock, writes: writes)
            passages = PartStore(db, clock: clock, table: "passages", rows: PartRowShapes.passages, writes: writes)
            tags = PartStore(db, clock: clock, table: "tags", rows: PartRowShapes.tags, writes: writes)
            trainModes = PartStore(db, clock: clock, table: "train_modes", rows: PartRowShapes.trainModes, writes: writes)
            device = DeviceStore(db)
            history = HistoryStore(db, device: device)
            passageTexts = PassageTextStore(db, clock: clock)
            reports = ReportStore(db)
            log = LogStore(db)
            sync = SyncStore(db)
        }

        /// Runs `work` in one transaction: if it throws, none of its writes are kept. Each store
        /// call is a transaction inside it, so a store call that fails undoes the whole of `work`
        /// at its end, even when `work` catches the failure and goes on.
        public func inTransaction<T>(_ work: () throws -> T) throws -> T { try db.inTransaction(work) }

        /// Writes a copy of the whole database to `target`, a new file.
        func copy(to target: URL) throws { try db.writeCopy(to: target) }

        /// Keeps a copy of the whole database at `target`, replacing the one there.
        func keepCopy(at target: URL) throws { try Database.keepCopy(db, at: target) }

        /// Closes the database; the next work opens it again.
        func close() { db.close() }
    }
}

#if canImport(SQLite3)
    extension Storage {
        /// The one store of this process, in the app's Application Support folder.
        public static let app = Storage(
            file: URL.applicationSupportDirectory.appendingPathComponent(fileName),
            executor: TaskExecutor.forApp(),
            open: { try SqliteDatabase($0) }
        )
    }
#endif
