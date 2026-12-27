/// The tokens of a signed-in account, with the name it is shown by (`AccountName.of`) and its
/// email. They are kept sealed on the phone, never in plain settings.
public struct Session: Equatable, Sendable, CustomStringConvertible {
    public let accessToken: String
    public let refreshToken: String
    public var userName: String
    public var email: String
    /// The account's id on the server, what the synced copies belong to; empty while the phone has not learned it.
    public var accountId: String

    public init(accessToken: String, refreshToken: String, userName: String = "", email: String = "", accountId: String = "") {
        self.accessToken = accessToken
        self.refreshToken = refreshToken
        self.userName = userName
        self.email = email
        self.accountId = accountId
    }

    public func toJson() -> JsonObject {
        JsonObject([
            ("accessToken", .string(accessToken)),
            ("refreshToken", .string(refreshToken)),
            ("userName", .string(userName)),
            ("email", .string(email)),
            ("accountId", .string(accountId)),
        ])
    }

    /// What the settings show of the account: never the tokens.
    public var summary: AccountSummary { AccountSummary(userName: userName, email: email) }

    /// This account with `known` as its name and email.
    func with(_ known: AccountSummary) -> Session {
        Session(accessToken: accessToken, refreshToken: refreshToken, userName: known.userName, email: known.email, accountId: accountId)
    }

    /// This account with what the server keeps of it.
    func with(_ known: AccountInfo) -> Session {
        var session = with(known.summary)
        session.accountId = known.id
        return session
    }

    /// Keeps the tokens out of logs and crash reports.
    public var description: String { "Session(accessToken=***, refreshToken=***)" }

    /// Reads what `toJson` wrote; throws `InvalidValue` for any other shape.
    public static func from(_ json: JsonValue) throws -> Session {
        guard case .object(let members) = json else { throw InvalidValue("session is not an object") }
        func text(_ key: String) throws -> String {
            guard case .string(let value) = members[key] else { throw InvalidValue("\(key) is not a string") }
            return value
        }
        func optionalText(_ key: String) -> String {
            if case .string(let value) = members[key] { return value }
            return ""
        }
        return Session(
            accessToken: try text("accessToken"),
            refreshToken: try text("refreshToken"),
            // A session the old app kept had no name or email: they read as empty.
            userName: optionalText("userName"),
            email: optionalText("email"),
            accountId: optionalText("accountId")
        )
    }
}

/// What the server keeps of an account: its `id` and what the screens show of it.
public struct AccountInfo: Equatable, Sendable {
    public let id: String
    public let summary: AccountSummary

    public init(id: String, summary: AccountSummary) {
        self.id = id
        self.summary = summary
    }
}

/// The account as the screens show it. Either part is empty while the server has not told it.
public struct AccountSummary: Equatable, Hashable, Sendable {
    public let userName: String
    public let email: String

    public init(userName: String, email: String) {
        self.userName = userName
        self.email = email
    }

    /// The email with half of its name hidden; empty when it is not known.
    public var hiddenEmail: String { AccountName.hiddenEmail(email) }

    /// What names the account: its name, else its half-hidden email, else nil, for the caller's own word.
    public var shownName: String? {
        if !userName.isEmpty { return userName }
        return email.isEmpty ? nil : hiddenEmail
    }

    /// The letter in the account's picture: the first letter or digit of its name, else of its
    /// email; empty when there is none.
    public var initial: String {
        (userName + email).first { $0.isLetter || $0.isNumber }.map { $0.uppercased() } ?? ""
    }
}
