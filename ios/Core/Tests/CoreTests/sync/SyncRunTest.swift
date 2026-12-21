import Core
import Foundation
import XCTest

/// One run of a phone over the sync call: its asks, what it keeps and where it stops.
final class SyncRunTest: XCTestCase {
    /// A phone of tags alone, its records and copies in memory.
    private final class TagPhone: SyncPhone {
        var tags: [SyncKey: SyncRecord]
        var copies: [SyncLog: SyncCopies] = [.records: SyncCopies(log: .records), .history: SyncCopies(log: .history)]

        init(_ tags: [SyncRecord]) { self.tags = Dictionary(tags.map { ($0.key, $0) }, uniquingKeysWith: { a, _ in a }) }

        func read(_ log: SyncLog) throws -> SyncSide {
            SyncSide(copies: copies[log] ?? SyncCopies(log: log), records: log == .records ? tags.values.sorted { $0.id < $1.id } : [])
        }

        func keep(before: SyncCopies, after: SyncCopies) throws { copies[after.log] = after }

        func join(before: SyncCopies, pages: [SyncNewer], now: Int64) throws -> SyncCopies.Joined? {
            guard let joined = before.joined(pages, records: try read(before.log).records, now: now) else { return nil }
            for record in joined.written { tags[record.key] = record }
            copies[before.log] = joined.copies
            return joined
        }
    }

    private func tags(_ count: Int, nameLength: Int) -> [SyncRecord] {
        (0..<count).map {
            SyncForm.tag(Tag(id: "t\($0)", updatedAt: 100, name: "\($0)-" + String(repeating: "x", count: nameLength)), copy: nil)
        }
    }

    func testALargeLogIsSentInAsksWithinTheServersLimits() throws {
        let server = FakeSyncServer()
        var asks: [SyncAsk] = []
        let phone = TagPhone(tags(450, nameLength: 1500))
        let outcome = try SyncRun(
            phone: phone,
            exchange: {
                asks.append($0)
                return .done(server.exchange($0))
            }
        ).run()

        XCTAssertEqual(outcome, .done(false))
        XCTAssertEqual(server.records(.records).count, 450)
        let sending = asks.filter { !$0.changes.isEmpty }
        XCTAssertGreaterThanOrEqual(sending.count, 3)
        for ask in sending {
            XCTAssertLessThanOrEqual(ask.changes.count, 200)
            XCTAssertLessThanOrEqual(try Json.encode(.object(SyncWire.ask(ask))).utf8.count, 256 * 1024)
        }
    }

    func testTheHistorysPagesSayHowManyOfItsChangesAreStillToCome() throws {
        let phone = TagPhone([])
        var pages: [Int64] = [4, 2, 0]
        var heard: [Int64] = []
        let outcome = try SyncRun(
            phone: phone,
            exchange: { ask in
                if ask.log == .records || pages.isEmpty { return .done(.taken(upTo: ask.after)) }
                let left = pages.removeFirst()
                let sum = left == 0 ? SyncCopies(log: .history).sum : nil
                return .done(.newer(SyncNewer(upTo: 10 - left, left: left, changes: [], sum: sum)))
            },
            onHistoryLeft: { heard.append($0) }
        ).run()

        XCTAssertEqual(outcome, .done(false))
        XCTAssertEqual(heard, [4, 2, 0])
    }

    /// A phone that gets the account's tests, writing each join on its own.
    private final class HistoryPhone: SyncPhone {
        var tests: [SyncKey: SyncRecord] = [:]
        var copies: [SyncLog: SyncCopies] = [.records: SyncCopies(log: .records), .history: SyncCopies(log: .history)]
        var pagesPerJoin: [Int] = []

        func read(_ log: SyncLog) throws -> SyncSide {
            SyncSide(copies: copies[log] ?? SyncCopies(log: log), records: log == .history ? tests.values.sorted { $0.id < $1.id } : [])
        }

        func keep(before: SyncCopies, after: SyncCopies) throws { copies[after.log] = after }

        func join(before: SyncCopies, pages: [SyncNewer], now: Int64) throws -> SyncCopies.Joined? {
            if before.log == .history { pagesPerJoin.append(pages.count) }
            guard let joined = before.joined(pages, records: try read(before.log).records, now: now) else { return nil }
            for record in joined.written { tests[record.key] = record }
            copies[before.log] = joined.copies
            return joined
        }
    }

