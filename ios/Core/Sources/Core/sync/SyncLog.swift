/// The two numbered logs the server keeps for an account, and the parts each holds. Mirrors the
/// bbh-shared contract package.
public enum SyncLog: String, CaseIterable, Sendable {
    case records
    case history

    public var parts: [SyncPart] {
        switch self {
        case .records: [.tags, .passages, .trainModes, .settings]
        case .history: [.history]
        }
    }
}

public enum SyncPart: String, CaseIterable, Sendable {
    case tags
    case passages
    case trainModes
    case settings
    case history
}
