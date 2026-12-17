/// The account calls as the screens make them. The call runs on `executor` and its answer reaches
/// `onResult` on the main thread. A sign-in keeps its session through `storage`, sealed by
/// `vault` for `server`, before it reports done, so done always means the session is on the phone.
public final class AccountFlows: Sendable {
    private let api: ApiClient
    private let executor: TaskExecutor
    private let storage: Storage
    private let vault: any SessionStore.Vault
    private let server: ApiHost.Server

    public init(api: ApiClient, executor: TaskExecutor, storage: Storage, vault: any SessionStore.Vault, server: ApiHost.Server) {
        self.api = api
        self.executor = executor
        self.storage = storage
        self.vault = vault
        self.server = server
    }

    public typealias Done = @Sendable (AccountResult<Void>) -> Void

    private func store(_ parts: Storage.Parts) -> SessionStore { SessionStore(parts.device, vault: vault, server: server) }

    /// Asks for a sign-in code to be sent to `email`, written in `language`.
    public func requestEmailCode(_ email: String, _ language: AppLanguage?, onResult: @escaping Done) {
        let api = api
        runCall({ AccountClient(api: api) { _ in }.requestEmailCode(email, language) }, onResult)
    }

    /// Signs in with the `code` sent to `email`, making the account, with mails in `language`, when there is none.
    public func logInWithEmailCode(_ email: String, _ code: String, _ language: AppLanguage?, onResult: @escaping Done) {
        signIn({ $0.logInWithEmailCode(email, code, language) }, onResult)
    }

    /// Signs in with what a provider made on this phone (`request`), making the account when there is none.
    public func logInWithProvider(_ request: OauthLoginRequest, onResult: @escaping Done) {
        signIn({ $0.logInWithProvider(request) }, onResult)
    }

    /// Trades the `code` Google's sheet gave `google` for its ID token through `http`, then signs
    /// in with the token, making the account, with mails in `language`, when there is none.
    public func logInWithGoogle(
        _ google: GoogleWebSignIn, code: String, _ language: AppLanguage?, http: @escaping HttpSend,
        onOutcome: @escaping @Sendable (ProviderOutcome) -> Void
    ) {
        executor.run({ () -> String? in
            guard let request = google.tokenRequest(code) else { return nil }
            return GoogleWebSignIn.idToken(http(request))
        }) { [self] result in
            guard case .success(let idToken?) = result else { return onOutcome(.noToken) }
            let request = OauthLoginRequest(provider: .google, idToken: idToken, appLanguage: language)
            signIn({ $0.logInWithProvider(request) }) { onOutcome(ProviderOutcome.of($0)) }
        }
    }

    /// Runs the sign-in `call` and keeps its session with the account's name and email.
    private func signIn(_ call: @escaping @Sendable (AccountClient) -> AccountResult<LoginResponse>, _ onResult: @escaping Done) {
        let api = api
        executor.run({ () -> (AccountResult<Void>, Session?) in
            let answered = Answered()
            let client = AccountClient(api: api) { answered.session = $0 }
            let outcome = call(client)
            guard outcome.isDone, var session = answered.session else { return (outcome.asVoid, nil) }
            // The name and email are kept with the tokens, so the settings can show them without a call.
            if case .done(let info) = client.userInfo(session.accessToken) {
                session.userName = info.userName
                session.email = info.email
            }
            return (.done(()), session)
        }) { [self] result in
            switch result {
            case .success((let outcome, let session)):
                guard outcome.isDone else { return onResult(outcome) }
                keep(session, onResult)
            case .failure: onResult(.unavailable(reason: "sign-in did not run"))
            }
        }
    }

    /// Ends the session on this phone and, when the server can be reached, on the server. The
    /// phone forgets the tokens either way.
    public func logOut(onResult: @escaping Done) {
        let api = api
        storage.run({ [self] in try store($0).load() }) { [self] loaded in
            guard case .success(let read) = loaded, let session = read else {
                // An unreadable session is forgotten too: the phone is signed out either way.
                storage.run({ [self] in try store($0).clear() }) { _ in onResult(.done(())) }
                return
            }
            executor.run({ AccountClient(api: api) { _ in }.logOut(session.accessToken) }) { [self] _ in
                storage.run({ [self] in try store($0).clear() }) { _ in onResult(.done(())) }
            }
        }
    }

