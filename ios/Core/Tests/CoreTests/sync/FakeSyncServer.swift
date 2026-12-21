import Core

/// The sync call as bbh-api answers it, in memory: two numbered logs, a record keeping only its
/// latest change, pages after a number, and the sum compared before anything is taken.
final class FakeSyncServer {
    private struct Kept {
        let number: Int64
        let mark: String
        let record: SyncRecord
    }

    private struct Log {
        var latest: Int64 = 0
        var kept: [SyncKey: Kept] = [:]
    }

    private let pageSize: Int
    private var logs: [SyncLog: Log] = [.records: Log(), .history: Log()]

    init(pageSize: Int = 3) { self.pageSize = pageSize }

    func exchange(_ ask: SyncAsk) -> SyncAnswer {
        var log = logs[ask.log] ?? Log()
        if ask.after > log.latest { return .startOver }
        if ask.after < log.latest { return .newer(page(ask.log, log, ask.after)) }
        if let sum = ask.sum, sum != Self.sum(ask.log, log) { return .startOver }
        var number = log.latest
        for change in ask.changes {
            if let known = log.kept[change.record.key], ask.log == .history || known.mark == change.mark { continue }
            number += 1
            log.kept[change.record.key] = Kept(number: number, mark: change.mark, record: change.record)
        }
        log.latest = number
        logs[ask.log] = log
        return .taken(upTo: number)
    }

    /// `record` taken from another phone, a newer app's perhaps, whatever this app makes of it.
    func sentByAnother(_ name: SyncLog, _ record: SyncRecord) {
        var log = logs[name] ?? Log()
        log.latest += 1
        log.kept[record.key] = Kept(number: log.latest, mark: "another-\(log.latest)", record: record)
        logs[name] = log
    }

    /// The records the account keeps in `log`.
    func records(_ log: SyncLog) -> [SyncKey: SyncRecord] { (logs[log]?.kept ?? [:]).mapValues(\.record) }

    /// The server as it is now, to be put back later.
    func backup() -> () -> Void {
        let saved = logs
        return { [weak self] in self?.logs = saved }
    }

    private func page(_ name: SyncLog, _ log: Log, _ after: Int64) -> SyncNewer {
        let newer = log.kept.values.filter { $0.number > after }.sorted { $0.number < $1.number }
        let page = Array(newer.prefix(pageSize))
        let left = Int64(newer.count - page.count)
        return SyncNewer(
            upTo: page.last?.number ?? after,
            left: left,
            changes: page.map { SyncNumbered(number: $0.number, change: SyncChange(mark: $0.mark, record: $0.record)) },
            sum: left == 0 ? Self.sum(name, log) : nil
        )
    }

    private static func sum(_ name: SyncLog, _ log: Log) -> String {
        SyncSum.of(name, log.kept.values.map { SyncSumLine(part: $0.record.part, id: $0.record.id, mark: $0.mark) })
    }
}
