import Core
import XCTest

/// The sync call's JSON both ways, held to Android's by `fixtures/sync-wire.json`.
final class SyncWireTest: XCTestCase {
    func testEveryAskIsSentAsAndroidSendsIt() throws {
        let asks = try Fixtures.cases("sync-wire").compactMap { $0["ask"] }
        XCTAssertEqual(3, asks.count)
        for sent in asks {
            guard case .object(let json) = sent, let log = SyncLog(rawValue: try sent.string("log")) else {
                throw FixtureError("not an ask")
            }
            let changes = try sent.array("changes").map { change throws -> SyncChange in
                guard case .object(let record) = change["record"], let part = SyncPart(rawValue: try change.string("part")) else {
                    throw FixtureError("not a change")
                }
                return SyncChange(mark: try change.string("mark"), record: try SyncRecord(part: part, json: record))
            }
            let ask = SyncAsk(log: log, after: try sent.int64("after"), sum: try? sent.string("sum"), changes: changes)
            XCTAssertEqual(json, SyncWire.ask(ask))
            XCTAssertEqual(try Json.encode(sent), try Json.encode(.object(SyncWire.ask(ask))))
        }
    }

    func testEveryAnswerReadsAsOnAndroidAndAnotherShapeIsRefused() throws {
        let answers = try Fixtures.cases("sync-wire").filter { $0["body"] != nil }
        XCTAssertEqual(10, answers.count)
        for case_ in answers {
            guard let log = SyncLog(rawValue: try case_.string("log")) else { throw FixtureError("no log") }
            let body = try case_.string("body")
            XCTAssertEqual(case_["answer"], Self.plain(try? SyncWire.answer(body, log: log)), body)
        }
    }

    /// An answer as the fixture writes it; null for one refused.
    private static func plain(_ answer: SyncAnswer?) -> JsonValue {
        switch answer {
        case nil: return .null
        case .taken(let upTo): return .object(JsonObject([("result", .string("taken")), ("upTo", .integer(upTo))]))
        case .startOver: return .object(JsonObject([("result", .string("start-over"))]))
        case .newer(let page):
            let changes: [JsonValue] = page.changes.map {
                .object(
                    JsonObject([
                        ("number", .integer($0.number)), ("part", .string($0.change.record.part.rawValue)),
                        ("mark", .string($0.change.mark)),
                        ("record", .object($0.change.record.json)),
                    ]))
            }
            return .object(
                JsonObject([
                    ("result", .string("newer")), ("upTo", .integer(page.upTo)), ("left", .integer(page.left)),
                    ("sum", page.sum.map(JsonValue.string) ?? .null), ("changes", .array(changes)),
                ]))
        }
    }
}
