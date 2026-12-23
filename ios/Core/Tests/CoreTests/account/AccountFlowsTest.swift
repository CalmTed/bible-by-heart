#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// The account calls as the screens make them, on real sqlite and a fake server.
    final class AccountFlowsTest: XCTestCase {
        private let server = FakeServer()
        private let signedIn = Session(accessToken: "access-1", refreshToken: "refresh-1", userName: "Anna", email: "a@b.c", accountId: "u")

        private func storage(_ name: String) throws -> Storage {
            Storage(file: try newDatabaseFile(name), executor: inlineExecutor, clock: { 1 }, open: openSqlite)
        }

        private let news = AccountNews()

        private func flows(_ storage: Storage) -> AccountFlows {
            AccountFlows(
                api: testClient(server), executor: inlineExecutor, storage: storage, vault: TestVault(), server: .staging, news: news)
        }

        /// The account kept in `storage`, as a screen that follows the news reads it at each piece of news.
        private func shown(_ storage: Storage) -> (told: ResultBox<[AccountSummary?]>, following: AccountNews.Following) {
            let told = ResultBox<[AccountSummary?]>()
            told.result = .success([])
            let following = news.follow {
                storage.run({ try SessionStore($0.device, vault: TestVault(), server: .staging).load()?.summary }) { loaded in
                    told.result = .success(((try? told.get()) ?? []) + [(try? loaded.get()) ?? nil])
                }
            }
            return (told, following)
        }

        private func session(_ storage: Storage) throws -> Session? {
            try read(storage) { try SessionStore($0.device, vault: TestVault(), server: .staging).load() }
        }

        private func keep(_ session: Session, in storage: Storage) throws {
            try read(storage) { try SessionStore($0.device, vault: TestVault(), server: .staging).save(session) }
        }

        private func outcome(_ start: (@escaping AccountFlows.Done) -> Void) -> AccountResult<Void>? {
            let box = ResultBox<AccountResult<Void>>()
            start { box.result = .success($0) }
            return try? box.get()
        }

        override func setUp() {
            server.speaks()
        }

        func testASignInWithACodeKeepsTheTokensWithTheAccountsNameAndEmail() throws {
            let storage = try storage("flows-sign-in")
            server[.emailCodeLogin] = ServerAnswer(200, "{\"token\":\"access-1\",\"refreshToken\":\"refresh-1\"}")
            server[.getUserData] = ServerAnswer(200, "{\"uuid\":\"u\",\"userName\":\"Anna\",\"email\":\"a@b.c\"}")

            let done = outcome { flows(storage).logInWithEmailCode("a@b.c", "123456", .english, onResult: $0) }

            XCTAssertEqual(true, done?.isDone)
            XCTAssertEqual(signedIn, try session(storage))
        }

        func testAProviderSignInKeepsTheTokensWithTheAccountsNameAndEmail() throws {
            let storage = try storage("flows-provider")
            server[.oauthLogin] = ServerAnswer(200, "{\"token\":\"access-1\",\"refreshToken\":\"refresh-1\"}")
            server[.getUserData] = ServerAnswer(200, "{\"uuid\":\"u\",\"userName\":\"Anna\",\"email\":\"a@b.c\"}")

            let request = OauthLoginRequest(provider: .google, idToken: "id-1")
            let done = outcome { flows(storage).logInWithProvider(request, onResult: $0) }

            XCTAssertEqual(true, done?.isDone)
            XCTAssertEqual(signedIn, try session(storage))
        }

        func testARefusedProviderSignInKeepsNoSession() throws {
            let storage = try storage("flows-provider-refused")
            server[.oauthLogin] = ServerAnswer(401, "Unable to login")

            let request = OauthLoginRequest(provider: .apple, idToken: "id-1", nonce: "n", authorizationCode: "c")
            let done = outcome { flows(storage).logInWithProvider(request, onResult: $0) }

            XCTAssertEqual(.refused, done.map(ProviderOutcome.of))
            XCTAssertNil(try session(storage))
        }

        func testGooglesCodeIsTradedForItsTokenWhichSignsIn() throws {
            let storage = try storage("flows-google")
            server[.oauthLogin] = ServerAnswer(200, "{\"token\":\"access-1\",\"refreshToken\":\"refresh-1\"}")
            server[.getUserData] = ServerAnswer(200, "{\"uuid\":\"u\",\"userName\":\"Anna\",\"email\":\"a@b.c\"}")
            let google = GoogleWebSignIn(clientId: "1-a.apps.googleusercontent.com", verifier: "v", state: "s")
            let asked = ResultBox<HttpRequest>()
            let http: HttpSend = { request in
                asked.result = .success(request)
                return .answered(status: 200, body: Data("{\"id_token\":\"google-token\"}".utf8))
            }

            let box = ResultBox<ProviderOutcome>()
            flows(storage).logInWithGoogle(google, code: "4/c", .english, http: http) { box.result = .success($0) }

            XCTAssertEqual(.signedIn, try box.get())
            XCTAssertEqual("oauth2.googleapis.com", try asked.get().url.host)
            let sent = server.sent.last { $0.url.path == "/" + ApiEndpoint.oauthLogin.path }
            XCTAssertEqual(
                "{\"provider\":\"google\",\"idToken\":\"google-token\",\"appLanguage\":\"en\"}",
                sent?.body.map { String(decoding: $0, as: UTF8.self) })
            XCTAssertEqual(signedIn, try session(storage))
        }

        func testAGoogleCodeThatGivesNoTokenNeverReachesTheServer() throws {
            let storage = try storage("flows-google-no-token")
            let google = GoogleWebSignIn(clientId: "1-a.apps.googleusercontent.com", verifier: "v", state: "s")
            let http: HttpSend = { _ in .answered(status: 400, body: Data("{\"error\":\"invalid_grant\"}".utf8)) }

            let box = ResultBox<ProviderOutcome>()
            flows(storage).logInWithGoogle(google, code: "4/c", nil, http: http) { box.result = .success($0) }

            XCTAssertEqual(.noToken, try box.get())
            XCTAssertEqual(0, server.calls(.oauthLogin))
            XCTAssertNil(try session(storage))
        }

        func testAWrongCodeKeepsNoSession() throws {
            let storage = try storage("flows-wrong-code")
            server[.emailCodeLogin] = ServerAnswer(401, "Wrong or expired code")

            let done = outcome { flows(storage).logInWithEmailCode("a@b.c", "000000", nil, onResult: $0) }

            guard case .refused(401, _)? = done else { return XCTFail("not refused: \(String(describing: done))") }
            XCTAssertNil(try session(storage))
        }

        func testLoggingOutForgetsTheTokensAlsoWhenTheServerDoesNotAnswer() throws {
            let storage = try storage("flows-log-out")
            try keep(signedIn, in: storage)
            server[.logout] = ServerAnswer(200, failure: "offline")

            XCTAssertEqual(true, outcome { flows(storage).logOut(onResult: $0) }?.isDone)
            XCTAssertNil(try session(storage))
        }

        func testARefusedDeletionKeepsTheRenewedTokensWithTheAccountsName() throws {
            let storage = try storage("flows-delete-refused")
            try keep(signedIn, in: storage)
            server[.removeUser] = ServerAnswer(401, "Expired")
            server[.refreshToken] = ServerAnswer(200, "{\"newAccessToken\":\"access-2\",\"refreshToken\":\"refresh-2\"}")

            let done = outcome { flows(storage).deleteAccount(wipePhone: false, onResult: $0) }

            XCTAssertEqual(false, done?.isDone)
            XCTAssertEqual(
                Session(accessToken: "access-2", refreshToken: "refresh-2", userName: "Anna", email: "a@b.c"), try session(storage))
        }

        func testResetAllWhileSignedInDeletesTheAccountFirstAndRemovesNothingWhenRefused() throws {
            let storage = try storage("flows-reset-refused")
            try keep(signedIn, in: storage)
            try read(storage) { try $0.settings.save(Settings(developerMode: true)) }
            server[.removeUser] = ServerAnswer(500, "Down")

            let done = outcome { flows(storage).resetAll(afterWipe: { _ in }, onResult: $0) }

            XCTAssertEqual(false, done?.isDone)
            XCTAssertEqual(1, server.calls(.removeUser))
            XCTAssertTrue(try read(storage) { try $0.settings.read().developerMode })
            XCTAssertEqual(signedIn, try session(storage))
        }

        func testResetAllWhileSignedInDeletesTheAccountAndThePhonesData() throws {
            let storage = try storage("flows-reset")
            try keep(signedIn, in: storage)
            try read(storage) { try $0.settings.save(Settings(developerMode: true)) }
            server[.removeUser] = ServerAnswer(200, "User was removed if existed")

            let done = outcome { flows(storage).resetAll(afterWipe: { _ in }, onResult: $0) }

            XCTAssertEqual(true, done?.isDone)
            XCTAssertEqual(
                "Bearer access-1", server.sent.last { $0.url.path == "/" + ApiEndpoint.removeUser.path }?.headers["Authorization"])
            XCTAssertFalse(try read(storage) { try $0.settings.read().developerMode })
            XCTAssertNil(try session(storage))
        }

        func testResetAllSignedOutAsksNoServer() throws {
            let storage = try storage("flows-reset-signed-out")

            XCTAssertEqual(true, outcome { flows(storage).resetAll(afterWipe: { _ in }, onResult: $0) }?.isDone)
            XCTAssertEqual(0, server.calls(.removeUser))
        }

        func testAMovedSessionLearnsItsNameAndEmailRenewingAnExpiredToken() throws {
            let storage = try storage("flows-complete")
            try keep(Session(accessToken: "access-1", refreshToken: "refresh-1"), in: storage)
            server[.getUserData] = ServerAnswer(401, "Expired")
            server[.refreshToken] = ServerAnswer(200, "{\"newAccessToken\":\"access-2\",\"refreshToken\":\"refresh-2\"}")

            flows(storage).completeSummary()

            XCTAssertEqual(Session(accessToken: "access-2", refreshToken: "refresh-2"), try session(storage))

            server[.getUserData] = ServerAnswer(200, "{\"uuid\":\"u\",\"userName\":\"Anna\",\"email\":\"a@b.c\"}")
            flows(storage).completeSummary()

            XCTAssertEqual(
                Session(accessToken: "access-2", refreshToken: "refresh-2", userName: "Anna", email: "a@b.c", accountId: "u"),
                try session(storage))
        }

        func testEveryChangeOfTheAccountIsToldBeforeItsCallEnds() throws {
            let storage = try storage("flows-told")
            let (told, following) = shown(storage)
            server[.emailCodeLogin] = ServerAnswer(200, "{\"token\":\"access-1\",\"refreshToken\":\"refresh-1\"}")
            server[.getUserData] = ServerAnswer(200, "{\"uuid\":\"u\",\"userName\":\"anna\",\"userTitle\":\"Anna\",\"email\":\"a@b.c\"}")
            server[.editUserData] = ServerAnswer(200, "User data updated")
            server[.logout] = ServerAnswer(200, failure: "offline")
            let flows = flows(storage)

            let toldFirst = ResultBox<Bool>()
            flows.logInWithEmailCode("a@b.c", "123456", nil) { _ in toldFirst.result = .success((try? told.get().count) == 1) }
            XCTAssertTrue(try toldFirst.get())
            XCTAssertEqual(true, outcome { flows.rename("Anna Maria", onResult: $0) }?.isDone)
            XCTAssertEqual(true, outcome { flows.logOut(onResult: $0) }?.isDone)

            let named = { AccountSummary(userName: $0, email: "a@b.c") }
            XCTAssertEqual([named("Anna"), named("Anna Maria"), nil], try told.get())
            withExtendedLifetime(following) {}
        }

        func testASignInWhoseDetailsDoNotComeKeepsTheEmailAndLearnsTheNameLater() throws {
            let storage = try storage("flows-details-later")
            server[.emailCodeLogin] = ServerAnswer(200, "{\"token\":\"access-1\",\"refreshToken\":\"refresh-1\"}")
            server[.getUserData] = ServerAnswer(500, "Down")

            XCTAssertEqual(true, outcome { flows(storage).logInWithEmailCode("a@b.c", "123456", nil, onResult: $0) }?.isDone)
            XCTAssertEqual(AccountSummary(userName: "", email: "a@b.c"), try session(storage)?.summary)

            server[.getUserData] = ServerAnswer(200, "{\"uuid\":\"u\",\"userName\":\"Anna\",\"email\":\"a@b.c\"}")
            flows(storage).completeSummary()
            XCTAssertEqual(signedIn, try session(storage))
        }

        func testANameChangedWithoutANetworkOrRefusedLeavesTheOldOne() throws {
            let storage = try storage("flows-rename-refused")
            try keep(signedIn, in: storage)
            server[.getUserData] = ServerAnswer(200, failure: "offline")
            XCTAssertEqual(false, outcome { flows(storage).rename("Anna Maria", onResult: $0) }?.isDone)

            server[.getUserData] = ServerAnswer(200, "{\"uuid\":\"u\",\"userName\":\"Anna\",\"email\":\"a@b.c\"}")
            server[.editUserData] = ServerAnswer(400, "[]")
            XCTAssertEqual(false, outcome { flows(storage).rename("Anna Maria", onResult: $0) }?.isDone)
            XCTAssertEqual(signedIn, try session(storage))
        }

        func testASyncSendsNothingWhileThePhoneHoldsAnotherAccountsRecordsAndKeepsTheIdItLearned() throws {
            let storage = try storage("flows-sync-other")
            var unknown = signedIn
            unknown.accountId = ""
            try keep(unknown, in: storage)
            try read(storage) {
                try $0.tags.save(Tag(id: "t1", updatedAt: 1, name: "Church"))
                try $0.sync.write(account: "other", before: SyncCopies(log: .records), after: SyncCopies(log: .records, after: 4))
            }
            server[.getUserData] = ServerAnswer(200, "{\"uuid\":\"u\",\"userName\":\"Anna\",\"email\":\"a@b.c\"}")

            let ended = ResultBox<AccountResult<Bool>>()
            flows(storage).sync { ended.result = .success($0) }

            XCTAssertEqual(.unavailable(reason: SyncOwner.otherAccount), try ended.get())
            XCTAssertNil(server.sent.first { $0.url.absoluteString.contains("sync") })
            XCTAssertEqual("u", try session(storage)?.accountId)
        }

        func testWhatStaysOnThePhoneAfterItsAccountWasDeletedIsNoOtherAccounts() throws {
            let storage = try storage("flows-delete-keep")
            try keep(signedIn, in: storage)
            server[.removeUser] = ServerAnswer(200, "User was removed if existed")
            try read(storage) {
                try $0.tags.save(Tag(id: "t1", updatedAt: 1, name: "Church"))
                try $0.sync.write(account: "u", before: SyncCopies(log: .records), after: SyncCopies(log: .records, after: 4))
            }

            XCTAssertEqual(true, outcome { flows(storage).deleteAccount(wipePhone: false, onResult: $0) }?.isDone)

            XCTAssertNil(try read(storage) { try SyncOwner.other($0, account: "new") })
            XCTAssertEqual(["t1"], try read(storage) { try $0.tags.all().map(\.id) })
        }

        func testALateAnswerDoesNotUndoASignOutOrANewerSignIn() throws {
            let storage = try storage("flows-late")
            let newer = Session(accessToken: "access-9", refreshToken: "refresh-9", userName: "Olya")
            let late = signedIn
            try read(storage) { parts in
                let store = SessionStore(parts.device, vault: TestVault(), server: .staging)
                try store.save(late)
                try store.clear()
                try store.replace(late, with: late)
            }
            XCTAssertNil(try session(storage))
            try read(storage) { parts in
                let store = SessionStore(parts.device, vault: TestVault(), server: .staging)
                try store.save(newer)
                try store.replace(late, with: nil)
            }
            XCTAssertEqual(newer, try session(storage))
        }

        func testASessionTheServerNoLongerTakesIsSignedOut() throws {
            let storage = try storage("flows-complete-dead")
            try keep(Session(accessToken: "access-1", refreshToken: "refresh-1"), in: storage)
            server[.getUserData] = ServerAnswer(401, "Expired")
            server[.refreshToken] = ServerAnswer(401, "Expired")

            flows(storage).completeSummary()

            XCTAssertNil(try session(storage))
        }

        func testAKnownAccountIsNotAskedAgain() throws {
            let storage = try storage("flows-complete-known")
            try keep(signedIn, in: storage)

            flows(storage).completeSummary()

            XCTAssertEqual(0, server.calls(.getUserData))
        }
    }
#endif
