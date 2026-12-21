import Foundation

/// One sync of the phone with its account: the records log, then the history, each until nothing is
/// left to send. The phone's disk is touched only through `phone`, whose every call is short, so the
/// calls of `exchange` never wait inside the storage's lock. Blocking: run it on a worker. As the
/// history's pages come, `onHistoryLeft` hears how many of its changes are still to come, on the worker.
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

    public init(
        phone: any SyncPhone,
        exchange: @escaping (SyncAsk) -> AccountResult<SyncAnswer>,
        clock: @escaping () -> Int64 = { Storage.systemClock() },
        newMark: @escaping () -> String = { UUID().uuidString.lowercased() },
        changesPerAsk: Int = SyncRun.changesPerAsk,
        onHistoryLeft: @escaping (Int64) -> Void = { _ in }
    ) {
        self.phone = phone
        self.exchange = exchange
        self.clock = clock
        self.newMark = newMark
        self.changesPerAsk = changesPerAsk
        self.onHistoryLeft = onHistoryLeft
    }

    /// Done with whether any record was written on the phone; else why it stopped, with nothing half written.
    public func run() throws -> AccountResult<Bool> {
        var wrote = false
        for log in SyncLog.allCases {
            switch try runLog(log) {
            case .done(let written): wrote = wrote || written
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
                let pages: [SyncNewer]
                switch pagesAfter(log, known, first) {
                case .done(let all): pages = all
                case .refused(let status, let message): return .refused(status: status, message: message)
                case .unavailable(let reason): return .unavailable(reason: reason)
                }
                if let joined = try phone.join(before: known, pages: pages, now: clock()) {
                    wrote = wrote || !joined.written.isEmpty
                } else {
                    startOvers += 1
                    if startOvers > Self.maxStartOvers { return .unavailable(reason: "the \(log.rawValue) log's sum kept differing") }
                    try phone.keep(before: known, after: known.startOver())
                }
                side = try phone.read(log)
                wrote = wrote || side.wrote
                pending = side.copies.toSend(side.records)
            }
        }
        return .unavailable(reason: "the \(log.rawValue) log never settled")
    }

    /// Every page of newer changes, from `first` on.
    private func pagesAfter(_ log: SyncLog, _ known: SyncCopies, _ first: SyncNewer) -> AccountResult<[SyncNewer]> {
        var pages = [first]
        while let last = pages.last, last.left > 0 {
            if log == .history { onHistoryLeft(last.left) }
            switch exchange(known.askPage(after: last.upTo)) {
            case .done(.newer(let next)): pages.append(next)
            case .done: return .unavailable(reason: "a page of newer changes did not come")
            case .refused(let status, let message): return .refused(status: status, message: message)
            case .unavailable(let reason): return .unavailable(reason: reason)
            }
        }
        return .done(pages)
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
