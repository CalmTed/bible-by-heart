// The bodies of the account calls, as they cross the network. Mirrors the bbh-shared contract
// package; the field names are the server's. Requests turn into JSON, answers are read from it
// and refuse a shape they do not expect with `ApiFormatException`. Their text form keeps tokens,
// codes and emails out of logs and crash reports.

/// An answer whose JSON does not have the shape the contract promises.
public struct ApiFormatException: Error, Equatable, CustomStringConvertible {
    public let description: String

    public init(_ description: String) { self.description = description }
}

/// Who may see an account's profile.
public enum ProfileVisibility: String, Sendable {
    case `private` = "private"
    case referenceLinkOnly = "reference_link_olny"
    case `public` = "public"
}

/// Who may see an account's learning data.
public enum DataVisibility: String, Sendable {
    case `private` = "private"
    case `public` = "public"
}

/// A login provider the server knows.
public enum OauthProvider: String, Sendable {
    case google
    case apple
}

/// `ApiEndpoint.oauthLogin`, answered with a `LoginResponse`; `idToken` is what the provider made on
/// this phone. Apple's also carry the `nonce` the token was asked over and the one-time `authorizationCode`.
public struct OauthLoginRequest: Equatable, Sendable, CustomStringConvertible {
    public let provider: OauthProvider
    public let idToken: String
    public let appLanguage: AppLanguage?
    public let nonce: String?
    public let authorizationCode: String?

    public init(
        provider: OauthProvider, idToken: String, appLanguage: AppLanguage? = nil, nonce: String? = nil, authorizationCode: String? = nil
    ) {
        self.provider = provider
        self.idToken = idToken
        self.appLanguage = appLanguage
        self.nonce = nonce
        self.authorizationCode = authorizationCode
    }

    public func toJson() -> JsonValue {
        jsonOf(
            ("provider", .string(provider.rawValue)),
            ("idToken", .string(idToken)),
            ("nonce", nonce.map { .string($0) }),
            ("authorizationCode", authorizationCode.map { .string($0) }),
            ("appLanguage", appLanguage.map { .string($0.wire) })
        )
    }

    public var description: String {
        "OauthLoginRequest(provider=\(provider), idToken=***, appLanguage=\(appLanguage.map { "\($0)" } ?? "nil"), nonce=***, authorizationCode=***)"
    }
}

/// `ApiEndpoint.requestEmailCode`: a six-digit sign-in code is sent to `email`, written in
/// `appLanguage`; answered with 429 and Retry-After when one went out less than a minute ago.
public struct RequestEmailCodeRequest: Equatable, Sendable, CustomStringConvertible {
    public let email: String
    public let appLanguage: AppLanguage?

    public init(email: String, appLanguage: AppLanguage? = nil) {
        self.email = email
        self.appLanguage = appLanguage
    }

    public func toJson() -> JsonValue {
        jsonOf(("email", .string(email)), ("appLanguage", appLanguage.map { .string($0.wire) }))
    }

    public var description: String { "RequestEmailCodeRequest(email=***, appLanguage=\(appLanguage.map { "\($0)" } ?? "nil"))" }
}

/// `ApiEndpoint.emailCodeLogin`, answered with a `LoginResponse`: signs in with the code sent to
/// `email`, making the account on the first sign-in.
public struct EmailCodeLoginRequest: Equatable, Sendable, CustomStringConvertible {
    public let email: String
    public let code: String
    public let appLanguage: AppLanguage?

    public init(email: String, code: String, appLanguage: AppLanguage? = nil) {
        self.email = email
        self.code = code
        self.appLanguage = appLanguage
    }

    public func toJson() -> JsonValue {
        jsonOf(("email", .string(email)), ("code", .string(code)), ("appLanguage", appLanguage.map { .string($0.wire) }))
    }

    public var description: String {
        "EmailCodeLoginRequest(email=***, code=***, appLanguage=\(appLanguage.map { "\($0)" } ?? "nil"))"
    }
}

public struct LoginResponse: Equatable, Sendable, CustomStringConvertible {
    public let token: String
    public let refreshToken: String

