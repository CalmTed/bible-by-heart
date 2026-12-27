import Core
import Foundation
import XCTest

/// The migration runner over the file twin, so it runs on Windows; `SqliteDatabaseTest` runs the
/// same steps against sqlite on the Mac.
final class DatabaseTest: XCTestCase {
    private let schema = Schema([
        Migration("CREATE TABLE passages (id TEXT PRIMARY KEY, address TEXT NOT NULL)"),
        Migration("CREATE TABLE tags (id TEXT PRIMARY KEY, name TEXT NOT NULL)"),
        Migration(
            "ALTER TABLE passages ADD COLUMN level INTEGER NOT NULL DEFAULT 10",
            "CREATE INDEX passages_level ON passages (level)"
        ),
    ])

    private var opened: [FileTwinDatabase] = []

    private func open(_ file: URL, _ schema: Schema) throws -> FileTwinDatabase {
        let db = try Database.open(file, schema: schema) { url in
            let twin = try FileTwinDatabase(url)
            self.opened.append(twin)
            return twin
        }
        guard let twin = db as? FileTwinDatabase else { throw FixtureError("not the twin") }
        return twin
    }

    private func newFile(_ name: String) throws -> URL {
        try newFolder(name).appendingPathComponent("app.db")
    }

    private func onDisk(_ file: URL) throws -> FileTwinDatabase.State {
        guard let state = try FileTwinDatabase.read(file) else { throw FixtureError("no file \(file.lastPathComponent)") }
        return state
    }

    private var all: [String] { schema.migrations.flatMap(\.statements) }

    func testFreshFileRunsEveryMigrationAndRecordsTheVersion() throws {
        let db = try open(try newFile("fresh"), schema)
        XCTAssertEqual(3, try db.version())
        XCTAssertEqual(all, db.state.statements)
    }

    func testReopeningRunsNothingAndKeepsTheRecords() throws {
        let file = try newFile("reopen")
        try open(file, schema).execute("INSERT INTO tags VALUES ('t1', 'Psalms')")
        let db = try open(file, schema)
        XCTAssertEqual(3, try db.version())
        XCTAssertEqual(all + ["INSERT INTO tags VALUES ('t1', 'Psalms')"], db.state.statements)
    }

    func testUpgradeKeepsTheRecordsAndRunsOnlyTheLaterMigrations() throws {
        let file = try newFile("upgrade")
        let older = try open(file, try XCTUnwrap(schema.upTo(1)))
        XCTAssertEqual(1, try older.version())
        try older.execute("INSERT INTO passages VALUES ('p1', 'John 3:16')")
        let db = try open(file, schema)
        XCTAssertEqual(3, try db.version())
        XCTAssertEqual(
            schema.migrations[0].statements + ["INSERT INTO passages VALUES ('p1', 'John 3:16')"]
                + schema.migrations[1].statements + schema.migrations[2].statements,
            db.state.statements
        )
    }

    func testFailedMigrationLeavesTheLastFinishedVersionWholeAndClosesTheFile() throws {
        let file = try newFile("failed")
        let broken = Schema([
            schema.migrations[0],
            Migration("CREATE TABLE tags (id TEXT PRIMARY KEY)", "INSERT INTO no_such_table VALUES (1)"),
        ])
        try open(file, try XCTUnwrap(broken.upTo(1))).execute("INSERT INTO passages VALUES ('p1', 'John 1:1')")

        XCTAssertThrowsError(try open(file, broken))
        XCTAssertTrue(try XCTUnwrap(opened.last).closed)

        let kept = try onDisk(file)
        XCTAssertEqual(1, kept.version)
        XCTAssertEqual(schema.migrations[0].statements + ["INSERT INTO passages VALUES ('p1', 'John 1:1')"], kept.statements)
        XCTAssertEqual(3, try open(file, schema).version())
    }

    func testUpgradeKeepsACopyOfTheOlderVersionBeforeMigrating() throws {
        let file = try newFile("snapshot")
        try open(file, try XCTUnwrap(schema.upTo(1))).execute("INSERT INTO passages VALUES ('p1', 'John 3:16')")
        XCTAssertEqual(3, try open(file, schema).version())

        let copy = try onDisk(Database.snapshotFile(file))
        XCTAssertEqual(1, copy.version)
        XCTAssertEqual(schema.migrations[0].statements + ["INSERT INTO passages VALUES ('p1', 'John 3:16')"], copy.statements)
    }

    func testANewerCopyReplacesTheOneBefore() throws {
        let file = try newFile("second-snapshot")
        _ = try open(file, try XCTUnwrap(schema.upTo(1)))
        _ = try open(file, try XCTUnwrap(schema.upTo(2)))
        XCTAssertEqual(1, try onDisk(Database.snapshotFile(file)).version)
        _ = try open(file, schema)
        XCTAssertEqual(2, try onDisk(Database.snapshotFile(file)).version)
    }

    func testFreshInstallAndPlainReopenKeepNoCopy() throws {
        let file = try newFile("no-copy")
        try open(file, schema).execute("INSERT INTO tags VALUES ('t1', 'Peace')")
        _ = try open(file, schema)
        XCTAssertFalse(FileManager.default.fileExists(atPath: Database.snapshotFile(file).path))
    }

    func testACopyThatCannotBeKeptStopsTheMigration() throws {
        let file = try newFile("blocked-copy")
        try open(file, try XCTUnwrap(schema.upTo(1))).execute("INSERT INTO passages VALUES ('p1', 'John 1:1')")
        // A folder where the copy goes: the copy cannot replace it, so no migration may run.
        let blocked = Database.snapshotFile(file)
        try FileManager.default.createDirectory(at: blocked, withIntermediateDirectories: true)
        try "kept".write(to: blocked.appendingPathComponent("held"), atomically: false, encoding: .utf8)

        XCTAssertThrowsError(try open(file, schema))

        XCTAssertEqual("kept", try String(contentsOf: blocked.appendingPathComponent("held"), encoding: .utf8))
        let kept = try onDisk(file)
        XCTAssertEqual(1, kept.version)
        XCTAssertEqual(schema.migrations[0].statements + ["INSERT INTO passages VALUES ('p1', 'John 1:1')"], kept.statements)
    }

    func testNewerDatabaseIsRefusedAndLeftUntouched() throws {
        let file = try newFile("newer")
        try open(file, schema).execute("INSERT INTO tags VALUES ('t1', 'Hope')")
        let before = try onDisk(file)

        XCTAssertThrowsError(try open(file, try XCTUnwrap(schema.upTo(2)))) { error in
            XCTAssertEqual(DatabaseError.newer(found: 3, known: 2), error as? DatabaseError)
        }
        XCTAssertTrue(try XCTUnwrap(opened.last).closed)
        XCTAssertEqual(before, try onDisk(file))
    }

    func testMissingFolderIsCreated() throws {
        let file = try newFolder("folder").appendingPathComponent("new-folder").appendingPathComponent("app.db")
        XCTAssertEqual(3, try open(file, schema).version())
    }

    func testAnEmptySchemaRunsNothing() throws {
        let db = try open(try newFile("own-tables"), Schema([]))
        XCTAssertEqual(0, try db.version())
        XCTAssertEqual([], db.state.statements)
    }
}
