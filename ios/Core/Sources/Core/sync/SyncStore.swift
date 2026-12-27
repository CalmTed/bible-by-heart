/// What the phone knows of the account's two logs (`SyncCopies`), kept between syncs: per log, the
/// account it belongs to, the number seen and why copies may be missing; per record, its synced
/// copy and mark. A test's copy is kept as its id alone: the history's sum and what is sent need no
/// more; one this app cannot read is kept whole, as it waits for an update of the app. Disk work: run it on the task executor, through `Storage`.
public final class SyncStore {
    private let db: SqlDatabase

    init(_ db: SqlDatabase) { self.db = db }

    /// What the phone knows of `log` of `account`; nothing yet when it knew another account's.
    public func read(_ log: SyncLog, account: String) throws -> SyncCopies {
        guard let row = try db.query("SELECT account, seen_number, start FROM sync_logs WHERE log = ?", [.text(log.rawValue)]).first,
            try row.string("account") == account
        else { return SyncCopies(log: log) }
        let code = try row.string("start")
        guard let start = SyncStart.allCases.first(where: { $0.code == code }) else { throw StoredDataError("sync start \(code)") }
        return SyncCopies(log: log, after: try row.int64("seen_number"), copies: try copies(log), start: start)
    }

    /// Keeps `after`, what the phone knows of its log of `account` now; `before` is what `read` gave
    /// for it. Only the copies that changed are written; with no copies left, or another account's
    /// before, the log's copies are written anew.
    public func write(account: String, before: SyncCopies, after: SyncCopies) throws {
        precondition(before.log == after.log, "copies of two logs")
        let log = after.log
        try db.inTransaction {
            let anew = try !sameAccount(log, account) || after.copies.isEmpty
            if anew { try deleteCopies(log) }
            for (key, copy) in after.copies {
                if anew || !Self.same(before.copies[key], copy) { try put(copy) }
            }
            try keepLog(account, after)
        }
    }

    /// As `write`, when the history's copies `after` are what `read` gave and `added`: a page of tests
    /// that came. Only those are written, so each page of a long history is quick.
    public func writeAdded(account: String, after: SyncCopies, added: [SyncCopy]) throws {
        precondition(after.log == .history, "only tests are only added")
        try db.inTransaction {
            if try !sameAccount(after.log, account) { try deleteCopies(after.log) }
            for copy in added { try put(copy) }
            try keepLog(account, after)
        }
    }

    private func sameAccount(_ log: SyncLog, _ account: String) throws -> Bool {
        try !db.query("SELECT 1 FROM sync_logs WHERE log = ? AND account = ?", [.text(log.rawValue), .text(account)]).isEmpty
    }

    private func keepLog(_ account: String, _ after: SyncCopies) throws {
        try db.execute(
            "INSERT OR REPLACE INTO sync_logs (log, account, seen_number, start) VALUES (?, ?, ?, ?)",
            [.text(after.log.rawValue), .text(account), .integer(after.after), .text(after.start.code)]
        )
    }

    /// The accounts the logs belong to: what a restored backup keeps of this phone's.
    /// Whether what the phone knows of `before`'s log of `account` is still `before`: the same number,
    /// start and count of copies, which a restore changes. Reads no copy, so a long history stays quick.
    public func unmoved(account: String, before: SyncCopies) throws -> Bool {
        guard
            let row = try db.query(
                "SELECT seen_number, start FROM sync_logs WHERE log = ? AND account = ?", [.text(before.log.rawValue), .text(account)]
            ).first
        else { return before.after == 0 && before.copies.isEmpty && before.start == .firstSync }
        let marks = before.log.parts.map { _ in "?" }.joined(separator: ",")
        let count =
            try db.query("SELECT COUNT(*) AS n FROM sync_copies WHERE part IN (\(marks))", before.log.parts.map { .text($0.rawValue) })
            .first?.int64("n") ?? 0
        return try row.int64("seen_number") == before.after && row.string("start") == before.start.code
            && count == Int64(before.copies.count)
    }

    public func accounts() throws -> [SyncLog: String] {
        var accounts: [SyncLog: String] = [:]
        for row in try db.query("SELECT log, account FROM sync_logs") {
            if let log = SyncLog(rawValue: try row.string("log")) { accounts[log] = try row.string("account") }
        }
        return accounts
    }

    /// After a backup was restored: the backup's own sync state is dropped; the phone's `accounts`
    /// stay, each log asked from 0, and what the backup holds wins over the account.
    public func restored(over accounts: [SyncLog: String]) throws {
        try db.inTransaction {
            try forget()
            for (log, account) in accounts {
                try write(account: account, before: SyncCopies(log: log), after: SyncCopies(log: log, start: .restoredBackup))
            }
        }
    }

    /// Forgets every account the logs belonged to, with their copies: the phone's records are its own
    /// again, and the next sync joins them with the account signed in, as a phone that never synced.
    public func forget() throws {
        try db.inTransaction {
            for log in SyncLog.allCases { try forget(log) }
        }
    }

    /// As `forget`, for `log` alone: the next sync asks for all of it.
    public func forget(_ log: SyncLog) throws {
        try db.inTransaction {
            try deleteCopies(log)
            try db.execute("DELETE FROM sync_logs WHERE log = ?", [.text(log.rawValue)])
        }
    }

    private func copies(_ log: SyncLog) throws -> [SyncKey: SyncCopy] {
        let marks = log.parts.map { _ in "?" }.joined(separator: ",")
        var copies: [SyncKey: SyncCopy] = [:]
        for row in try db.query(
            "SELECT part, id, mark, record FROM sync_copies WHERE part IN (\(marks))", log.parts.map { .text($0.rawValue) })
        {
            let code = try row.string("part")
            guard let part = SyncPart(rawValue: code) else { throw StoredDataError("sync copy part \(code)") }
            let id = try row.string("id")
            let json: JsonObject
            if let text = try row.stringOrNil("record") {
                guard case .object(let object) = try? Json.decode(text) else { throw StoredDataError("sync copy \(id) is not an object") }
                json = object
            } else {
                json = JsonObject([("id", .string(id))])
            }
            let record: SyncRecord
            do {
                record = try SyncRecord(part: part, json: json)
            } catch {
                throw StoredDataError("sync copy \(id): \(error)")
            }
            copies[record.key] = SyncCopy(record: record, mark: try row.string("mark"))
        }
        return copies
    }

    private func put(_ copy: SyncCopy) throws {
        let idAlone = copy.record.part == .history && (copy.record.json.members.count == 1 || SyncForm.readable(copy.record))
        let record: SqlValue = idAlone ? .null : .text(try Json.encode(.object(copy.record.json)))
        try db.execute(
            "INSERT OR REPLACE INTO sync_copies (part, id, mark, record) VALUES (?, ?, ?, ?)",
            [.text(copy.record.part.rawValue), .text(copy.record.id), .text(copy.mark), record]
        )
    }

    private func deleteCopies(_ log: SyncLog) throws {
        let marks = log.parts.map { _ in "?" }.joined(separator: ",")
        try db.execute("DELETE FROM sync_copies WHERE part IN (\(marks))", log.parts.map { .text($0.rawValue) })
    }

    private static func same(_ copy: SyncCopy?, _ other: SyncCopy) -> Bool {
        guard let copy else { return false }
        return copy.mark == other.mark && copy.record.same(other.record)
    }
}
