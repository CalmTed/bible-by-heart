import Core
import XCTest

final class SyncCopiesTest: XCTestCase {
    private func record(_ part: SyncPart, _ id: String, _ members: [(String, JsonValue)] = []) throws -> SyncRecord {
        try SyncRecord(part: part, json: JsonObject([("id", .string(id)), ("updatedAt", .integer(1))] + members))
    }

    func testOnlyWhatDiffersFromItsCopyIsSentTagsFirst() throws {
        let tag = try record(.tags, "t")
        let passage = try record(.passages, "p")
        let setting = try record(.settings, "appearance")
        let copies = SyncCopies(log: .records).taken([SyncChange(mark: "m", record: passage)], upTo: 1)
        XCTAssertEqual(["t", "appearance"], copies.toSend([setting, passage.withUpdatedAt(999), tag]).map(\.id))
        XCTAssertEqual(["t", "p", "appearance"], SyncCopies(log: .records).toSend([setting, passage, tag]).map(\.id))
    }

    func testATestIsSentOnce() throws {
        let test = try record(.history, "h")
        XCTAssertTrue(SyncCopies(log: .history).taken([SyncChange(mark: "", record: test)], upTo: 1).toSend([test]).isEmpty)
    }

    func testRecordsWaitUntilTheLastPageAndASumThatDiffersStartsOver() throws {
        let change = SyncNumbered(number: 1, change: SyncChange(mark: "a", record: try record(.tags, "t")))
        XCTAssertNil(SyncCopies(log: .records).joined([SyncNewer(upTo: 1, left: 1, changes: [change], sum: nil)], records: [], now: 0))
        let wrong = String(repeating: "0", count: 64)
        XCTAssertNil(SyncCopies(log: .records).joined([SyncNewer(upTo: 1, left: 0, changes: [change], sum: wrong)], records: [], now: 0))
    }

    func testTheLastPageJoinedWritesTheNewAndKeepsTheSum() throws {
        let tag = try record(.tags, "t", [("gone", .null), ("name", .string("Church"))])
        let passage = try record(.passages, "p")
        let changes = [
            SyncNumbered(number: 1, change: SyncChange(mark: "a", record: tag)),
            SyncNumbered(number: 2, change: SyncChange(mark: "b", record: passage)),
        ]
        let sum = SyncSum.of(.records, [SyncSumLine(part: .tags, id: "t", mark: "a"), SyncSumLine(part: .passages, id: "p", mark: "b")])
        let pages = [
            SyncNewer(upTo: 1, left: 1, changes: [changes[0]], sum: nil), SyncNewer(upTo: 2, left: 0, changes: [changes[1]], sum: sum),
        ]
        let joined = try XCTUnwrap(SyncCopies(log: .records).joined(pages, records: [passage], now: 0))
        XCTAssertEqual(["t"], joined.written.map(\.id))
        XCTAssertEqual(2, joined.copies.after)
        XCTAssertEqual(sum, joined.copies.sum)
        XCTAssertEqual(.again, joined.copies.start)
    }

    func testStartingOverForgetsTheNumberAndTheCopiesButNotTheStart() throws {
        let tag = try record(.tags, "t")
        let over = SyncCopies(log: .records, after: 5, copies: [tag.key: SyncCopy(record: tag, mark: "a")], start: .restoredBackup)
            .startOver()
        XCTAssertEqual(0, over.after)
        XCTAssertTrue(over.copies.isEmpty)
        XCTAssertEqual(.restoredBackup, over.start)
    }
}
