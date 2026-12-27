#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// sqlite itself, on the Mac and on Windows: the steps `DatabaseTest` runs over the twin, the transactions and
    /// the app's whole schema.
    final class SqliteDatabaseTest: XCTestCase {
        private let schema = Schema([
            Migration("CREATE TABLE passages (id TEXT PRIMARY KEY, address TEXT NOT NULL)"),
            Migration("CREATE TABLE tags (id TEXT PRIMARY KEY, name TEXT NOT NULL)"),
            Migration(
                "ALTER TABLE passages ADD COLUMN level INTEGER NOT NULL DEFAULT 10",
                "CREATE INDEX passages_level ON passages (level)"
            ),
        ])

        private func newFile(_ name: String) throws -> URL {
            try newFolder(name).appendingPathComponent("app.db")
        }

        private func tables(_ db: SqlDatabase) throws -> [String] {
            try db.query("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name").map { try $0.string("name") }
        }

        func testFreshFileRunsEveryMigrationAndRecordsTheVersion() throws {
            let db = try Database.open(try newFile("fresh"), schema: schema)
            defer { db.close() }
            XCTAssertEqual(3, try db.version())
            XCTAssertEqual(["passages", "tags"], try tables(db))
            XCTAssertEqual(1, try db.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'passages_level'").count)
        }

        func testUpgradeKeepsTheRecordsAndACopyOfTheOlderVersion() throws {
            let file = try newFile("upgrade")
            let older = try Database.open(file, schema: try XCTUnwrap(schema.upTo(1)))
            try older.execute("INSERT INTO passages VALUES ('p1', 'John 3:16')")
            older.close()

            let db = try Database.open(file, schema: schema)
            defer { db.close() }
            XCTAssertEqual(3, try db.version())
            let row = try XCTUnwrap(db.query("SELECT id, address, level FROM passages").first)
            XCTAssertEqual(["p1", "John 3:16"], [try row.string("id"), try row.string("address")])
            XCTAssertEqual(10, try row.int("level"))

            let copy = try SqliteDatabase(Database.snapshotFile(file))
            defer { copy.close() }
            XCTAssertEqual(1, try copy.version())
            XCTAssertEqual(["passages"], try tables(copy))
        }

        func testFailedMigrationLeavesTheLastFinishedVersionWhole() throws {
            let file = try newFile("failed")
            let broken = Schema([
                schema.migrations[0],
                Migration("CREATE TABLE tags (id TEXT PRIMARY KEY)", "INSERT INTO no_such_table VALUES (1)"),
            ])
            let older = try Database.open(file, schema: try XCTUnwrap(broken.upTo(1)))
            try older.execute("INSERT INTO passages VALUES ('p1', 'John 1:1')")
            older.close()

            XCTAssertThrowsError(try Database.open(file, schema: broken))

            let db = try SqliteDatabase(file)
            defer { db.close() }
            XCTAssertEqual(1, try db.version())
            XCTAssertEqual(["passages"], try tables(db))
        }

        func testNewerDatabaseIsRefused() throws {
            let file = try newFile("newer")
            try Database.open(file, schema: schema).close()
            XCTAssertThrowsError(try Database.open(file, schema: try XCTUnwrap(schema.upTo(2)))) { error in
                XCTAssertEqual(DatabaseError.newer(found: 3, known: 2), error as? DatabaseError)
            }
        }

        func testAFailedInnerWorkUndoesTheWholeOuterOneEvenWhenCaught() throws {
            let db = try Database.open(try newFile("nested"), schema: schema)
            defer { db.close() }
            try db.inTransaction {
                try db.execute("INSERT INTO tags VALUES ('t1', 'Hope')")
                _ = try? db.inTransaction { () throws -> Void in throw DatabaseError.file("inner") }
                try db.execute("INSERT INTO tags VALUES ('t2', 'Peace')")
            }
            XCTAssertEqual([], try db.query("SELECT id FROM tags"))

            try db.inTransaction { try db.execute("INSERT INTO tags VALUES ('t3', 'Joy')") }
            XCTAssertEqual(1, try db.query("SELECT id FROM tags").count)
        }

        func testEveryKindOfValueReadsBackAsBound() throws {
            let db = try Database.open(try newFile("values"), schema: Schema([Migration("CREATE TABLE v (a, b, c, d)")]))
            defer { db.close() }
            try db.execute("INSERT INTO v VALUES (?, ?, ?, ?)", [.null, .integer(Int64.max), .real(0.5), .text("Бо так полюбив \"світ\"")])
            let row = try XCTUnwrap(db.query("SELECT * FROM v").first)
            XCTAssertEqual(SqlRow(["a": .null, "b": .integer(Int64.max), "c": .real(0.5), "d": .text("Бо так полюбив \"світ\"")]), row)
        }

        func testTheAppSchemaBuildsFromNothingAndGuardsItsRows() throws {
            let db = try Database.open(try newFile("app"), schema: AppSchema.schema)
            defer { db.close() }
            XCTAssertEqual(AppSchema.schema.version, try db.version())
            try db.execute("INSERT INTO tags (id, updated_at, name) VALUES ('t1', 1, 'Hope')")
            XCTAssertThrowsError(try db.execute("DELETE FROM tags"))
            try db.execute(
                "INSERT INTO history VALUES ('h1', 1, 's1', 'p1', 10, '[]', '{}', 0, '[]', '[]', '[]', '[]')"
            )
            XCTAssertThrowsError(try db.execute("UPDATE history SET error_count = 1"))
            XCTAssertThrowsError(try db.execute("UPDATE tags SET deleted = 2"))
        }
    }
#endif
