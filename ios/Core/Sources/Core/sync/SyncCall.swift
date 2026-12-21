/// A change a phone sends; `mark` is a random id made when it is sent.
public struct SyncChange: Sendable {
    public let mark: String
    public let record: SyncRecord

    public init(mark: String, record: SyncRecord) {
        self.mark = mark
        self.record = record
    }
}

/// A change as the server numbered it.
public struct SyncNumbered: Sendable {
    public let number: Int64
    public let change: SyncChange

    public init(number: Int64, change: SyncChange) {
        self.number = number
        self.change = change
    }
}

/// One ask of the sync call: the changes of one log, after the last number the phone has seen.
public struct SyncAsk: Sendable {
    public let log: SyncLog
    public let after: Int64
    public let sum: String?
    public let changes: [SyncChange]

    public init(log: SyncLog, after: Int64, sum: String?, changes: [SyncChange]) {
        self.log = log
        self.after = after
        self.sum = sum
        self.changes = changes
    }
}

/// A page of newer changes and how many are `left`; the last page carries the `sum`.
public struct SyncNewer: Sendable {
    public let upTo: Int64
    public let left: Int64
    public let changes: [SyncNumbered]
    public let sum: String?

    public init(upTo: Int64, left: Int64, changes: [SyncNumbered], sum: String?) {
        self.upTo = upTo
        self.left = left
        self.changes = changes
        self.sum = sum
    }
}

public enum SyncAnswer: Sendable {
    /// Nothing was newer than the ask's number: every change went in, numbered up to `upTo`.
    case taken(upTo: Int64)
    /// Something was newer, so nothing was taken.
    case newer(SyncNewer)
    /// The phone and the server know different things: forget the number and the copies, ask from 0.
    case startOver
}
