import Core
import XCTest

/// The sync-join fixture's cases, as Android wrote them.
enum SyncJoinFixture {
    static func cases(_ kind: String) throws -> [JsonValue] {
        try Fixtures.cases("sync-join").filter { try $0.string("kind") == kind }
    }

    static func record(_ value: JsonValue?) throws -> SyncRecord {
        guard let value, case .object(let json) = value["json"], let part = SyncPart(rawValue: try value.string("part")) else {
            throw FixtureError("not a record: \(String(describing: value))")
        }
        return try SyncRecord(part: part, json: json)
    }

    static func records(_ value: JsonValue, _ key: String) throws -> [SyncRecord] {
        try value.array(key).map { try record($0) }
    }
}

final class SyncJoinTest: XCTestCase {
    func testEveryJoinIsAndroids() throws {
        for testCase in try SyncJoinFixture.cases("join") {
            let name = try testCase.string("name")
            guard let start = SyncStart(rawValue: try testCase.string("start")) else { throw FixtureError("\(name): start") }
            let base = testCase["base"] == .null ? nil : try SyncJoinFixture.record(testCase["base"])
            let joined = SyncJoin.join(
                base: base,
                mine: try SyncJoinFixture.record(testCase["mine"]),
                theirs: try SyncJoinFixture.record(testCase["theirs"]),
                start: start
            )
            XCTAssertTrue(joined.same(try SyncJoinFixture.record(testCase["joined"])), "\(name): \(joined.json)")
        }
    }

    func testBothTrainedTheLaterLevelStays() throws {
        let testCase = try XCTUnwrap(
            try SyncJoinFixture.cases("join").first { try $0.string("name") == "both trained: the later level stays" })
        let passage = try SyncForm.passage(try SyncJoinFixture.record(testCase["joined"]), mine: nil)
        XCTAssertEqual(.four, passage.level)
    }
}
