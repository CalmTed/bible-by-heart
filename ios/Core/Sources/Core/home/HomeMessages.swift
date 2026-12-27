import Foundation

/// What a message from Fedir is about; a kind this app does not know yet is news.
public enum HomeMessageKind: String, CaseIterable, Sendable {
    case news
    case problem
    case maintenance

    public var code: String { rawValue }

    public static func of(_ code: String) -> HomeMessageKind { HomeMessageKind(rawValue: code) ?? .news }
}

/// A message from Fedir for home, as bbh-api serves it: shown from `start` until `end`, in ms.
public struct HomeMessage: Equatable, Sendable {
    public let id: String
    public let kind: HomeMessageKind
    public let start: Int64
    public let end: Int64
    /// "" where it was not written in that language.
    public let en: String
    public let uk: String

    public init(id: String, kind: HomeMessageKind, start: Int64, end: Int64, en: String, uk: String) {
        self.id = id
        self.kind = kind
        self.start = start
        self.end = end
        self.en = en
        self.uk = uk
    }
}

/// The messages last served and the ids of those the person closed, as the phone keeps them.
public struct KeptMessages: Equatable, Sendable {
    public let messages: [HomeMessage]
    public let closed: Set<String>

    public init(messages: [HomeMessage], closed: Set<String>) {
        self.messages = messages
        self.closed = closed
    }

    public static let none = KeptMessages(messages: [], closed: [])

    public func shown(now: Int64, language: AppLanguage) -> [ShownMessage] {
        HomeMessages.shown(messages, closed: closed, now: now, language: language)
    }

    /// When a message next begins or ends after `now`; nil when none will.
    public func nextChange(now: Int64) -> Int64? {
        messages.flatMap { [$0.start, $0.end] }.filter { $0 > now }.min()
    }

    /// The same, with the message `id` closed too.
    public func closing(_ id: String) -> KeptMessages { KeptMessages(messages: messages, closed: closed.union([id])) }
}

/// A message as home shows it.
public struct ShownMessage: Equatable, Sendable {
    public let id: String
    public let kind: HomeMessageKind
    public let text: String
}

/// Which of Fedir's messages home shows: those begun and not ended by the phone's own clock, so
/// the last ones served still come and go offline, and never one the person closed, whatever was
/// edited in it since. Each is in the interface's language, or in the other where only that one
/// was written.
public enum HomeMessages {
    public static func shown(_ messages: [HomeMessage], closed: Set<String>, now: Int64, language: AppLanguage) -> [ShownMessage] {
        messages
            .filter { $0.start <= now && now < $0.end && !closed.contains($0.id) }
            .sorted { ($0.start, $0.id) < ($1.start, $1.id) }
            .compactMap { message in
                let text = textIn(message, language)
                return text.isEmpty ? nil : ShownMessage(id: message.id, kind: message.kind, text: text)
            }
    }

    private static func textIn(_ message: HomeMessage, _ language: AppLanguage) -> String {
        let (own, other) = language == .english ? (message.en, message.uk) : (message.uk, message.en)
        return (isBlank(own) ? other : own).trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func isBlank(_ text: String) -> Bool { text.allSatisfy(\.isWhitespace) }

    /// The ids closed that are still among `served`: one no longer served will never come back.
    public static func stillClosed(_ closed: Set<String>, served: [HomeMessage]) -> Set<String> {
        closed.intersection(served.map(\.id))
    }

    /// The messages in bbh-api's answer, or in the copy of it the phone keeps.
    public static func read(_ text: String) throws -> [HomeMessage] {
        try Json.decode(text).asObject().required("messages").asArray().map { item in
            let row = try item.asObject()
            return HomeMessage(
                id: try row.required("id").asString(),
                kind: HomeMessageKind.of(try row.required("kind").asString()),
                start: try row.required("start").asInt64(),
                end: try row.required("end").asInt64(),
                en: try row["en"]?.asString() ?? "",
                uk: try row["uk"]?.asString() ?? ""
            )
        }
    }

    /// What the phone keeps. Disk work: run it on a worker, through the storage.
    public static func kept(_ device: DeviceStore) throws -> KeptMessages {
        KeptMessages(
            messages: try device.homeMessages().map(read) ?? [],
            closed: try device.closedMessages().map(readIds) ?? []
        )
    }

    /// Keeps the answer `served` in place of the last one, forgetting the closed ids it no longer holds.
    public static func keepServed(_ device: DeviceStore, _ served: String) throws -> KeptMessages {
        let messages = try read(served)
        let closed = stillClosed(try device.closedMessages().map(readIds) ?? [], served: messages)
        try device.setHomeMessages(served)
        try device.setClosedMessages(try writeIds(closed))
        return KeptMessages(messages: messages, closed: closed)
    }

    /// Closes the message `id` on this phone for good.
    public static func close(_ device: DeviceStore, _ id: String) throws {
        let closed = try device.closedMessages().map(readIds) ?? []
        try device.setClosedMessages(try writeIds(closed.union([id])))
    }

    /// The answer of bbh-api, as it came. The call blocks: run it on the task executor.
    public static func fetch(_ api: ApiClient) throws -> String {
        switch api.call(.get, .homeMessages) {
        case .ok(let body): body
        case .refused(let status, let message): throw NotServed("refused \(status): \(message)")
        case .noAnswer(let reason): throw NotServed(reason)
        case .incompatible(let serverVersion): throw NotServed("incompatible server \(serverVersion)")
        }
    }

    public static func writeIds(_ ids: Set<String>) throws -> String {
        try Json.encode(.array(ids.sorted().map { .string($0) }))
    }

    public static func readIds(_ text: String) throws -> Set<String> {
        Set(try Json.decode(text).asArray().map { try $0.asString() })
    }

    /// Why the server gave no messages.
    public struct NotServed: Error, CustomStringConvertible {
        public let description: String

        init(_ description: String) { self.description = description }
    }
}
