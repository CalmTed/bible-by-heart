/// The phone's side of a `SyncRun`: its records and what it knows of one account's logs. Each call
/// is one piece of disk work, so no network call ever waits inside it.
public protocol SyncPhone {
    /// What the phone knows of `log` and its own records of it, read together. A test already synced
    /// may come as its id alone: it is never sent again, only known. A record that waited for an update
    /// of the app, as its copy, and that this app now reads is written first (see `SyncForm.readable`).
    func read(_ log: SyncLog) throws -> SyncSide

    /// The account took what was sent: `after` are the copies now; `before` is what `read` gave.
    func keep(before: SyncCopies, after: SyncCopies) throws

    /// In one transaction: the phone's records read again, so a change made meanwhile is joined too
    /// and never overwritten; then joined with `pages` (see `SyncCopies.joined`), the records it makes
    /// written, and returned, but for those it cannot read yet, and the copies kept. Nil, with nothing
    /// written, when the sums differ. The history's `pages` come one at a time, each in a write of its
    /// own and joined before it, as tests are only added, so no write holds the storage long.
    func join(before: SyncCopies, pages: [SyncNewer], now: Int64) throws -> SyncCopies.Joined?
}

/// What the phone knows of a log, and its own records of it; `wrote` when reading it wrote records that had waited.
public struct SyncSide: Sendable {
    public let copies: SyncCopies
    public let records: [SyncRecord]
    public let wrote: Bool

    public init(copies: SyncCopies, records: [SyncRecord], wrote: Bool = false) {
        self.copies = copies
        self.records = records
        self.wrote = wrote
    }
}
