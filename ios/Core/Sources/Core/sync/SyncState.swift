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

/// What came back when a sync stopped, for a report: the server's `status`, nil when none answered,
/// and the `text` said.
public struct SyncDetail: Sendable, Equatable {
    public let status: Int?
    public let text: String

    public init(status: Int?, text: String) {
        self.status = status
        self.text = text
    }

    public static func of<T>(_ outcome: AccountResult<T>) -> SyncDetail? {
        switch outcome {
        case .done: return nil
        case .refused(let status, let message): return SyncDetail(status: status, text: message)
        case .unavailable(let reason): return SyncDetail(status: nil, text: reason)
        }
    }
}

/// What a person can do about a sync that stopped.
public enum SyncAdvice: Sendable, Equatable {
    /// Wait for a connection.
    case offline

    /// Wait: the server is at fault.
    case server

    /// Wait: too many tries.
    case busy
    case signIn

    /// The admin paused the account or its sync.
    case paused
    case report

    /// The advice for a `problem` whose answer had `status`.
    public static func of(_ problem: SyncProblem, status: Int?) -> SyncAdvice {
        guard problem != .offline, let status else { return .offline }
        switch status {
        case 500...: return .server
        case 429: return .busy
        case 401: return .signIn
        case 403, 423: return .paused
        default: return .report
        }
    }
}

/// What the settings row says of sync.
public enum SyncLine: Sendable, Equatable { case off, running, historyLeft, offline, refused, last, never }

/// Sync as the settings row shows it: the person's `choice`, whether a sync runs now with how many
/// tests of the history are still to come (`historyLeft`), when it last went to the end, and why the
/// last one stopped, with what came back then (`detail`).
public struct SyncState: Sendable, Equatable {
    public var choice: SyncChoice?
    public var running = false
    public var historyLeft: Int64?
    public var lastAt: Int64?
    public var problem: SyncProblem?
    public var detail: SyncDetail?

    public init(
        choice: SyncChoice? = nil, running: Bool = false, historyLeft: Int64? = nil, lastAt: Int64? = nil, problem: SyncProblem? = nil,
        detail: SyncDetail? = nil
    ) {
        self.choice = choice
        self.running = running
        self.historyLeft = historyLeft
        self.lastAt = lastAt
        self.problem = problem
        self.detail = detail
    }

    /// What to do about the last sync that stopped; nil when it did not.
    public var advice: SyncAdvice? { problem.map { SyncAdvice.of($0, status: detail?.status) } }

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
