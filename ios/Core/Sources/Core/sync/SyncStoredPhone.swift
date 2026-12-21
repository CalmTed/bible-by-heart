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
                return SyncSide(copies: copies, records: try records(parts, copies))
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
        try storage.runHere { parts in
            try parts.inTransaction {
                try checkUnmoved(parts, before)
                guard let joined = before.joined(pages, records: try records(parts, before), now: now) else { return nil }
                try write(parts, joined.written)
                try parts.sync.write(account: account, before: before, after: joined.copies)
                return joined
            }
        }
    }

    /// Only one run syncs at a time; a restore between its pieces of work is the one thing that moves
    /// the copies, and then what the restore wrote stays.
    private func checkUnmoved(_ parts: Storage.Parts, _ before: SyncCopies) throws {
        guard Self.same(try parts.sync.read(before.log, account: account), before) else {
            throw StoredDataError("the \(before.log.rawValue) copies changed during a sync")
        }
    }

    /// The phone's records of the log of `copies`; a test the account has already as its id alone.
    private func records(_ parts: Storage.Parts, _ copies: SyncCopies) throws -> [SyncRecord] {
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

    private func write(_ parts: Storage.Parts, _ records: [SyncRecord]) throws {
        var passages: [String: Passage]?
        for record in records {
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

    /// Whether two reads of a log's copies say the same.
    private static func same(_ a: SyncCopies, _ b: SyncCopies) -> Bool {
        a.after == b.after && a.start == b.start && a.copies.count == b.copies.count
            && a.copies.allSatisfy { key, copy in b.copies[key].map { $0.mark == copy.mark && $0.record.same(copy.record) } ?? false }
    }
}
