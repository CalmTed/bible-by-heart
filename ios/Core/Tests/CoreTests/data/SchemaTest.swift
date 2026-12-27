import Core
import XCTest

final class SchemaTest: XCTestCase {
    private let first = Migration("CREATE TABLE a (id TEXT PRIMARY KEY)")
    private let second = Migration("CREATE TABLE b (id TEXT PRIMARY KEY)")
    private let third = Migration("ALTER TABLE a ADD COLUMN note TEXT", "CREATE INDEX a_note ON a (note)")
    private var schema: Schema { Schema([first, second, third]) }

    func testVersionIsTheNumberOfMigrations() {
        XCTAssertEqual(3, schema.version)
        XCTAssertEqual(0, Schema([]).version)
    }

    func testFreshDatabaseRunsEveryMigrationNumberedFromOne() throws {
        let pending = try schema.pendingFrom(0)
        XCTAssertEqual([1, 2, 3], pending.map { $0.version })
        XCTAssertEqual(first, pending[0].migration)
        XCTAssertEqual(third, pending[2].migration)
    }

    func testOlderDatabaseRunsOnlyTheMigrationsAfterItsVersion() throws {
        let pending = try schema.pendingFrom(1)
        XCTAssertEqual([2, 3], pending.map { $0.version })
        XCTAssertEqual(second, pending[0].migration)
    }

    func testCurrentDatabaseRunsNothing() throws {
        XCTAssertTrue(try schema.pendingFrom(3).isEmpty)
    }

    func testNewerDatabaseIsRefused() {
        XCTAssertThrowsError(try schema.pendingFrom(4)) { error in
            XCTAssertEqual(DatabaseError.newer(found: 4, known: 3), error as? DatabaseError)
        }
    }

    func testANegativeVersionIsRefused() {
        XCTAssertThrowsError(try schema.pendingFrom(-1))
    }

    func testUpToKeepsTheFirstMigrations() throws {
        let older = try XCTUnwrap(schema.upTo(2))
        XCTAssertEqual(2, older.version)
        XCTAssertEqual(second, older.migrations[1])
        XCTAssertEqual(0, schema.upTo(0)?.version)
        XCTAssertNil(schema.upTo(4))
    }

    func testMigrationKeepsItsStatementsInOrder() {
        XCTAssertEqual(["ALTER TABLE a ADD COLUMN note TEXT", "CREATE INDEX a_note ON a (note)"], third.statements)
    }
}
