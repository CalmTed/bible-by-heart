/// The phone's stored records as a `SyncRun` reads and writes them, for the account `account`. Each
/// call is one piece of work under the storage's lock, on the worker the run is on.
public struct SyncStoredPhone: SyncPhone {
    private let storage: Storage
    private let account: String

    public init(storage: Storage, account: String) {
        self.storage = storage
        self.account = account
    }

    public func read(_ log: SyncLog) throws -> SyncSide {
        try storage.runHere { parts in
            try parts.inTransaction {
                let copies = try parts.sync.read(log, account: account)
                let waited = try waited(parts, copies)
                try write(parts, waited)
                return SyncSide(copies: copies, records: try Self.records(parts, copies), wrote: !waited.isEmpty)
            }
        }
    }

    public func keep(before: SyncCopies, after: SyncCopies) throws {
        try storage.runHere { parts in
            try parts.inTransaction {
                try checkUnmoved(parts, before)
                try parts.sync.write(account: account, before: before, after: after)
            }
        }
    }

    public func join(before: SyncCopies, pages: [SyncNewer], now: Int64) throws -> SyncCopies.Joined? {
        if before.log == .history { return try joinTests(before, pages, now) }
        return try storage.runHere { parts in
            try parts.inTransaction {
                try checkUnmoved(parts, before)
                guard let joined = before.joined(pages, records: try Self.records(parts, before), now: now) else { return nil }
                try write(parts, joined.written)
                try parts.sync.write(account: account, before: before, after: joined.copies)
                return SyncCopies.Joined(copies: joined.copies, written: joined.written.filter(SyncForm.readable))
            }
        }
    }

    /// A page of the history: joined, the sum of every test checked after the last one, before the
    /// storage is held, as it needs none of the phone's tests; then only the page's tests the phone
    /// has not got are written, with the page's copies alone.
    private func joinTests(_ before: SyncCopies, _ pages: [SyncNewer], _ now: Int64) throws -> SyncCopies.Joined? {
        guard let joined = before.joined(pages, records: [], now: now) else { return nil }
        return try storage.runHere { parts in
            try parts.inTransaction {
                try checkUnmoved(parts, before)
                let stored = try parts.history.storedOf(joined.written.map(\.id))
                let written = joined.written.filter { !stored.contains($0.id) }
                try write(parts, written)
                let added = pages.flatMap { page in page.changes.map { SyncCopy(record: $0.change.record, mark: $0.change.mark) } }
                try parts.sync.writeAdded(account: account, after: joined.copies, added: added)
                return SyncCopies.Joined(copies: joined.copies, written: written.filter(SyncForm.readable))
            }
        }
    }

    /// Only one run syncs at a time; a restore between its pieces of work is the one thing that moves
    /// the copies, and then what the restore wrote stays.
    private func checkUnmoved(_ parts: Storage.Parts, _ before: SyncCopies) throws {
        guard try parts.sync.unmoved(account: account, before: before) else {
            throw StoredDataError("the \(before.log.rawValue) copies changed during a sync")
        }
    }

    /// The copies that waited for this app to read them (see `SyncForm.readable`) and that it reads
    /// now: a copy with no record of the phone's, or newer than the phone's record, which `write`
    /// set just older than the copy when it could not write it. Every change made on the phone is
    /// later than the record it changes, so a record changed since is not among them.
    private func waited(_ parts: Storage.Parts, _ copies: SyncCopies) throws -> [SyncRecord] {
        if copies.log == .history {
            let waiting = copies.copies.values.map(\.record).filter { $0.json.members.count > 1 }
            if waiting.isEmpty { return [] }
            let stored = Set(try parts.history.ids())
            return waiting.filter { !stored.contains($0.id) && SyncForm.readable($0) }
        }
        let mine = Dictionary(try Self.records(parts, copies).map { ($0.key, $0) }, uniquingKeysWith: { a, _ in a })
        return copies.copies.values.map(\.record).filter { copy in
            let own = mine[copy.key]
            return (own.map { $0.updatedAt < copy.updatedAt && !$0.sameContent(copy) } ?? true) && SyncForm.readable(copy)
        }
    }

