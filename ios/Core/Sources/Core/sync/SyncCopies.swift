/// What a phone knows of one log of the account: up to which number it has seen it (`after`), and
/// every record as last synced with its mark. Only what differs from these copies is sent, and the
/// sum of these copies is what the server's is compared with.
public struct SyncCopies: Sendable {
    public let log: SyncLog
    public let after: Int64
    public let copies: [SyncKey: SyncCopy]
    public let start: SyncStart

    public init(log: SyncLog, after: Int64 = 0, copies: [SyncKey: SyncCopy] = [:], start: SyncStart = .firstSync) {
        self.log = log
        self.after = after
        self.copies = copies
        self.start = start
    }

    public var sum: String { SyncCopies.sum(log, copies) }

    /// What there is to send of the phone's `records`: those whose contents differ from their copy,
    /// never by time alone; a test once. Tags go before passages, passages before modes and settings,
    /// so the account never holds a record that points to one it has not got.
    public func toSend(_ records: [SyncRecord]) -> [SyncRecord] {
        let parts = log.parts
        return
            records
            .filter { record in
                guard let copy = copies[record.key]?.record else { return true }
                return log == .records && !copy.sameContent(record)
            }
            .sorted { a, b in
                let partA = parts.firstIndex(of: a.part) ?? 0
                let partB = parts.firstIndex(of: b.part) ?? 0
                if partA != partB { return partA < partB }
                return Array(a.id.utf16).lexicographicallyPrecedes(Array(b.id.utf16))
            }
    }

    /// The ask that sends `changes`.
    public func ask(_ changes: [SyncChange]) -> SyncAsk { SyncAsk(log: log, after: after, sum: sum, changes: changes) }

    /// The ask for the page after `after` while the newer changes come.
    public func askPage(after: Int64) -> SyncAsk { SyncAsk(log: log, after: after, sum: nil, changes: []) }

    /// The account took `sent`, numbered up to `upTo`: they are the copies now.
    public func taken(_ sent: [SyncChange], upTo: Int64) -> SyncCopies {
        var copies = self.copies
        for change in sent { copies[change.record.key] = SyncCopy(record: change.record, mark: change.mark) }
        return SyncCopies(log: log, after: upTo, copies: copies, start: .again)
    }

    /// The phone forgets its number and its copies, keeps its records, and asks from 0.
    public func startOver() -> SyncCopies { SyncCopies(log: log, start: start) }

    /// Joins the `pages` of newer changes, the last one included, with the phone's own `records`:
    /// the copies they make, and the records the phone writes. Nil when the copies' sum is not the
    /// server's: then the phone starts over, having written nothing.
    public func joined(_ pages: [SyncNewer], records: [SyncRecord], now: Int64) -> Joined? {
        guard let last = pages.last else { return Joined(copies: self, written: []) }
        var incomingOrder: [SyncKey] = []
        var incoming: [SyncKey: SyncCopy] = [:]
        for numbered in pages.flatMap(\.changes).sorted(by: { $0.number < $1.number }) {
            let key = numbered.change.record.key
            if incoming[key] == nil { incomingOrder.append(key) }
            incoming[key] = SyncCopy(record: numbered.change.record, mark: numbered.change.mark)
        }
        let joinedCopies = copies.merging(incoming) { _, new in new }
        guard last.left == 0, last.sum == SyncCopies.sum(log, joinedCopies) else { return nil }
        let after = SyncCopies(log: log, after: last.upTo, copies: joinedCopies, start: .again)
        var mine: [SyncKey: SyncRecord] = [:]
        for record in records { mine[record.key] = record }
        let arrived = incomingOrder.compactMap { incoming[$0]?.record }
        if log == .history {
            return Joined(copies: after, written: arrived.filter { mine[$0.key] == nil })
        }
        var order = records.map(\.key)
        var joined = mine
        for theirs in arrived {
            if let own = mine[theirs.key] {
                joined[theirs.key] = SyncJoin.join(base: copies[theirs.key]?.record, mine: own, theirs: theirs, start: start)
            } else {
                order.append(theirs.key)
                joined[theirs.key] = theirs
            }
        }
        for changed in SyncTwins.join(order.compactMap { joined[$0] }, synced: Set(joinedCopies.keys), now: now) {
            joined[changed.key] = changed
        }
        let written = order.compactMap { key -> SyncRecord? in
            guard let record = joined[key] else { return nil }
            if let own = mine[key], own.same(record) { return nil }
            return record
        }
        return Joined(copies: after, written: written)
    }

    /// The copies after a join, and the records the phone writes.
    public struct Joined: Sendable {
        public let copies: SyncCopies
        public let written: [SyncRecord]
    }

    private static func sum(_ log: SyncLog, _ copies: [SyncKey: SyncCopy]) -> String {
        SyncSum.of(log, copies.values.map { SyncSumLine(part: $0.record.part, id: $0.record.id, mark: $0.mark) })
    }
}
