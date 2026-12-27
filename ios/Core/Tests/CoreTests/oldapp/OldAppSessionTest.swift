#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    final class OldAppSessionTest: XCTestCase {
        /// The old app's Keychain items, and whether they were forgotten.
        private final class OldKeychain: OldAppSession.Keychain, @unchecked Sendable {
            var tokens: OldAppSession.Tokens?
            var forgotten = false

            init(_ tokens: OldAppSession.Tokens?) { self.tokens = tokens }

            func read() -> OldAppSession.Tokens? { tokens }

            func forget() {
                tokens = nil
                forgotten = true
            }
        }

        private let old = OldAppSession.Tokens(accessToken: "old-access", refreshToken: "old-refresh")

        private func store(_ name: String, _ server: ApiHost.Server) throws -> (SqlDatabase, SessionStore) {
            let db = try newAppDatabase(name)
            return (db, SessionStore(Storage.Parts(db, clock: { 1 }).device, vault: TestVault(), server: server))
        }

        func testTheOldAppsTokensMoveIntoAProductionBuildAndAreForgotten() throws {
            let (db, store) = try store("old-session-production", .production)
            defer { db.close() }
            let keychain = OldKeychain(old)

            XCTAssertTrue(try OldAppSession.move(from: keychain, into: store, server: .production))

            XCTAssertEqual(Session(accessToken: "old-access", refreshToken: "old-refresh"), try store.load())
            XCTAssertTrue(keychain.forgotten)
        }

        func testAStagingBuildLeavesTheOldAppsTokensWhereTheyAre() throws {
            let (db, store) = try store("old-session-staging", .staging)
            defer { db.close() }
            let keychain = OldKeychain(old)

            XCTAssertFalse(try OldAppSession.move(from: keychain, into: store, server: .staging))

            XCTAssertNil(try store.load())
            XCTAssertFalse(keychain.forgotten)
        }

        func testASessionThisAppKeepsIsNotReplaced() throws {
            let (db, store) = try store("old-session-kept", .production)
            defer { db.close() }
            let kept = Session(accessToken: "new-access", refreshToken: "new-refresh", userName: "Anna", email: "a@b.c")
            try store.save(kept)
            let keychain = OldKeychain(old)

            XCTAssertFalse(try OldAppSession.move(from: keychain, into: store, server: .production))

            XCTAssertEqual(kept, try store.load())
            XCTAssertFalse(keychain.forgotten)
        }

        func testNoTokensOrAnEmptyOneMoveNothing() throws {
            let (db, store) = try store("old-session-none", .production)
            defer { db.close() }

            XCTAssertFalse(try OldAppSession.move(from: OldKeychain(nil), into: store, server: .production))
            let half = OldKeychain(OldAppSession.Tokens(accessToken: "old-access", refreshToken: ""))
            XCTAssertFalse(try OldAppSession.move(from: half, into: store, server: .production))
            XCTAssertNil(try store.load())
        }
    }
#endif
