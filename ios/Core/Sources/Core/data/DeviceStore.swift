/// What this device knows about its own copy of the state, never synced: one row per fact. Disk
/// work: run it on the task executor, through `Storage`.
public final class DeviceStore {
    private let db: SqlDatabase

    init(_ db: SqlDatabase) { self.db = db }

    /// When the old app's data was moved over, or found absent; nil while that is still to do.
    public func oldAppMovedAt() throws -> Int64? { try time(Self.oldAppMovedAt) }

    public func setOldAppMovedAt(_ at: Int64) throws { try setTime(Self.oldAppMovedAt, at) }

    /// When the old app's daily copy was last changed, if only that copy could be moved; nil when
    /// its latest data was moved, or nothing was.
    public func oldAppCopiedAt() throws -> Int64? { try time(Self.oldAppCopiedAt) }

    public func setOldAppCopiedAt(_ at: Int64) throws { try setTime(Self.oldAppCopiedAt, at) }

    /// When the person went on from the note about the old app's daily copy; nil while it is unseen.
    public func copyNoteSeenAt() throws -> Int64? { try time(Self.copyNoteSeenAt) }

    public func setCopyNoteSeenAt(_ at: Int64) throws { try setTime(Self.copyNoteSeenAt, at) }

    /// When the person answered the request to allow notifications, after a finished session; nil until then.
    public func notificationsAskedAt() throws -> Int64? { try time(Self.notificationsAskedAt) }

    public func setNotificationsAskedAt(_ at: Int64) throws { try setTime(Self.notificationsAskedAt, at) }

    /// The session whose finish screen asked how far levels rise by themselves; nil until one did.
    public func levelTargetAskedIn() throws -> String? { try text(Self.levelTargetAskedIn) }

    public func setLevelTargetAskedIn(_ sessionId: String) throws { try setText(Self.levelTargetAskedIn, sessionId) }

    /// When the built-in «Selected» tag was made on this device; nil until the first start made it.
    public func selectedTagMadeAt() throws -> Int64? { try time(Self.selectedTagMadeAt) }

    public func setSelectedTagMadeAt(_ at: Int64) throws { try setTime(Self.selectedTagMadeAt, at) }

    /// Forgets when «Selected» was made, so it is made again, as on a new phone.
    func forgetSelectedTag() throws {
        try db.execute("DELETE FROM device WHERE key = ?", [.text(Self.selectedTagMadeAt)])
    }

    /// The time zone the history's day totals are counted in; nil until they are first counted.
    public func historyDaysZone() throws -> String? { try text(Self.historyDaysZone) }

    public func setHistoryDaysZone(_ zoneId: String) throws { try setText(Self.historyDaysZone, zoneId) }

    /// Forgets the zone of the day totals, so they are counted anew when next read.
    func forgetHistoryDaysZone() throws {
        try db.execute("DELETE FROM device WHERE key = ?", [.text(Self.historyDaysZone)])
    }

    /// The signed-in session as the account's vault sealed it; nil when signed out.
    public func accountSession() throws -> String? { try text(Self.accountSession) }

    /// Stores the sealed session, or removes it when `sealed` is nil.
    public func setAccountSession(_ sealed: String?) throws {
        if let sealed {
            try setText(Self.accountSession, sealed)
        } else {
            try db.execute("DELETE FROM device WHERE key = ?", [.text(Self.accountSession)])
        }
    }

    /// The last answer of bbh-api with the messages for home, as it came; nil until one came.
    public func homeMessages() throws -> String? { try text(Self.homeMessages) }

    public func setHomeMessages(_ json: String) throws { try setText(Self.homeMessages, json) }

    /// The ids of the messages for home the person closed, as a JSON list; nil until one was closed.
    public func closedMessages() throws -> String? { try text(Self.closedMessages) }

    public func setClosedMessages(_ json: String) throws { try setText(Self.closedMessages, json) }

    /// Whether the person agreed to sync with the signed-in account; nil until asked.
    public func syncChoice() throws -> SyncChoice? {
        guard let code = try text(Self.syncChoice) else { return nil }
        return try stored(SyncChoice(rawValue: code), "\(Self.syncChoice): \(code)")
    }

    public func setSyncChoice(_ choice: SyncChoice) throws { try setText(Self.syncChoice, choice.rawValue) }

    /// When the phone last synced with the signed-in account to the end; nil until it did.
    public func syncedAt() throws -> Int64? { try time(Self.syncedAt) }

    public func setSyncedAt(_ at: Int64) throws { try setTime(Self.syncedAt, at) }

    /// Forgets when the phone last synced: what a sync brings has to come again.
    func forgetSyncedAt() throws {
        try db.execute("DELETE FROM device WHERE key = ?", [.text(Self.syncedAt)])
    }

    /// Forgets the choice and time of sync: they belong to the account signed in, asked again after the next sign-in.
    public func forgetSync() throws {
        try db.execute("DELETE FROM device WHERE key IN (?, ?)", [.text(Self.syncChoice), .text(Self.syncedAt)])
    }

    /// The first UTC day whose anonymous statistics are not sent yet; nil while they are off, as at first.
    public func statisticsFrom() throws -> LocalDate? { try time(Self.statisticsFrom).map(LocalDate.init(epochDay:)) }

    public func setStatisticsFrom(_ day: LocalDate?) throws {
        if let day {
            try setTime(Self.statisticsFrom, day.epochDay)
        } else {
            try db.execute("DELETE FROM device WHERE key = ?", [.text(Self.statisticsFrom)])
        }
    }

    private func time(_ key: String) throws -> Int64? {
        guard let text = try text(key) else { return nil }
        return try stored(Int64(text), "\(key): \(text)")
    }

    private func text(_ key: String) throws -> String? {
        try db.query("SELECT value FROM device WHERE key = ?", [.text(key)]).first?.string("value")
    }

    private func setTime(_ key: String, _ at: Int64) throws { try setText(key, String(at)) }

    private func setText(_ key: String, _ value: String) throws {
        try db.execute("INSERT OR REPLACE INTO device (key, value) VALUES (?, ?)", [.text(key), .text(value)])
    }

    // Never renamed: a device that has moved its old data keeps these rows.
    private static let oldAppMovedAt = "old-app-moved-at"
    private static let oldAppCopiedAt = "old-app-copied-at"
    private static let copyNoteSeenAt = "copy-note-seen-at"
    private static let notificationsAskedAt = "notifications-asked-at"
    private static let levelTargetAskedIn = "level-target-asked-in"
    private static let accountSession = "account-session"
    private static let selectedTagMadeAt = "selected-tag-made-at"
    private static let historyDaysZone = "history-days-zone"
    private static let homeMessages = "home-messages"
    private static let closedMessages = "closed-messages"
    private static let syncChoice = "sync-choice"
    private static let syncedAt = "synced-at"
    private static let statisticsFrom = "statistics-from"
}
