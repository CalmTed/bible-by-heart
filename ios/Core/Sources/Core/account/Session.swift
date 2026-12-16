/// The tokens of a signed-in account, with the name and email the server gave for it. They are
/// kept sealed on the phone, never in plain settings.
public struct Session: Equatable, Sendable, CustomStringConvertible {
    public let accessToken: String
    public let refreshToken: String
    public var userName: String
    public var email: String

    public init(accessToken: String, refreshToken: String, userName: String = "", email: String = "") {
        self.accessToken = accessToken
        self.refreshToken = refreshToken
        self.userName = userName
        self.email = email
    }

    public func toJson() -> JsonObject {
        JsonObject([
            ("accessToken", .string(accessToken)),
            ("refreshToken", .string(refreshToken)),
            ("userName", .string(userName)),
            ("email", .string(email)),
        ])
    }

    /// What the settings show of the account: never the tokens.
    public var summary: AccountSummary { AccountSummary(userName: userName, email: email) }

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
            email: optionalText("email")
        )
    }
}

/// The account as the settings show it.
public struct AccountSummary: Equatable, Hashable, Sendable {
    public let userName: String
    public let email: String

    public init(userName: String, email: String) {
        self.userName = userName
        self.email = email
    }

    /// What names the account on a button: its name, else its email, else nil, for the caller's own word.
    public var shownName: String? {
        if !userName.isEmpty { return userName }
        return email.isEmpty ? nil : email
    }
}
