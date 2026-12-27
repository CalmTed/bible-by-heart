import Foundation

/// One sync of the phone with its account: the records log, then the history, each until nothing is
/// left to send. The phone's disk is touched only through `phone`, whose every call is short, so the
/// calls of `exchange` never wait inside the storage's lock. Blocking: run it on a worker. As the
/// history's pages are written, one write each, `onHistoryLeft` hears how many of its changes are still
/// to come, and `onWritten` hears of records written that the run's end does not tell of: the records
/// log's, before the history comes, and the history's pages when the run stops before its last; both on
/// the worker.
public struct SyncRun {
    /// The server's own limits on one ask, with room for what wraps the changes.
    public static let changesPerAsk = 200
    public static let askBytes = 240 * 1024

    /// What a change adds around its record: its part and mark.
    private static let changeBytes = 80

    /// Far above what a log of the largest account needs.
    private static let maxAsks = 2000
    private static let maxStartOvers = 3

    private let phone: any SyncPhone
    private let exchange: (SyncAsk) -> AccountResult<SyncAnswer>
    private let clock: () -> Int64
    private let newMark: () -> String
    private let changesPerAsk: Int
    private let onHistoryLeft: (Int64) -> Void
    private let onWritten: () -> Void

    public init(
        phone: any SyncPhone,
        exchange: @escaping (SyncAsk) -> AccountResult<SyncAnswer>,
        clock: @escaping () -> Int64 = { Storage.systemClock() },
        newMark: @escaping () -> String = { UUID().uuidString.lowercased() },
        changesPerAsk: Int = SyncRun.changesPerAsk,
        onHistoryLeft: @escaping (Int64) -> Void = { _ in },
        onWritten: @escaping () -> Void = {}
    ) {
        self.phone = phone
        self.exchange = exchange
        self.clock = clock
        self.newMark = newMark
        self.changesPerAsk = changesPerAsk
        self.onHistoryLeft = onHistoryLeft
        self.onWritten = onWritten
    }

    /// Done with whether any record was written on the phone; else why it stopped: pages of the history that came stay written.
    public func run() throws -> AccountResult<Bool> {
        var wrote = false
        for log in SyncLog.allCases {
            switch try runLog(log) {
            case .done(let written):
                wrote = wrote || written
                if log == .records && written { onWritten() }
            case .refused(let status, let message): return .refused(status: status, message: message)
            case .unavailable(let reason): return .unavailable(reason: reason)
            }
        }
        return .done(wrote)
    }

    private func runLog(_ log: SyncLog) throws -> AccountResult<Bool> {
        var startOvers = 0
        var side = try phone.read(log)
        var wrote = side.wrote
        var pending = side.copies.toSend(side.records)
        for _ in 0..<Self.maxAsks {
            let changes = batch(pending).map { SyncChange(mark: newMark(), record: $0) }
            let known = side.copies
            switch exchange(known.ask(changes)) {
            case .refused(let status, let message): return .refused(status: status, message: message)
            case .unavailable(let reason): return .unavailable(reason: reason)
            case .done(.taken(let upTo)):
                let after = known.taken(changes, upTo: upTo)
                try phone.keep(before: known, after: after)
                if log == .history {
                    // Tests are only ever added: what was sent leaves the front, and a test
                    // added meanwhile goes with the next run, so years of them are read once.
                    side = SyncSide(copies: after, records: side.records)
                    pending = Array(pending.dropFirst(changes.count))
                } else {
                    side = try phone.read(log)
                    wrote = wrote || side.wrote
                    pending = side.copies.toSend(side.records)
                }
                if pending.isEmpty { return .done(wrote) }
            case .done(.startOver):
                startOvers += 1
                if startOvers > Self.maxStartOvers { return .unavailable(reason: "the \(log.rawValue) log kept starting over") }
                try phone.keep(before: known, after: known.startOver())
                side = try phone.read(log)
                wrote = wrote || side.wrote
                pending = side.copies.toSend(side.records)
            case .done(.newer(let first)):
                switch try (log == .history ? joinPageByPage(known, first) : joinAllPages(known, first)) {
                case .done(let written?): wrote = wrote || written
                case .done(nil):
                    startOvers += 1
                    if startOvers > Self.maxStartOvers { return .unavailable(reason: "the \(log.rawValue) log's sum kept differing") }
                case .refused(let status, let message): return .refused(status: status, message: message)
                case .unavailable(let reason): return .unavailable(reason: reason)
                }
                side = try phone.read(log)
                wrote = wrote || side.wrote
                pending = side.copies.toSend(side.records)
            }
        }
        return .unavailable(reason: "the \(log.rawValue) log never settled")
    }

    /// Every page of newer changes, from `first` on, joined at once, as records go in only when all
    /// their pages came: done with whether the phone wrote any, or nil when the sums differed and the
    /// phone started over.
    private func joinAllPages(_ known: SyncCopies, _ first: SyncNewer) throws -> AccountResult<Bool?> {
        var pages = [first]
        while let last = pages.last, last.left > 0 {
            switch nextPage(known, last) {
            case .done(let next): pages.append(next)
            case .refused(let status, let message): return .refused(status: status, message: message)
            case .unavailable(let reason): return .unavailable(reason: reason)
            }
        }
        guard let joined = try phone.join(before: known, pages: pages, now: clock()) else { return try startedOver(known) }
        return .done(!joined.written.isEmpty)
    }

    /// The history's pages from `first` on, each written as it comes, so the phone is used meanwhile
    /// and never holds them all; the last one's sum checks them all. As `joinAllPages`.
    private func joinPageByPage(_ known: SyncCopies, _ first: SyncNewer) throws -> AccountResult<Bool?> {
        var copies = known
        var page = first
        var wrote = false
        while true {
            guard let joined = try phone.join(before: copies, pages: [page], now: clock()) else { return try startedOver(copies) }
            copies = joined.copies
            wrote = wrote || !joined.written.isEmpty
            onHistoryLeft(page.left)
            if page.left == 0 { return .done(wrote) }
            switch nextPage(copies, page) {
            case .done(let next): page = next
            case .refused(let status, let message):
                if wrote { onWritten() }
                return .refused(status: status, message: message)
            case .unavailable(let reason):
                if wrote { onWritten() }
                return .unavailable(reason: reason)
            }
        }
    }

    private func nextPage(_ known: SyncCopies, _ last: SyncNewer) -> AccountResult<SyncNewer> {
        switch exchange(known.askPage(after: last.upTo)) {
        case .done(.newer(let next)): return .done(next)
        case .done: return .unavailable(reason: "a page of newer changes did not come")
        case .refused(let status, let message): return .refused(status: status, message: message)
        case .unavailable(let reason): return .unavailable(reason: reason)
        }
    }

    /// The sums differed: the phone forgets `known` and asks from 0.
    private func startedOver(_ known: SyncCopies) throws -> AccountResult<Bool?> {
        try phone.keep(before: known, after: known.startOver())
        return .done(nil)
    }

    /// As many of `records`, from the first, as one ask may carry.
    private func batch(_ records: [SyncRecord]) -> [SyncRecord] {
        var bytes = 0
        var batch: [SyncRecord] = []
        for record in records {
            let size = ((try? Json.encode(.object(record.json)))?.utf8.count ?? 0) + Self.changeBytes
            if batch.count == changesPerAsk || (!batch.isEmpty && bytes + size > Self.askBytes) { break }
            batch.append(record)
            bytes += size
        }
        return batch
    }
}
