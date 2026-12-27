import Core
import XCTest

final class SyncSumTest: XCTestCase {
    private let tag = SyncSumLine(part: .tags, id: "t1", mark: "m1")
    private let passage = SyncSumLine(part: .passages, id: "p1", mark: "m2")

    func testAnEmptyLogSumsAsTheEmptyText() {
        XCTAssertEqual("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", SyncSum.of(.records, []))
    }

    func testTheOrderOfTheRecordsDoesNotMatter() {
        XCTAssertEqual(SyncSum.of(.records, [tag, passage]), SyncSum.of(.records, [passage, tag]))
    }

    func testANewMarkChangesTheSumOfRecordsButNotOfHistory() {
        XCTAssertNotEqual(SyncSum.of(.records, [tag]), SyncSum.of(.records, [SyncSumLine(part: .tags, id: "t1", mark: "m9")]))
        XCTAssertEqual(
            SyncSum.of(.history, [SyncSumLine(part: .history, id: "h1", mark: "a")]),
            SyncSum.of(.history, [SyncSumLine(part: .history, id: "h1", mark: "b")])
        )
    }

    /// Lines across the 55- and 64-byte edges of SHA-256's blocks, against sums Android made.
    func testTheSumsMatchAndroidsAndTheServers() throws {
        for (index, testCase) in try Fixtures.cases("sync-sum").enumerated() {
            guard let log = SyncLog(rawValue: try testCase.string("log")) else { throw FixtureError("case \(index): unknown log") }
            let lines = try testCase.array("lines").map { item -> SyncSumLine in
                guard case .array(let fields) = item, fields.count == 3,
                    case .string(let part) = fields[0], let syncPart = SyncPart(rawValue: part),
                    case .string(let id) = fields[1], case .string(let mark) = fields[2]
                else { throw FixtureError("case \(index): a line is not [part, id, mark]") }
                return SyncSumLine(part: syncPart, id: id, mark: mark)
            }
            XCTAssertEqual(try testCase.string("sum"), SyncSum.of(log, lines), "case \(index)")
        }
    }
}