    public init(token: String, refreshToken: String) {
        self.token = token
        self.refreshToken = refreshToken
    }

    public static func from(_ json: JsonValue) throws(ApiFormatException) -> LoginResponse {
        LoginResponse(token: try json.wireString("token"), refreshToken: try json.wireString("refreshToken"))
    }

    public var description: String { "LoginResponse(token=***, refreshToken=***)" }
}

/// `ApiEndpoint.refreshToken`
public struct RefreshTokenRequest: Equatable, Sendable, CustomStringConvertible {
    public let accessToken: String
    public let refreshToken: String

    public init(accessToken: String, refreshToken: String) {
        self.accessToken = accessToken
        self.refreshToken = refreshToken
    }

    public func toJson() -> JsonValue {
        jsonOf(("accessToken", .string(accessToken)), ("refreshToken", .string(refreshToken)))
    }

    public var description: String { "RefreshTokenRequest(accessToken=***, refreshToken=***)" }
}

public struct RefreshTokenResponse: Equatable, Sendable, CustomStringConvertible {
    public let newAccessToken: String
    public let refreshToken: String

    public init(newAccessToken: String, refreshToken: String) {
        self.newAccessToken = newAccessToken
        self.refreshToken = refreshToken
    }

    public static func from(_ json: JsonValue) throws(ApiFormatException) -> RefreshTokenResponse {
        RefreshTokenResponse(newAccessToken: try json.wireString("newAccessToken"), refreshToken: try json.wireString("refreshToken"))
    }

    public var description: String { "RefreshTokenResponse(newAccessToken=***, refreshToken=***)" }
}

/// `ApiEndpoint.editUserData`; only the fields given are changed.
public struct EditUserRequest: Equatable, Sendable {
    public let uuid: String
    public let appLanguage: AppLanguage?
    public let userTitle: String?
    public let birthDate: Int64?
    public let isProfilePublic: ProfileVisibility?
    public let isDataPublic: DataVisibility?
    public let friends: String?
    public let blockedUsers: String?

    public init(
        uuid: String,
        appLanguage: AppLanguage? = nil,
        userTitle: String? = nil,
        birthDate: Int64? = nil,
        isProfilePublic: ProfileVisibility? = nil,
        isDataPublic: DataVisibility? = nil,
        friends: String? = nil,
        blockedUsers: String? = nil
    ) {
        self.uuid = uuid
        self.appLanguage = appLanguage
        self.userTitle = userTitle
        self.birthDate = birthDate
        self.isProfilePublic = isProfilePublic
        self.isDataPublic = isDataPublic
        self.friends = friends
        self.blockedUsers = blockedUsers
    }

    public func toJson() -> JsonValue {
        jsonOf(
            ("uuid", .string(uuid)),
            ("appLanguage", appLanguage.map { .string($0.wire) }),
            ("userTitle", userTitle.map { .string($0) }),
            ("birthDate", birthDate.map { .integer($0) }),
            ("isProfilePublic", isProfilePublic.map { .string($0.rawValue) }),
            ("isDataPublic", isDataPublic.map { .string($0.rawValue) }),
            ("friends", friends.map { .string($0) }),
            ("blockedUsers", blockedUsers.map { .string($0) })
        )
    }
}

extension AppLanguage {
    /// The server's name for an interface language. The server predates the interface's own codes
    /// and names Ukrainian "ua".
    var wire: String {
        switch self {
        case .english: "en"
        case .ukrainian: "ua"
        }
    }
}

/// An object of the given members, leaving out the absent ones.
private func jsonOf(_ members: (String, JsonValue?)...) -> JsonValue {
    .object(JsonObject(members.compactMap { key, value in value.map { (key, $0) } }))
}

extension JsonValue {
    fileprivate func wireString(_ key: String) throws(ApiFormatException) -> String {
        guard case .object(let members) = self else { throw ApiFormatException("not an object") }
        guard case .string(let value) = members[key] else { throw ApiFormatException("\(key) is not a string") }
        return value
    }
}
