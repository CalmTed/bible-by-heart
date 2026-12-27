import Core
import XCTest

final class SyncTwinsTest: XCTestCase {
    func testTwinsBecomeOneAsOnAndroid() throws {
        for testCase in try SyncJoinFixture.cases("twins") {
            let name = try testCase.string("name")
            let synced = Set(
                try testCase.array("synced").map { pair -> SyncKey in
                    guard case .array(let fields) = pair, fields.count == 2, case .string(let part) = fields[0],
                        let syncPart = SyncPart(rawValue: part), case .string(let id) = fields[1]
                    else { throw FixtureError("\(name): a synced key is not [part, id]") }
                    return SyncKey(part: syncPart, id: id)
                })
            let changed = SyncTwins.join(try SyncJoinFixture.records(testCase, "records"), synced: synced, now: try testCase.int64("now"))
            let expected = try SyncJoinFixture.records(testCase, "changed")
            XCTAssertEqual(expected.count, changed.count, name)
            for (want, got) in zip(expected, changed) {
                XCTAssertTrue(want.same(got), "\(name): \(got.json)")
            }
        }
    }

    func testTestsCountWhereTheirPassageWent() throws {
        func passage(_ id: String, into: String) throws -> SyncRecord {
            try SyncRecord(
                part: .passages,
                json: JsonObject([("id", .string(id)), ("gone", .object(JsonObject([("at", .integer(1)), ("into", .string(into))])))])
            )
        }
        var records: [SyncKey: SyncRecord] = [:]
        for record in [try passage("p-a", into: "p-b"), try passage("p-b", into: "p-c")] { records[record.key] = record }
        XCTAssertEqual("p-c", SyncTwins.home(SyncKey(part: .passages, id: "p-a"), records))
        XCTAssertEqual("p-x", SyncTwins.home(SyncKey(part: .passages, id: "p-x"), records))
    }
}
