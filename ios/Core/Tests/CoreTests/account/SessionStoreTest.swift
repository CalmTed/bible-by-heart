#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// Stands in for the app's Keychain vault: seals by putting `key` in front, and opens only
    /// what the same key sealed.
    struct TestVault: SessionStore.Vault {
        var key = "vault-1"

        func seal(_ plain: String) throws -> String { "\(key):" + String(plain.reversed()) }

        func open(_ sealed: String) throws -> String {
            guard sealed.hasPrefix("\(key):") else { throw InvalidValue("sealed with another key") }
            return String(sealed.dropFirst(key.count + 1).reversed())
        }
    }

    /// A phone the old app never signed in on.
    struct NoOldSession: OldAppSession.Keychain {
        func read() -> OldAppSession.Tokens? { nil }
        func forget() {}
    }

    final class SessionStoreTest: XCTestCase {
        private let session = Session(accessToken: "access", refreshToken: "refresh", userName: "reader", email: "reader@example.com")

        func testASessionOpensOnTheServerThatIssuedIt() throws {
            for server in ApiHost.Server.allCases {
                XCTAssertEqual(session, try SessionStore.opened(.object(SessionStore.sealedJson(session, server)), server))
            }
        }

        func testASessionFromAnotherServerCountsAsSignedOut() throws {
            XCTAssertNil(try SessionStore.opened(.object(SessionStore.sealedJson(session, .production)), .staging))
        }

        func testASessionSealedWithoutAServerIsProductions() throws {
            XCTAssertEqual(session, try SessionStore.opened(.object(session.toJson()), .production))
            XCTAssertNil(try SessionStore.opened(.object(session.toJson()), .staging))
        }

        func testASavedSessionIsSealedLoadsBackAndIsGoneOnceCleared() throws {
            let db = try newAppDatabase("session-store")
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { 1 })
            let store = SessionStore(parts.device, vault: TestVault(), server: .staging)

            try store.save(session)

            XCTAssertEqual(session, try store.load())
            XCTAssertFalse(try parts.device.accountSession()?.contains("access") ?? true)
            try store.clear()
            XCTAssertNil(try store.load())
        }

        func testTheChoiceAboutSyncGoesWithTheSignInAndANewSignInIsAskedAgain() throws {
            let db = try newAppDatabase("session-store-sync")
            defer { db.close() }
            let device = Storage.Parts(db, clock: { 1 }).device
            let store = SessionStore(device, vault: TestVault(), server: .staging)
            try store.save(session)
            try device.setSyncChoice(.on)
            try device.setSyncedAt(42)

            try store.save(session)
            XCTAssertEqual(.on, try device.syncChoice())
            XCTAssertEqual(42, try device.syncedAt())

            try store.clear()
            XCTAssertNil(try device.syncChoice())
            XCTAssertNil(try device.syncedAt())

            try device.setSyncChoice(.notNow)
            try store.save(session)
            XCTAssertNil(try device.syncChoice())
        }

        func testASessionSealedWithAnotherKeyCountsAsSignedOut() throws {
            let db = try newAppDatabase("session-store-key")
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { 1 })
            try SessionStore(parts.device, vault: TestVault(key: "old"), server: .staging).save(session)

            XCTAssertNil(try SessionStore(parts.device, vault: TestVault(), server: .staging).load())
        }
    }
#endif
