/// The account calls as the screens make them. The call runs on `executor` and its answer reaches
/// `onResult` on the main thread. A sign-in keeps its session through `storage`, sealed by
/// `vault` for `server`, before it reports done, so done always means the session is on the phone.
/// Every change of the session kept here is told through `news` before the call reports back, so
/// each place that shows the account shows it as it is.
public final class AccountFlows: Sendable {
    /// The reason of a call that needs a sign-in, made while nobody is signed in.
    public static let notSignedIn = "not signed in"

    private let api: ApiClient
    private let executor: TaskExecutor
    private let storage: Storage
    private let vault: any SessionStore.Vault
    private let server: ApiHost.Server
    private let news: AccountNews

    public init(
        api: ApiClient, executor: TaskExecutor, storage: Storage, vault: any SessionStore.Vault, server: ApiHost.Server, news: AccountNews
    ) {
        self.api = api
        self.executor = executor
        self.storage = storage
        self.vault = vault
        self.server = server
        self.news = news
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
        signIn({ $0.logInWithEmailCode(email, code, language) }, knownEmail: email, onResult)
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

    /// Runs the sign-in `call` and keeps its session with the account's name and email, or with
    /// `knownEmail` when they do not come.
    private func signIn(
        _ call: @escaping @Sendable (AccountClient) -> AccountResult<LoginResponse>, knownEmail: String = "", _ onResult: @escaping Done
    ) {
        let api = api
        executor.run({ () -> (AccountResult<Void>, Session?) in
            let answered = Answered()
            let client = AccountClient(api: api) { answered.session = $0 }
            let outcome = call(client)
            guard outcome.isDone, let session = answered.session else { return (outcome.asVoid, nil) }
            // The id, name and email are kept with the tokens, so the screens and the question before
            // the first sync know them without a call.
            var known = AccountInfo(id: "", summary: AccountSummary(userName: "", email: knownEmail))
            if case .done(let info) = client.userInfo(session.accessToken) { known = info }
            return (.done(()), session.with(known))
        }) { [self] result in
            switch result {
            case .success((let outcome, let session)):
                guard outcome.isDone else { return onResult(outcome) }
                guard let session else { return onResult(.unavailable(reason: "no session came back")) }
                change({ try $0.save(session) }) { onResult($0 ? .done(()) : .unavailable(reason: "session not kept")) }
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
                change({ try $0.clear() }) { _ in onResult(.done(())) }
                return
            }
            executor.run({ AccountClient(api: api) { _ in }.logOut(session.accessToken) }) { [self] _ in
                change({ try $0.clear() }) { _ in onResult(.done(())) }
            }
        }
    }

    /// Gives the signed-in account the name `name`, one `AccountName.clean` made; the old name
    /// stays when the server does not take it.
    public func rename(_ name: String, onResult: @escaping Done) {
        signedInCall({ $0.rename($1, name) }, onResult) { [self] session in
            let renamed = session.with(AccountSummary(userName: name, email: session.email))
            change({ try $0.replace(session, with: renamed) }) { _ in onResult(.done(())) }
        }
    }

    /// Removes the signed-in account from the server and signs the phone out. With `wipePhone`
    /// the phone's own data is replaced by an empty state as well, and that is not undone; then
    /// `afterWipe` runs on the empty state before `onResult` hears of it.
    public func deleteAccount(
        wipePhone: Bool, afterWipe: @escaping @Sendable (Storage.Parts) throws -> Void = { _ in }, onResult: @escaping Done
    ) {
        signedInCall({ $0.remove($1) }, onResult) { [self] _ in
            change({ try $0.clear() }) { [self] _ in finishDelete(wipePhone, afterWipe, onResult) }
        }
    }

    /// Makes `call` for the signed-in account, then hands its session to `onDone`. The answer of a
    /// call that does not end well goes to `onResult`; tokens renewed on the way are kept then too,
    /// so the next try does not need a sign-in.
    private func signedInCall(
        _ call: @escaping @Sendable (_ client: AccountClient, _ accessToken: String) -> AccountResult<Void>,
        _ onResult: @escaping Done, onDone: @escaping @Sendable (Session) -> Void
    ) {
        let api = api
        storage.run({ [self] in try store($0).load() }) { [self] loaded in
            guard case .success(let session?) = loaded else { return onResult(.unavailable(reason: AccountFlows.notSignedIn)) }
            let renewed = Answered()
            executor.run({ () -> AccountResult<Void> in
                let client = AccountClient(api: api) { renewed.session = $0 }
                return client.renewing(session) { call(client, $0) }
            }) { [self] result in
                let outcome = (try? result.get()) ?? .unavailable(reason: "account call did not run")
                let fresh = renewed.session
                let go: @Sendable () -> Void = { outcome.isDone ? onDone(fresh ?? session) : onResult(outcome) }
                guard let fresh else { return go() }
                change({ try $0.replace(session, with: fresh) }) { _ in go() }
            }
        }
    }

    /// The one way the session kept on this phone changes: stores `write`, tells `news`, then
    /// `then` whether it was stored.
    private func change(
        _ write: @escaping @Sendable (SessionStore) throws -> Void, then: @escaping @Sendable (_ stored: Bool) -> Void = { _ in }
    ) {
        storage.run({ [self] in try write(store($0)) }) { [news] result in
            guard case .success = result else { return then(false) }
            news.tell()
            then(true)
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

    /// Reads the signed-in account's id, name and email from the server when the phone does not
    /// know them yet, as after the old app's session was moved or a sign-in whose details did not
    /// come, and keeps them with the tokens. Nothing changes when the server does not answer;
    /// tokens it takes no more sign the phone out.
    public func completeSummary() {
        let api = api
        storage.run({ [self] in try store($0).load() }) { [self] loaded in
            guard case .success(let session?) = loaded, session.userName.isEmpty || session.email.isEmpty || session.accountId.isEmpty
            else { return }
            let renewed = Answered()
            executor.run({ () -> AccountResult<AccountInfo> in
                let client = AccountClient(api: api) { renewed.session = $0 }
                return client.renewing(session, client.userInfo)
            }) { [self] result in
                guard case .success(let outcome) = result else { return }
                let fresh = renewed.session
                switch outcome {
                case .done(let known): change({ try $0.replace(session, with: (fresh ?? session).with(known)) })
                case .refused(AccountClient.unauthorized, _) where fresh == nil: change({ try $0.replace(session, with: nil) })
                default: if let fresh { change({ try $0.replace(session, with: fresh) }) }
                }
            }
        }
    }

    /// One sync of the phone with the signed-in account (see `SyncRun`): done with whether any record
    /// was written on the phone. Tokens renewed on the way are kept, whatever the outcome. As the
    /// history's pages are written, `onHistoryLeft` hears on the worker how many of its changes are
    /// left; `onWritten` hears there of what the run wrote before its end (see `SyncRun`). It stops
    /// around the next call to the server once `goesOn`, asked on the worker, says no; what was sent then
    /// and not heard of comes back at the next sync.
    public func sync(
        goesOn: @escaping @Sendable () -> Bool = { true },
        onHistoryLeft: @escaping @Sendable (Int64) -> Void = { _ in },
        onWritten: @escaping @Sendable () -> Void = {},
        onResult: @escaping @Sendable (AccountResult<Bool>) -> Void
    ) {
        let api = api
        storage.run({ [self] in try store($0).load() }) { [self] loaded in
            guard case .success(let found) = loaded, let session = found else {
                return onResult(.unavailable(reason: AccountFlows.notSignedIn))
            }
            let renewed = Answered()
            let learned = LearnedId()
            executor.run({ [storage] () throws -> AccountResult<Bool> in
                let client = AccountClient(api: api) { renewed.session = $0 }
                switch client.renewing(session, client.accountId) {
                case .done(let account):
                    learned.id = account
                    // Nothing is sent while the phone holds another account's records: the question before the first sync asks whose they are.
                    if try storage.runHere({ try SyncOwner.other($0, account: account) }) != nil {
                        return .unavailable(reason: SyncOwner.otherAccount)
                    }
                    let token = (renewed.session ?? session).accessToken
                    return try SyncRun(
                        phone: SyncStoredPhone(storage: storage, account: account),
                        exchange: { ask in
                            let stopped = AccountResult<SyncAnswer>.unavailable(reason: "sync was turned off")
                            guard goesOn() else { return stopped }
                            let answer = client.sync(token, ask)
                            return goesOn() ? answer : stopped
                        },
                        onHistoryLeft: onHistoryLeft, onWritten: onWritten
                    ).run()
                case .refused(let status, let message): return .refused(status: status, message: message)
                case .unavailable(let reason): return .unavailable(reason: reason)
                }
            }) { [self] result in
                let outcome: AccountResult<Bool>
                switch result {
                case .success(let ended): outcome = ended
                case .failure(let error):
                    storage.logError(Storage.syncTag, error)
                    // The type alone: a failure's text can hold a passage's text.
                    outcome = .unavailable(reason: String(describing: type(of: error)))
                }
                var fresh = renewed.session
                // The id is kept too, so the question before the first sync can tell whose records the phone holds.
                if let id = learned.id, id != session.accountId {
                    var known = fresh ?? session
                    known.accountId = id
                    fresh = known
                }
                if let fresh {
                    change({ try $0.replace(session, with: fresh) }) { _ in onResult(outcome) }
                } else {
                    onResult(outcome)
                }
            }
        }
    }

    /// The account's id a sync learned, handed from its worker to the main thread.
    private final class LearnedId: @unchecked Sendable {
        var id: String?
    }

    private func finishDelete(
        _ wipePhone: Bool, _ afterWipe: @escaping @Sendable (Storage.Parts) throws -> Void, _ onResult: @escaping Done
    ) {
        guard wipePhone else {
            // What stays was synced with an account that is no more: it is the phone's own again.
            storage.runFor(Storage.syncTag, { try $0.sync.forget() }) { _ in onResult(.done(())) }
            return
        }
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

    /// The session a client handed to its `saveSession`, read after the call on the same worker.
    private final class Answered: @unchecked Sendable {
        var session: Session?
    }
}
