/// How an account call ended. Refusals and missing answers are normal outcomes, never crashes.
public enum AccountResult<T: Sendable>: Sendable {
    case done(T)

    /// The server refused the call; `message` is its text, shown to the person as guidance.
    case refused(status: Int, message: String)

    /// No usable answer: offline, a timeout, a server this app does not speak, or a shape it does not know.
    case unavailable(reason: String)

    /// The same outcome with its value dropped.
    public var asVoid: AccountResult<Void> {
        switch self {
        case .done: .done(())
        case .refused(let status, let message): .refused(status: status, message: message)
        case .unavailable(let reason): .unavailable(reason: reason)
        }
    }

    public var isDone: Bool {
        if case .done = self { return true }
        return false
    }
}

extension AccountResult: Equatable where T: Equatable {}

/// The account calls of bbh-api. `saveSession` receives the tokens of every sign-in and refresh,
/// so the tokens never pass through the caller. Blocking: run it on the task executor.
public final class AccountClient: Sendable {
    private let api: ApiClient
    private let saveSession: @Sendable (Session) -> Void

    public init(api: ApiClient, saveSession: @escaping @Sendable (Session) -> Void) {
        self.api = api
        self.saveSession = saveSession
    }

    /// Asks for a sign-in code to be sent to `email`, the email written in `language`. The answer
    /// is the same whether or not an account has the email.
    public func requestEmailCode(_ email: String, _ language: AppLanguage?) -> AccountResult<Void> {
        send(.requestEmailCode, RequestEmailCodeRequest(email: email, appLanguage: language).toJson()) { _ in () }
    }

    /// Signs in with the `code` sent to `email` and keeps the session. The server makes the
    /// account, its mails in `language`, when the email has none.
    public func logInWithEmailCode(_ email: String, _ code: String, _ language: AppLanguage?) -> AccountResult<LoginResponse> {
        let result = send(.emailCodeLogin, EmailCodeLoginRequest(email: email, code: code, appLanguage: language).toJson()) {
            try LoginResponse.from(try Json.decode($0))
        }
        if case .done(let login) = result { saveSession(Session(accessToken: login.token, refreshToken: login.refreshToken)) }
        return result
    }

    /// Signs in with what a provider made on this phone (`request`) and keeps the session. The
    /// server makes the account, its mails in the request's language, when there is none.
    public func logInWithProvider(_ request: OauthLoginRequest) -> AccountResult<LoginResponse> {
        let result = send(.oauthLogin, request.toJson()) { try LoginResponse.from(try Json.decode($0)) }
        if case .done(let login) = result { saveSession(Session(accessToken: login.token, refreshToken: login.refreshToken)) }
        return result
    }

    /// Exchanges `session` for one with a new pair of tokens, its name and email the same, and keeps it.
    public func refresh(_ session: Session) -> AccountResult<Session> {
        let result = send(
            .refreshToken, RefreshTokenRequest(accessToken: session.accessToken, refreshToken: session.refreshToken).toJson()
        ) { try RefreshTokenResponse.from(try Json.decode($0)) }
        switch result {
        case .done(let pair):
            let fresh = Session(
                accessToken: pair.newAccessToken, refreshToken: pair.refreshToken, userName: session.userName, email: session.email)
            saveSession(fresh)
            return .done(fresh)
        case .refused(let status, let message): return .refused(status: status, message: message)
        case .unavailable(let reason): return .unavailable(reason: reason)
        }
    }

    /// The status the API answers an expired or unknown access token with.
    static let unauthorized = 401

    /// Makes `call` with the access token of `session`; a token that has expired is renewed and
    /// the call made once more.
    public func renewing<T>(_ session: Session, _ call: (_ accessToken: String) -> AccountResult<T>) -> AccountResult<T> {
        let first = call(session.accessToken)
        guard case .refused(Self.unauthorized, _) = first else { return first }
        switch refresh(session) {
        case .done(let fresh): return call(fresh.accessToken)
        case .refused(let status, let message): return .refused(status: status, message: message)
        case .unavailable(let reason): return .unavailable(reason: reason)
        }
    }

    /// The id, name and email the server keeps for the account of `accessToken`.
    public func userInfo(_ accessToken: String) -> AccountResult<AccountInfo> {
        userData(accessToken) { members in
            // The title is null in an account made before people had one.
            var title = ""
            if case .string(let chosen) = members["userTitle"] { title = chosen }
            let summary = AccountSummary(
                userName: AccountName.of(title: title, userName: try Self.text(members, "userName")),
                email: try Self.text(members, "email"))
            return AccountInfo(id: try Self.text(members, "uuid"), summary: summary)
        }
    }

    /// The id the server keeps for the account of `accessToken`: what the synced copies belong to.
    public func accountId(_ accessToken: String) -> AccountResult<String> {
        userData(accessToken) { try Self.text($0, "uuid") }
    }

    /// Gives the account of `accessToken` the name `name`.
    public func rename(_ accessToken: String, _ name: String) -> AccountResult<Void> {
        let found = accountId(accessToken)
        guard case .done(let uuid) = found else { return found.asVoid }
        return send(.editUserData, EditUserRequest(uuid: uuid, userTitle: name).toJson(), accessToken: accessToken) { _ in () }
    }

    private func userData<T: Sendable>(_ accessToken: String, read: (JsonObject) throws -> T) -> AccountResult<T> {
        send(.getUserData, nil, method: .get, accessToken: accessToken) { body in
            guard case .object(let members) = try Json.decode(body) else { throw ApiFormatException("not an object") }
            return try read(members)
        }
    }

    private static func text(_ members: JsonObject, _ key: String) throws -> String {
        guard case .string(let value) = members[key] else { throw ApiFormatException("\(key) is not a string") }
        return value
    }

    /// Ends the server session of `accessToken`.
    public func logOut(_ accessToken: String) -> AccountResult<Void> {
        send(.logout, .object(JsonObject()), accessToken: accessToken) { _ in () }
    }

    /// Removes the account of `accessToken` from the server; only that account can be removed.
    public func remove(_ accessToken: String) -> AccountResult<Void> {
        send(.removeUser, .object(JsonObject()), method: .delete, accessToken: accessToken) { _ in () }
    }

    /// One ask of the sync call, always for the account of `accessToken`.
    public func sync(_ accessToken: String, _ ask: SyncAsk) -> AccountResult<SyncAnswer> {
        send(.syncExchange, .object(SyncWire.ask(ask)), accessToken: accessToken) { try SyncWire.answer($0, log: ask.log) }
    }

    private func send<T: Sendable>(
        _ endpoint: ApiEndpoint,
        _ body: JsonValue?,
        method: ApiClient.Method = .post,
        accessToken: String? = nil,
        read: (String) throws -> T
    ) -> AccountResult<T> {
        switch api.call(method, endpoint, body: body, accessToken: accessToken) {
        case .ok(let answer):
            do {
                return .done(try read(answer))
            } catch is JsonException {
                return .unavailable(reason: "answer is not JSON")
            } catch {
                return .unavailable(reason: "answer has an unexpected shape")
            }
        case .refused(let status, let message): return .refused(status: status, message: message)
        case .noAnswer(let reason): return .unavailable(reason: reason)
        case .incompatible(let serverVersion): return .unavailable(reason: "server speaks \(serverVersion)")
        }
    }
}