    /// Removes the signed-in account from the server and signs the phone out. With `wipePhone`
    /// the phone's own data is replaced by an empty state as well, and that is not undone; then
    /// `afterWipe` runs on the empty state before `onResult` hears of it. A refreshed session is
    /// kept even when the removal is refused, so the next try does not need a sign-in.
    public func deleteAccount(
        wipePhone: Bool, afterWipe: @escaping @Sendable (Storage.Parts) throws -> Void = { _ in }, onResult: @escaping Done
    ) {
        let api = api
        storage.run({ [self] in try store($0).load() }) { [self] loaded in
            guard case .success(let session?) = loaded else { return onResult(.unavailable(reason: "not signed in")) }
            let renewed = Answered()
            executor.run({ () -> AccountResult<Void> in
                let client = AccountClient(api: api) { renewed.session = $0 }
                let first = client.remove(session.accessToken)
                guard case .refused(let status, _) = first, status == Self.unauthorized else { return first }
                switch client.refresh(session) {
                case .done(let fresh): return client.remove(fresh.accessToken)
                case let other: return other.asVoid
                }
            }) { [self] result in
                let outcome = (try? result.get()) ?? .unavailable(reason: "account call did not run")
                if outcome.isDone {
                    storage.run({ [self] in try store($0).clear() }) { [self] _ in finishDelete(wipePhone, afterWipe, onResult) }
                } else {
                    if let fresh = renewed.session {
                        storage.run({ [self] in try store($0).save(Self.withSummary(fresh, of: session)) }) { _ in }
                    }
                    onResult(outcome)
                }
            }
        }
    }

    /// Starts this phone again from nothing: signed in, the account is removed from the server
    /// first, as `deleteAccount` with the phone's data, and nothing changes when that is refused;
    /// signed out, only the phone's data goes. `afterWipe` runs on the empty state.
    public func resetAll(afterWipe: @escaping @Sendable (Storage.Parts) throws -> Void, onResult: @escaping Done) {
        storage.run({ [self] in try store($0).load() }) { [self] loaded in
            switch loaded {
            case .failure: onResult(.unavailable(reason: "session not read"))
            case .success(.some): deleteAccount(wipePhone: true, afterWipe: afterWipe, onResult: onResult)
            case .success(.none): finishDelete(true, afterWipe, onResult)
            }
        }
    }

    /// Reads the signed-in account's name and email from the server when the phone does not
    /// know them yet, as after the old app's session was moved, and keeps them with the tokens.
    /// An expired access token is renewed once. Nothing changes when the server does not answer;
    /// `onKnown` hears on the main thread whether the account's name or email changed.
    public func completeSummary(onKnown: @escaping @Sendable (Bool) -> Void = { _ in }) {
        let api = api
        storage.run({ [self] in try store($0).load() }) { [self] loaded in
            guard case .success(let session?) = loaded, session.email.isEmpty else { return onKnown(false) }
            let renewed = Answered()
            executor.run({ () -> Session? in
                let client = AccountClient(api: api) { renewed.session = $0 }
                var current = session
                var info = client.userInfo(current.accessToken)
                if case .refused(let status, _) = info, status == Self.unauthorized {
                    switch client.refresh(session) {
                    case .done(let fresh):
                        current = fresh
                        info = client.userInfo(fresh.accessToken)
                    case .refused(let refused, _) where refused == Self.unauthorized:
                        // The server takes these tokens no more: the phone is signed out.
                        return nil
                    default: break
                    }
                }
                if case .done(let summary) = info {
                    current.userName = summary.userName
                    current.email = summary.email
                    return current
                }
                return renewed.session
            }) { [self] result in
                guard case .success(let answer) = result else { return onKnown(false) }
                guard let known = answer else {
                    storage.run({ [self] in try store($0).clear() }) { _ in onKnown(false) }
                    return
                }
                storage.run({ [self] in try store($0).save(known) }) { saved in
                    if case .success = saved { onKnown(!known.email.isEmpty) } else { onKnown(false) }
                }
            }
        }
    }

    /// `fresh` tokens with the name and email `old` had.
    private static func withSummary(_ fresh: Session, of old: Session) -> Session {
        Session(accessToken: fresh.accessToken, refreshToken: fresh.refreshToken, userName: old.userName, email: old.email)
    }

    private func finishDelete(
        _ wipePhone: Bool, _ afterWipe: @escaping @Sendable (Storage.Parts) throws -> Void, _ onResult: @escaping Done
    ) {
        guard wipePhone else { return onResult(.done(())) }
        storage.wipe(Storage.settingsTag) { [storage] wiped in
            guard case .success = wiped else { return onResult(.unavailable(reason: "phone data not deleted")) }
            storage.run({ try afterWipe($0) }) { made in
                if case .success = made { onResult(.done(())) } else { onResult(.unavailable(reason: "first start not made")) }
            }
        }
    }

    private func runCall(_ call: @escaping @Sendable () -> AccountResult<Void>, _ onResult: @escaping Done) {
        executor.run(call) { result in
            switch result {
            case .success(let outcome): onResult(outcome)
            case .failure: onResult(.unavailable(reason: "account call did not run"))
            }
        }
    }

    private func keep(_ session: Session?, _ onResult: @escaping Done) {
        guard let session else { return onResult(.unavailable(reason: "no session came back")) }
        storage.run({ [self] in try store($0).save(session) }) { kept in
            if case .success = kept { onResult(.done(())) } else { onResult(.unavailable(reason: "session not kept")) }
        }
    }

    /// The status the API answers an expired or unknown access token with.
    private static let unauthorized = 401

    /// The session a client handed to its `saveSession`, read after the call on the same worker.
    private final class Answered: @unchecked Sendable {
        var session: Session?
    }
}
