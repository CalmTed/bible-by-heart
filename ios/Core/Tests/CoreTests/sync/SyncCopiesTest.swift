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

    func testTheHistorysPagesGoInOneByOneAndTheLastChecksTheSumOfThemAll() throws {
        let first = SyncNewer(
            upTo: 1, left: 1, changes: [SyncNumbered(number: 1, change: SyncChange(mark: "a", record: try record(.history, "h1")))],
            sum: nil)
        let firstJoined = try XCTUnwrap(SyncCopies(log: .history).joined([first], records: [try record(.history, "mine")], now: 0))
        XCTAssertEqual(["h1"], firstJoined.written.map(\.id))
        XCTAssertEqual(1, firstJoined.copies.after)
        XCTAssertEqual(.firstSync, firstJoined.copies.start)

        let sum = SyncSum.of(
            .history, [SyncSumLine(part: .history, id: "h1", mark: "a"), SyncSumLine(part: .history, id: "h2", mark: "b")])
        let change = SyncNumbered(number: 2, change: SyncChange(mark: "b", record: try record(.history, "h2")))
        let wrong = String(repeating: "0", count: 64)
        XCTAssertNil(firstJoined.copies.joined([SyncNewer(upTo: 2, left: 0, changes: [change], sum: wrong)], records: [], now: 0))
        let last = try XCTUnwrap(
            firstJoined.copies.joined(
                [SyncNewer(upTo: 2, left: 0, changes: [change], sum: sum)], records: [try record(.history, "h2")], now: 0))
        XCTAssertEqual([], last.written.map(\.id))
        XCTAssertEqual(sum, last.copies.sum)
        XCTAssertEqual(.again, last.copies.start)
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

    func testARecordWhoseCopyOnlyANewerAppReadsIsNeverSentOverIt() throws {
        let mode = SyncForm.trainMode(TrainMode(id: "m", updatedAt: 200, name: "Default"), copy: nil)
        let tag = try record(.tags, "t")
        let copies = SyncCopies(log: .records).taken([SyncChange(mark: "m", record: mode.with("order", .string("by-mood")))], upTo: 1)
        XCTAssertEqual(["t"], copies.toSend([mode.withUpdatedAt(300).with("name", .string("Mine")), tag]).map(\.id))
    }

    func testARecordThatWaitedForItsCopyNeverWinsItsOldMembersBack() throws {
        let mode = SyncForm.trainMode(TrainMode(id: "m", updatedAt: 200, name: "Default"), copy: nil)
        let waiting = mode.with("name", .string("Ours")).with("order", .string("by-mood"))
        let copies = SyncCopies(log: .records).taken([SyncChange(mark: "a", record: waiting)], upTo: 1)
        let mine = mode.withUpdatedAt(199)
        let theirs = waiting.with("order", .string("oldest-trained")).with("enabled", .boolean(false)).withUpdatedAt(300)
        let sum = SyncCopies(log: .records).taken([SyncChange(mark: "b", record: theirs)], upTo: 2).sum
        let page = SyncNewer(upTo: 2, left: 0, changes: [SyncNumbered(number: 2, change: SyncChange(mark: "b", record: theirs))], sum: sum)
        let joined = copies.joined([page], records: [mine], now: 400)

        XCTAssertEqual(1, joined?.written.count)
        XCTAssertTrue(joined?.written.first?.same(theirs) ?? false)
    }
}
