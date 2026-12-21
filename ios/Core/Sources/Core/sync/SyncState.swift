import Foundation

/// What the person answered when asked whether the phone syncs with the signed-in account.
public enum SyncChoice: String, Sendable, CaseIterable {
    case on = "on"
    case notNow = "not-now"
}

/// Why the last sync stopped, said in plain words on the settings row.
public enum SyncProblem: Sendable, Equatable {
    /// The server could not be reached: no network, or the server is down.
    case offline

    /// The server answered, but did not take the sync.
    case refused

    /// The problem `outcome` tells of; nil when it went well, or nobody is signed in.
    public static func of<T>(_ outcome: AccountResult<T>) -> SyncProblem? {
        switch outcome {
        case .done: return nil
        case .refused: return .refused
        case .unavailable(let reason): return reason == AccountFlows.notSignedIn ? nil : .offline
        }
    }
}

/// What the settings row says of sync.
public enum SyncLine: Sendable, Equatable { case off, running, historyLeft, offline, refused, last, never }

/// Sync as the settings row shows it: the person's `choice`, whether a sync runs now with how many
/// tests of the history are still to come (`historyLeft`), when it last went to the end, and why the
/// last one stopped.
public struct SyncState: Sendable, Equatable {
    public var choice: SyncChoice?
    public var running = false
    public var historyLeft: Int64?
    public var lastAt: Int64?
    public var problem: SyncProblem?

    public init(
        choice: SyncChoice? = nil, running: Bool = false, historyLeft: Int64? = nil, lastAt: Int64? = nil, problem: SyncProblem? = nil
    ) {
        self.choice = choice
        self.running = running
        self.historyLeft = historyLeft
        self.lastAt = lastAt
        self.problem = problem
    }

    public var agreed: Bool { choice == .on }

    /// Whether the account's history is still coming: agreed, and no sync went to the end yet, as the
    /// first that does brings all of it. The stats say so until then.
    public var historyComing: Bool { agreed && lastAt == nil }

    public var line: SyncLine {
        if !agreed { return .off }
        if running && (historyLeft ?? 0) > 0 { return .historyLeft }
        if running { return .running }
        if problem == .offline { return .offline }
        if problem == .refused { return .refused }
        return lastAt != nil ? .last : .never
    }
}
