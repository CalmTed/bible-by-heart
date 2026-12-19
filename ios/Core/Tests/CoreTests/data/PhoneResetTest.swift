#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// Removing the passages, the history or everything from the phone, on real sqlite.
    final class PhoneResetTest: XCTestCase {
        private static let at: Int64 = 1_700_000_000_000

        private func passage(_ id: String) throws -> Passage {
            try Passage(
                id: id, updatedAt: 1, createdAt: 1, translationId: "ukr-turk",
                address: try Address(book: 42, startChapter: 3, startVerse: 16), text: "Бо так полюбив Бог світ"
            )
        }

        private func test(_ id: String, _ passageId: String) -> HistoryEntry {
            HistoryEntry(
                id: id, createdAt: Self.at, sessionId: "s-\(id)", passageId: passageId, level: .l10,
                tries: [TestTry(startedAt: Self.at - 1_000, finishedAt: Self.at)], question: TestQuestion(), errorCount: 0
            )
        }

        private func isSuccess(_ result: Result<Void, any Error>?) -> Bool {
            if case .success = result { return true }
            return false
        }

        /// A storage holding two passages, a test of each, and developer mode on.
        private func filled(_ name: String) throws -> (URL, Storage) {
            let file = try newDatabaseFile(name)
            let storage = Storage(file: file, executor: inlineExecutor, clock: { Self.at }, open: openSqlite)
            let passages = [try passage("p1"), try passage("p2")]
            let tests = [test("t1", "p1"), test("t2", "p2")]
            try read(storage) { parts in
                for passage in passages { try parts.passages.save(passage) }
                for test in tests { try parts.history.append(test) }
                try parts.settings.save(Settings(developerMode: true))
            }
            return (file, storage)
        }

        func testRemovingPassagesDeletesEveryOneAndKeepsTheirHistory() throws {
            let (_, storage) = try filled("reset-passages")

            XCTAssertTrue(isSuccess(answer { storage.removePassages(onResult: $0) }))

            XCTAssertEqual([], try read(storage) { try $0.passages.all() })
            XCTAssertEqual(["p1", "p2"], try read(storage) { try $0.passages.allWithDeleted().map(\.id) })
            XCTAssertEqual(["t1", "t2"], try read(storage) { try $0.history.all().map(\.id) })
        }

        func testRemovingHistoryEmptiesItAndWhatIsCountedFromItAndKeepsTheRest() throws {
            let (file, storage) = try filled("reset-history")
            XCTAssertFalse(try read(storage) { try $0.history.lastTrained(.current) }.isEmpty)

            XCTAssertTrue(isSuccess(answer { storage.removeHistory(onResult: $0) }))

            XCTAssertEqual([], try read(storage) { try $0.history.all() })
            XCTAssertEqual([:], try read(storage) { try $0.history.lastTrained(.current) })
            XCTAssertEqual(["p1", "p2"], try read(storage) { try $0.passages.all().map(\.id) })
            XCTAssertTrue(try read(storage) { try $0.settings.read().developerMode })
            let db = try SqliteDatabase(file)
            defer { db.close() }
            for table in ["history_days", "history_day_sessions", "history_latest"] {
                XCTAssertEqual([["0"]], try rows(db, "SELECT count(*) AS n FROM \(table)", columns: ["n"]), table)
            }
            // The history is guarded again: a test kept after the removal cannot be deleted.
            let later = test("t3", "p1")
            try read(storage) { try $0.history.append(later) }
            XCTAssertThrowsError(try db.execute("DELETE FROM history"))
        }

        func testWipingLeavesANewStateThatKeepsOnlyWhenTheOldAppWasMoved() throws {
            let (_, storage) = try filled("reset-all")
            try read(storage) { try $0.device.setOldAppMovedAt(Self.at - 5) }

            XCTAssertTrue(isSuccess(answer { storage.wipe(Storage.settingsTag, onResult: $0) }))

            XCTAssertEqual([], try read(storage) { try $0.passages.allWithDeleted() })
            XCTAssertEqual([], try read(storage) { try $0.history.all() })
            XCTAssertFalse(try read(storage) { try $0.settings.read().developerMode })
            XCTAssertEqual(Self.at - 5, try read(storage) { try $0.device.oldAppMovedAt() })
        }

        func testResetAllLeavesWhatAFirstStartMakesWithSelectedAsTheSwipeTag() throws {
            let (_, storage) = try filled("reset-all-start")
            let data = AppData(
                interfaceLanguage: .ukrainian, selectedTagName: "Обрані", appVersion: "1", systemVersion: "1",
                storage: storage, executor: inlineExecutor, api: testClient(FakeServer()),
                caches: FileManager.default.temporaryDirectory, oldFolders: [], server: .staging, vault: TestVault(),
                oldSession: NoOldSession()
            )
            let box = ResultBox<Bool>()

            data.resetPhone(.all) { box.result = .success($0) }

            XCTAssertTrue(try box.get())
            let tags = try read(storage) { try $0.tags.all() }
            XCTAssertEqual(["Обрані"], tags.map(\.name))
            XCTAssertEqual(tags.first?.id, try read(storage) { try $0.settings.read().swipeTagId })
            XCTAssertEqual([], try read(storage) { try $0.passages.allWithDeleted() })
        }

        func testWipingAPhoneThatNeverMovedTheOldAppKeepsNothing() throws {
            let (_, storage) = try filled("reset-all-unmoved")

            XCTAssertTrue(isSuccess(answer { storage.wipe(Storage.settingsTag, onResult: $0) }))

            XCTAssertNil(try read(storage) { try $0.device.oldAppMovedAt() })
        }
    }
#endif
