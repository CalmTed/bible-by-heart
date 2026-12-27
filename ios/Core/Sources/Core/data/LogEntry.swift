/// One line of the device's log: an event the app went through, or an error it met. Never synced.
public struct LogEntry: Hashable, Sendable {
    public let id: String
    public let createdAt: Int64
    public let kind: LogKind
    public let tag: String
    public let message: String

    public init(id: String, createdAt: Int64, kind: LogKind, tag: String, message: String) {
        self.id = id
        self.createdAt = createdAt
        self.kind = kind
        self.tag = tag
        self.message = message
    }
}

/// `rawValue` is what is stored.
public enum LogKind: String, CaseIterable, Sendable {
    case event = "EVENT"
    case error = "ERROR"
}
