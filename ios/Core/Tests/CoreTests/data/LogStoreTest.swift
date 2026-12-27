#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import XCTest

    /// The device log on real sqlite: entries come back newest first, and only the newest are kept.
    final class LogStoreTest: XCTestCase {
        private func entry(_ n: Int, _ kind: LogKind = .event) -> LogEntry {
            LogEntry(id: "e\(n)", createdAt: Int64(n), kind: kind, tag: "training", message: "step \(n)")
        }

        func testEntriesReadBackNewestFirstWithTheirKind() throws {
            let db = try newAppDatabase("log-read")
            defer { db.close() }
            let log = Storage.Parts(db, clock: { 0 }).log
            try log.append(entry(1))
            try log.append(entry(2, .error))
            XCTAssertEqual([entry(2, .error), entry(1)], try log.newest())
        }

        func testOnlyTheNewestKeptEntriesStayWhenMoreAreAppended() throws {
            let db = try newAppDatabase("log-trim")
            defer { db.close() }
            let log = Storage.Parts(db, clock: { 0 }).log
            let total = LogStore.kept + 3
            for n in 1...total { try log.append(entry(n)) }
            let kept = try log.newest()
            XCTAssertEqual(LogStore.kept, kept.count)
            XCTAssertEqual(entry(total), kept.first)
            XCTAssertEqual(entry(4), kept.last)
            XCTAssertEqual([[String(LogStore.kept)]], try rows(db, "SELECT COUNT(*) AS n FROM app_log", columns: ["n"]))
        }

        func testClearDropsEveryEntry() throws {
            let db = try newAppDatabase("log-clear")
            defer { db.close() }
            let log = Storage.Parts(db, clock: { 0 }).log
            try log.append(entry(1))
            try log.append(entry(2, .error))
            try log.clear()
            XCTAssertEqual([], try log.newest())
        }

        func testAnUnknownKindIsRefusedByTheTable() throws {
            let db = try newAppDatabase("log-kind")
            defer { db.close() }
            XCTAssertThrowsError(try db.execute("INSERT INTO app_log VALUES ('x', 1, 'WARNING', 'tag', 'message')"))
        }
    }
#endif
