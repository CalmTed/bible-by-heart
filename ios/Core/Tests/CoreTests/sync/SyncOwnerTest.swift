#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import Foundation
    import XCTest

    /// A phone that holds records synced with another account: counted, then joined to this one or taken off.
    final class SyncOwnerTest: XCTestCase {
        private static let start: Int64 = 1_800_000_000_000

        private let server = FakeSyncServer(pageSize: 50)

        private func phone(_ file: URL) -> Storage {
            Storage(file: file, executor: inlineExecutor, clock: { Self.start }, open: openSqlite)
        }

        @discardableResult
        private func sync(_ storage: Storage, _ account: String) throws -> AccountResult<Bool> {
            let server = server
            return try SyncRun(
                phone: SyncStoredPhone(storage: storage, account: account), exchange: { .done(server.exchange($0)) }, clock: { Self.start }
            ).run()
        }

        private func passage(_ id: String) throws -> Passage {
            try Passage(
                id: id, updatedAt: Self.start, createdAt: Self.start, translationId: "kjv",
                address: try Address(book: 43, startChapter: 3, startVerse: 16 + (id == "p1" ? 0 : 1)), text: "For God so loved the world"
            )
        }

        private func test(_ id: String, _ passageId: String) -> HistoryEntry {
            HistoryEntry(
                id: id, createdAt: Self.start, sessionId: "s-\(id)", passageId: passageId, level: .l10,
                tries: [TestTry(startedAt: Self.start - 1000, finishedAt: Self.start)], question: TestQuestion(), errorCount: 0
            )
        }

        /// A phone whose passage, tag and test were synced with "anna", and that changed two things and settings after.
        private func annasPhone(_ file: URL) throws -> Storage {
            let storage = phone(file)
            let (p1, p2, h1, h2) = (try passage("p1"), try passage("p2"), test("h1", "p1"), test("h2", "p2"))
            try read(storage) { parts in
                try parts.tags.save(Tag(id: "t1", updatedAt: Self.start, name: "Church"))
                try parts.passages.save(p1)
                try parts.history.append(h1)
            }
            XCTAssertEqual(try sync(storage, "anna"), .done(false))
            try read(storage) { parts in
                try parts.passages.save(p2)
                try parts.history.append(h2)
                _ = try SettingsPage.change(parts) {
                    var s = $0
                    s.swipeTagId = "t1"
                    s.haptics = false
                    return s
                }
            }
            return storage
        }

        func testAnotherAccountsRecordsAreCountedByTheChangesThatNeverReachedItAndSettingsAreNotAmongThem() throws {
            let storage = try annasPhone(try newDatabaseFile("sync-owner-count"))
            XCTAssertEqual(OtherAccount(unsynced: 2), try read(storage) { try SyncOwner.other($0, account: "olya") })
            XCTAssertNil(try read(storage) { try SyncOwner.other($0, account: "anna") })
        }

        func testAPhoneThatNeverSyncedHoldsNoOtherAccountsRecords() throws {
            let storage = phone(try newDatabaseFile("sync-owner-never"))
            let p1 = try passage("p1")
            try read(storage) { try $0.passages.save(p1) }
            XCTAssertNil(try read(storage) { try SyncOwner.other($0, account: "olya") })
        }

        func testAPhoneLeftWithOnlyWhatEveryPhoneMakesIsNotAskedAboutAndATagOfAPersonsIs() throws {
            let storage = phone(try newDatabaseFile("sync-owner-empty"))
            try read(storage) { _ = try SelectedTag.ensure($0, name: "Selected", now: Self.start) }
            XCTAssertEqual(try sync(storage, "anna"), .done(false))
            try read(storage) { parts in
                XCTAssertNil(try SyncOwner.other(parts, account: "olya"))
                try parts.tags.save(Tag(id: "t1", updatedAt: Self.start, name: "Church"))
                XCTAssertEqual(OtherAccount(unsynced: 1), try SyncOwner.other(parts, account: "olya"))
            }
        }

        func testAHistoryRemovedFromThePhoneComesBackFromTheAccountWithTheNextSync() throws {
            let storage = phone(try newDatabaseFile("sync-owner-history"))
            let (p1, h1) = (try passage("p1"), test("h1", "p1"))
            try read(storage) { parts in
                try parts.passages.save(p1)
                try parts.history.append(h1)
            }
            XCTAssertEqual(try sync(storage, "anna"), .done(false))
            XCTAssertEqual(SyncQuestion(), try read(storage) { try SyncOwner.question($0, account: "anna") })

            guard case .success = answer({ storage.removeHistory(onResult: $0) }) else { return XCTFail("not removed") }
            XCTAssertTrue(try read(storage) { try $0.history.ids() }.isEmpty)
            XCTAssertEqual(SyncQuestion(historyReturns: true), try read(storage) { try SyncOwner.question($0, account: "anna") })

            XCTAssertEqual(try sync(storage, "anna"), .done(true))
            XCTAssertEqual(["h1"], try read(storage) { try $0.history.ids() })
        }

        func testTheSamePersonsRecordsJoinTheAccountSignedInAndAreNotAskedAgain() throws {
            let storage = try annasPhone(try newDatabaseFile("sync-owner-add"))
            try read(storage) { try $0.sync.forget() }
            XCTAssertNil(try read(storage) { try SyncOwner.other($0, account: "olya") })

            let olyas = FakeSyncServer(pageSize: 50)
            func syncOlya(_ storage: Storage) throws -> AccountResult<Bool> {
                try SyncRun(
                    phone: SyncStoredPhone(storage: storage, account: "olya"), exchange: { .done(olyas.exchange($0)) },
                    clock: { Self.start }
                ).run()
            }
            XCTAssertEqual(try syncOlya(storage), .done(false))
            let fresh = phone(try newDatabaseFile("sync-owner-add-second"))
            XCTAssertEqual(try syncOlya(fresh), .done(true))
            XCTAssertEqual(["p1", "p2"], Set(try read(fresh) { try $0.passages.all().map(\.id) }))
            XCTAssertEqual(["h1", "h2"], Set(try read(fresh) { try $0.history.ids() }))
        }

        func testSomeoneElsesRecordsAndSettingsLeaveThePhoneAfterASilentCopyAndThePhonesOwnSettingsStay() throws {
            let file = try newDatabaseFile("sync-owner-remove")
            let storage = try annasPhone(file)
            guard case .success = answer({ storage.removeOtherAccount(onResult: $0) }) else { return XCTFail("not removed") }

            try read(storage) { parts in
                XCTAssertTrue(try parts.passages.allWithDeleted().isEmpty)
                XCTAssertTrue(try parts.tags.allWithDeleted().isEmpty)
                XCTAssertTrue(try parts.history.ids().isEmpty)
                XCTAssertTrue(try parts.sync.accounts().isEmpty)
                XCTAssertNil(try parts.settings.read().swipeTagId)
                XCTAssertFalse(try parts.settings.read().haptics)
                XCTAssertNil(try parts.device.selectedTagMadeAt())
            }
            let copy = phone(Storage.otherAccountFile(file))
            XCTAssertEqual(["p1", "p2"], Set(try read(copy) { try $0.passages.all().map(\.id) }))

            // The copy goes with a reset that went through.
            _ = answer { storage.wipe("test", onResult: $0) }
            XCTAssertFalse(FileManager.default.fileExists(atPath: Storage.otherAccountFile(file).path))
        }
    }
#endif
