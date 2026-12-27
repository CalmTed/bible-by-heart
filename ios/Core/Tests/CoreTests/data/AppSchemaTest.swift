import Core
import XCTest

final class AppSchemaTest: XCTestCase {
    /// Runs of white space made one space, as the fixture writes each statement.
    private func plain(_ statement: String) -> String {
        statement.split(whereSeparator: \.isWhitespace).joined(separator: " ")
    }

    func testEveryMigrationIsStatementForStatementAndroids() throws {
        let android = try Fixtures.cases("schema")
        XCTAssertEqual(android.count, AppSchema.schema.version)
        for (index, migration) in AppSchema.schema.migrations.enumerated() where index < android.count {
            XCTAssertEqual(Int64(index + 1), try android[index].int64("version"))
            let statements = try android[index].array("statements").map { value throws -> String in
                guard case .string(let text) = value else { throw FixtureError("a statement is not text") }
                return text
            }
            XCTAssertEqual(statements, migration.statements.map(plain), "version \(index + 1)")
        }
    }
}
