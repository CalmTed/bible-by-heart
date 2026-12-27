import Core
import XCTest

final class OldTestIdsTest: XCTestCase {
    private func test(_ at: Int64, _ level: TestLevel) -> HistoryEntry {
        HistoryEntry(
            id: "", createdAt: at, sessionId: "s", passageId: "p", level: level,
            tries: [TestTry(startedAt: at - 1, finishedAt: at)], question: TestQuestion(), errorCount: 0
        )
    }

    /// The same list as the database's migration is given in its test, with the same ids.
    func testAnIdIsWhenTheTestFinishedAndItsLevelCountedOnWhenTheyRepeat() throws {
        let first = try XCTUnwrap(TestLevel.allCases.first { $0.code == 10 })
        let other = try XCTUnwrap(TestLevel.allCases.first { $0.code == 20 })
        let ids = OldTestIds.of([test(1, first), test(5, first), test(5, first), test(5, other), test(5, first)]).map(\.id)
        XCTAssertEqual(["old-1-10", "old-5-10", "old-5-10-1", "old-5-20", "old-5-10-2"], ids)
    }
}

#if canImport(SQLite3) || canImport(WinSQLite3)
    import Foundation

    /// The database's own migration gives tests moved before the same ids, on real sqlite.
    final class OldTestIdsMigrationTest: XCTestCase {
        func testAtTheFifteenthVersionMovedTestsTakeTheIdsTheirContentsMakeAndSyncComesInEmpty() throws {
            let file = try newDatabaseFile("old-test-ids-v14")
            let older = try Database.open(file, schema: try XCTUnwrap(AppSchema.schema.upTo(14)))
            for (id, at, level) in [("h1", 1, 10), ("r1", 5, 10), ("r2", 5, 10), ("r3", 5, 20), ("r4", 5, 10), ("r5", 50, 10)] {
                try older.execute(
                    "INSERT INTO history VALUES ('\(id)', \(at), 's1', 'p1', \(level), '[]', '{}', 0, '[]', '[]', '[]', '[]')")
            }
            try older.execute("INSERT INTO device VALUES ('old-app-moved-at', '42')")
            older.close()
            let db = try Database.open(file, schema: AppSchema.schema)
            defer { db.close() }
            XCTAssertEqual(
                [["old-1-10"], ["old-5-10"], ["old-5-10-1"], ["old-5-20"], ["old-5-10-2"], ["r5"]],
                try rows(db, "SELECT id FROM history ORDER BY rowid", columns: ["id"]))
            XCTAssertThrowsError(try db.execute("UPDATE history SET error_count = 0"))
            XCTAssertEqual([], try rows(db, "SELECT log FROM sync_logs", columns: ["log"]))
            XCTAssertEqual([], try rows(db, "SELECT id FROM sync_copies", columns: ["id"]))
        }

        func testWithNoMoveRecordedNoTestChangesItsId() throws {
            let file = try newDatabaseFile("old-test-ids-none")
            let older = try Database.open(file, schema: try XCTUnwrap(AppSchema.schema.upTo(14)))
            try older.execute("INSERT INTO history VALUES ('h1', 1, 's1', 'p1', 10, '[]', '{}', 0, '[]', '[]', '[]', '[]')")
            older.close()
            let db = try Database.open(file, schema: AppSchema.schema)
            defer { db.close() }
            XCTAssertEqual([["h1"]], try rows(db, "SELECT id FROM history", columns: ["id"]))
        }
    }
#endif
