/// The phone holds records last synced with another account than the one signed in: `unsynced` of
/// its passages, tags, train modes and tests were changed or made after that and never reached it.
public struct OtherAccount: Equatable, Sendable {
    public let unsynced: Int

    public init(unsynced: Int) { self.unsynced = unsynced }
}

/// What the question before a first sync has to say of the phone it is asked on: the `other` account
/// whose records it holds, and whether the history removed from it comes back (`historyReturns`).
public struct SyncQuestion: Equatable, Sendable {
    public let other: OtherAccount?
    public let historyReturns: Bool

    public init(other: OtherAccount? = nil, historyReturns: Bool = false) {
        self.other = other
        self.historyReturns = historyReturns
    }
}

/// What the question before the first sync answers of `OtherAccount`'s records.
public enum OtherRecords: Sendable {
    /// The same person: they join this account.
    case add
    /// Someone else: they leave this phone, kept in a silent copy first, and stay in the other account.
    case remove
}

/// Whose records the phone holds: asked before anything is sent to an account.
public enum SyncOwner {
    /// Why a sync stopped before sending anything: the phone holds `other` records.
    public static let otherAccount = "another account's records"

    /// The other account the phone's records were synced with, when no log of the phone's belongs to
    /// `account`; nil when they are this account's, were never synced, or are only what every phone
    /// makes by itself (`holdsNothing`). A log already synced with
    /// `account` means the person chose, so a run stopped between the two logs never asks again.
    /// `account` is the server's id of it, never empty.
    public static func other(_ parts: Storage.Parts, account: String) throws -> OtherAccount? {
        if account.isEmpty { throw StoredDataError("an account without its id") }
        let accounts = try parts.sync.accounts()
        if try accounts.isEmpty || accounts.values.contains(account) || holdsNothing(parts) { return nil }
        var unsynced = 0
        for (log, owner) in accounts {
            let copies = try parts.sync.read(log, account: owner)
            unsynced += copies.toSend(try SyncStoredPhone.records(parts, copies)).filter { $0.part != .settings }.count
        }
        return OtherAccount(unsynced: unsynced)
    }

    /// What the question says on this phone to the person signed in to `account`; see `other`.
    public static func question(_ parts: Storage.Parts, account: String) throws -> SyncQuestion {
        let accounts = try parts.sync.accounts()
        return SyncQuestion(
            other: try other(parts, account: account), historyReturns: accounts[.records] == account && accounts[.history] == nil)
    }

    /// Whether the phone holds no passage, test, tag or train mode of a person's, deleted ones
    /// included: only «Selected» and the built-in mode.
    private static func holdsNothing(_ parts: Storage.Parts) throws -> Bool {
        guard try parts.passages.allWithDeleted().isEmpty, try parts.history.ids().isEmpty else { return false }
        let swipeTag = try parts.settings.read().swipeTagId
        return try parts.tags.allWithDeleted().allSatisfy { $0.id == swipeTag }
            && parts.trainModes.allWithDeleted().allSatisfy(\.builtIn)
    }
}
