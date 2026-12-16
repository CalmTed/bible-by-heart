import Foundation

/// Moves the old app's data into the app's own storage, once per device: reads it with
/// `OldAppStorage`, converts it with `OldStateConverter`, and stores every record in one
/// transaction. Before that transaction ends, every record is read back and compared with what
/// was written, and the move is remembered as done; any difference, or any failure, undoes all
/// of it, so a later try starts from an empty store. The old files are only ever read.
///
/// When only the old app's daily copy could be read, the time of that copy is remembered with
/// the move, so the day streak can be kept over the hours the copy lacks (see `OldAppCopy`).
///
/// ESV passages arrive without text of their own; their old text goes to the `PassageTextCache`
/// as far as the ESV limit allows, and the rest is fetched when it is needed.
///
/// Disk work: run it on the task executor, through `Storage`.
public enum OldAppMove {
    public enum Outcome: Equatable, Sendable {
        /// The move was done, or found nothing to do, on an earlier start.
        case alreadyDone
        /// The old app left nothing on this phone; remembered, so it is not looked for again.
        case nothingToMove
        /// Every record arrived. `row` and `skipped` are as `OldState.found` gave them. For the
        /// daily copy, `copiedAt` is when the copy was last changed, or nil if it never was.
        case moved(row: String, skipped: String?, copiedAt: Int64?)
        /// Nothing was stored and the move is still to do; `reason` says why, for a report.
        case missed(reason: String)

        /// Only the old app's daily copy could be read, so what was done after it is not here.
        public var fromCopy: Bool {
            if case .moved(let row, _, _) = self { return row == OldAppStorage.backupRow }
            return false
        }
    }

    public static func run(
        _ parts: Storage.Parts,
        oldFolders: [URL],
        now: Int64,
        newId: @escaping () -> String = RecordId.random
    ) -> Outcome {
        do {
            return try moveFolders(parts, oldFolders, now: now, newId: newId)
        } catch {
            keep(parts, now: now, .error, String(describing: type(of: error)))
            return .missed(reason: OldAppStorage.describe(error))
        }
    }

    private static func moveFolders(_ parts: Storage.Parts, _ folders: [URL], now: Int64, newId: @escaping () -> String) throws -> Outcome {
        if try parts.device.oldAppMovedAt() != nil { return .alreadyDone }
        switch OldAppStorage.read(folders) {
        case .absent:
            try parts.device.setOldAppMovedAt(now)
            return .nothingToMove
        case .unreadable(let reason):
            keep(parts, now: now, .error, unreadable)
            return .missed(reason: reason)
        case .found(let state, let row, let skipped):
            let data = try OldStateConverter.convert(state, now: now, newId: newId)
            let copyTime = row == OldAppStorage.backupRow ? copiedAt(state, data) : nil
            let outcome: Outcome = try parts.inTransaction {
                // Checked again inside the transaction: a move that ran meanwhile on another
                // thread has stored everything already.
                if try parts.device.oldAppMovedAt() != nil { return .alreadyDone }
                try store(parts, data)
                try parts.device.setOldAppMovedAt(now)
                if let copyTime { try parts.device.setOldAppCopiedAt(copyTime) }
                return .moved(row: row, skipped: skipped, copiedAt: copyTime)
            }
            if case .moved = outcome { keep(parts, now: now, .event, outcome.fromCopy ? movedFromCopy : moved) }
            return outcome
        }
    }

    /// Keeps a line of the move in the device log, under the old app's tag. Written after the
    /// move's transaction, so a move that is undone leaves only its error. A failure to keep it
    /// is dropped: the move's outcome does not depend on the log.
    private static func keep(_ parts: Storage.Parts, now: Int64, _ kind: LogKind, _ message: String) {
        try? parts.log.append(LogEntry(id: RecordId.random(), createdAt: now, kind: kind, tag: Storage.oldAppTag, message: message))
    }

    /// When the copy was last changed: the old state's own record of its last change, or its
    /// newest finished test if that is later; nil when it holds neither.
    private static func copiedAt(_ state: JsonObject, _ data: OldAppData) -> Int64? {
        var lastChange: Int64 = 0
        if case .integer(let time) = state["lastChange"] { lastChange = time }
        let newestTest = data.history.flatMap(\.tries).map(\.finishedAt).max() ?? 0
        let latest = max(lastChange, newestTest)
        return latest > 0 ? latest : nil
    }

    /// Writes every record of `data`, then checks each one reads back as written. Call it inside a transaction.
    static func store(_ parts: Storage.Parts, _ data: OldAppData) throws {
        // The stores stamp each record with their own clock: the move is a new write on this
        // device, so a passage's old edit time gives way to it. What they return is what to compare.
        let tags = try data.tags.map { try parts.tags.save($0) }
        let passages = try data.passages.map { try parts.passages.save($0) }
        let trainModes = try data.trainModes.map { try parts.trainModes.save($0) }
        for entry in data.history { try parts.history.append(entry) }
        try parts.settings.save(data.settings)

        let storedTags = try parts.tags.all()
        let storedPassages = try parts.passages.all()
        let storedTrainModes = try parts.trainModes.all()
        let storedHistory = try parts.history.all()
        var missing = missingRecords("tag", tags, storedTags) { $0.id }
        missing += missingRecords("passage", passages, storedPassages) { $0.id }
        missing += missingRecords("train mode", trainModes, storedTrainModes) { $0.id }
        missing += missingRecords("history entry", data.history, storedHistory) { $0.id }
        if try parts.settings.read() != data.settings { missing.append("settings") }
        if !missing.isEmpty { throw MissingRecordsException(missing) }
        try keepEsvTexts(parts, data)
    }

    /// Hands the ESV passages' old text to the text cache, which keeps it within the ESV limit.
    private static func keepEsvTexts(_ parts: Storage.Parts, _ data: OldAppData) throws {
        let cache = PassageTextCache(parts)
        for passage in data.passages {
            if let text = data.esvTexts[passage.id] { try cache.keep(TranslationText.esv, passage.address, text) }
        }
    }

    /// The records of `written` that are not in `stored` exactly as written, each named by kind and id.
    private static func missingRecords<T: Equatable>(_ kind: String, _ written: [T], _ stored: [T], id: (T) -> String) -> [String] {
        var storedById: [String: T] = [:]
        for record in stored { storedById[id(record)] = record }
        return written.filter { storedById[id($0)] != $0 }.map { "\(kind) \(id($0))" }
    }

    /// Records that did not read back as written; the whole move is undone. The message names the first few.
    struct MissingRecordsException: Error, CustomStringConvertible {
        let description: String

        init(_ missing: [String]) {
            description =
                "\(missing.count) records did not read back as written: "
                + missing.prefix(OldAppMove.named).joined(separator: ", ") + (missing.count > OldAppMove.named ? ", …" : "")
        }
    }

    private static let named = 10
    private static let unreadable = "unreadable old state"
    private static let moved = "old app data moved"
    private static let movedFromCopy = "old app daily copy moved"
}