    /// The phone's records of the log of `copies`; a test the account has already as its id alone.
    static func records(_ parts: Storage.Parts, _ copies: SyncCopies) throws -> [SyncRecord] {
        func kept(_ part: SyncPart, _ id: String) -> SyncRecord? { copies.copies[SyncKey(part: part, id: id)]?.record }
        if copies.log == .history {
            let known = Set(copies.copies.keys.map(\.id))
            let sent = try parts.history.ids().filter(known.contains).map {
                SyncRecord(part: .history, json: JsonObject([("id", .string($0))]), id: $0)
            }
            return try parts.history.except(known).map(SyncForm.test) + sent
        }
        var records = try parts.tags.allWithDeleted().map { SyncForm.tag($0, copy: kept(.tags, $0.id)) }
        records += try parts.passages.allWithDeleted().map { SyncForm.passage($0, copy: kept(.passages, $0.id)) }
        records += try parts.trainModes.allWithDeleted().map { SyncForm.trainMode($0, copy: kept(.trainModes, $0.id)) }
        for (code, row) in try parts.settings.rows() {
            if let record = SyncForm.setting(code, value: try Json.decode(row.value), updatedAt: row.updatedAt, copy: kept(.settings, code))
            {
                records.append(record)
            }
        }
        return records
    }

    /// Writes `records` on the phone. One this app cannot read waits as its copy: the phone's own
    /// record stays, set just older than it, so the phone never sends it over the copy and an update
    /// of the app writes the copy (see `waited`).
    private func write(_ parts: Storage.Parts, _ records: [SyncRecord]) throws {
        var passages: [String: Passage]?
        for record in records {
            if !SyncForm.readable(record) {
                try olderThan(parts, record)
                continue
            }
            switch record.part {
            case .tags: try parts.tags.putSynced(try SyncForm.tag(record))
            case .passages:
                let mine =
                    try passages ?? Dictionary(try parts.passages.allWithDeleted().map { ($0.id, $0) }, uniquingKeysWith: { a, _ in a })
                passages = mine
                try parts.passages.putSynced(try SyncForm.passage(record, mine: mine[record.id]))
            case .trainModes: try parts.trainModes.putSynced(try SyncForm.trainMode(record))
            case .settings:
                if let value = SyncForm.settingValue(record) {
                    try parts.settings.putSynced(record.id, value: try Json.encode(value), updatedAt: record.updatedAt)
                }
            case .history: try parts.history.append(try SyncForm.test(record))
            }
        }
    }

    /// The phone's own record of `record`'s key, when it has one, set just older than `record`.
    private func olderThan(_ parts: Storage.Parts, _ record: SyncRecord) throws {
        let at = record.updatedAt - 1
        switch record.part {
        case .tags:
            if var tag = try parts.tags.allWithDeleted().first(where: { $0.id == record.id && $0.updatedAt > at }) {
                tag.updatedAt = at
                try parts.tags.putSynced(tag)
            }
        case .passages:
            if var passage = try parts.passages.allWithDeleted().first(where: { $0.id == record.id && $0.updatedAt > at }) {
                passage.updatedAt = at
                try parts.passages.putSynced(passage)
            }
        case .trainModes:
            if var mode = try parts.trainModes.allWithDeleted().first(where: { $0.id == record.id && $0.updatedAt > at }) {
                mode.updatedAt = at
                try parts.trainModes.putSynced(mode)
            }
        case .settings:
            if let row = try parts.settings.rows()[record.id], row.updatedAt > at {
                try parts.settings.putSynced(record.id, value: row.value, updatedAt: at)
            }
        case .history: break
        }
    }
}