    func testTheHistoryIsWrittenPageByPageAndWhatCameStaysWhenTheNetworkGoes() throws {
        let server = FakeSyncServer(pageSize: 2)
        _ = try SyncRun(phone: try TestPhone(9), exchange: { .done(server.exchange($0)) }).run()
        let second = HistoryPhone()
        var asks = 0
        var told = 0
        let cut = try SyncRun(
            phone: second,
            exchange: { ask in
                if ask.log == .history { asks += 1 }
                return ask.log == .history && asks > 3 ? .unavailable(reason: "offline") : .done(server.exchange(ask))
            },
            onWritten: { told += 1 }
        ).run()

        guard case .unavailable = cut else { return XCTFail("\(cut)") }
        XCTAssertEqual(6, second.tests.count)
        XCTAssertEqual(1, told)
        XCTAssertEqual(6, second.copies[.history]?.after)
        XCTAssertEqual(try SyncRun(phone: second, exchange: { .done(server.exchange($0)) }).run(), .done(true))
        XCTAssertEqual(Set(server.records(.history).keys), Set(second.tests.keys))
        XCTAssertEqual([1], Array(Set(second.pagesPerJoin)))
    }

    func testARefusalStopsTheRunAndNothingOfItIsKept() throws {
        let phone = TagPhone(tags(3, nameLength: 5))
        let outcome = try SyncRun(phone: phone, exchange: { _ in .refused(status: 503, message: "sync is off") }).run()

        XCTAssertEqual(outcome, .refused(status: 503, message: "sync is off"))
        XCTAssertEqual(phone.copies[.records]?.after, 0)
        XCTAssertEqual(phone.copies[.records]?.copies.count, 0)
    }

    func testASecondPhoneGetsWhatTheFirstSentAndSaysItWroteIt() throws {
        let server = FakeSyncServer(pageSize: 2)
        let first = TagPhone(tags(5, nameLength: 5))
        _ = try SyncRun(phone: first, exchange: { .done(server.exchange($0)) }).run()
        let second = TagPhone([])

        XCTAssertEqual(try SyncRun(phone: second, exchange: { .done(server.exchange($0)) }).run(), .done(true))
        XCTAssertEqual(Set(second.tags.keys), Set(first.tags.keys))
        XCTAssertTrue(first.tags.allSatisfy { key, record in second.tags[key].map(record.sameContent) ?? false })
        XCTAssertEqual(try SyncRun(phone: second, exchange: { .done(server.exchange($0)) }).run(), .done(false))
    }

    func testAServerThatKeepsAskingToStartOverEndsTheRun() throws {
        let phone = TagPhone(tags(1, nameLength: 5))
        let outcome = try SyncRun(phone: phone, exchange: { _ in .done(.startOver) }).run()

        guard case .unavailable = outcome else { return XCTFail("\(outcome)") }
    }

    /// A phone of tests alone, counting how often it is read.
    private final class TestPhone: SyncPhone {
        let tests: [SyncRecord]
        var copies: [SyncLog: SyncCopies] = [.records: SyncCopies(log: .records), .history: SyncCopies(log: .history)]
        var historyReads = 0

        init(_ count: Int) throws {
            var tests: [SyncRecord] = []
            for index in 0..<count { tests.append(try SyncRecord(part: .history, json: JsonObject([("id", .string("t\(index)"))]))) }
            self.tests = tests
        }

        func read(_ log: SyncLog) throws -> SyncSide {
            if log == .history { historyReads += 1 }
            return SyncSide(copies: copies[log] ?? SyncCopies(log: log), records: log == .history ? tests : [])
        }

        func keep(before: SyncCopies, after: SyncCopies) throws { copies[after.log] = after }

        func join(before: SyncCopies, pages: [SyncNewer], now: Int64) throws -> SyncCopies.Joined? { nil }
    }

    func testALongHistoryIsReadOnceAndSentInAsksOfTwoHundred() throws {
        let server = FakeSyncServer()
        let phone = try TestPhone(1000)
        let outcome = try SyncRun(phone: phone, exchange: { .done(server.exchange($0)) }).run()

        XCTAssertEqual(outcome, .done(false))
        XCTAssertEqual(1000, server.records(.history).count)
        XCTAssertEqual(1, phone.historyReads)
    }
}
