#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// The synced copies kept between syncs, on real sqlite.
    final class SyncStoreTest: XCTestCase {
        private func record(_ part: SyncPart, _ json: String) throws -> SyncRecord {
            guard case .object(let object) = try Json.decode(json) else { throw FixtureError("not an object") }
            return try SyncRecord(part: part, json: object)
        }

        private func tag() throws -> SyncRecord {
            try record(.tags, #"{"id":"t1","updatedAt":5,"gone":null,"name":"Hope","fromANewerApp":true}"#)
        }

        private func setting() throws -> SyncRecord {
            try record(.settings, #"{"id":"level-target","updatedAt":6,"gone":null,"value":"words"}"#)
        }

        private func test() throws -> SyncRecord {
            SyncForm.test(
                HistoryEntry(
                    id: "old-5-10", createdAt: 5, sessionId: "s", passageId: "p1", level: .l10,
                    tries: [TestTry(startedAt: 4, finishedAt: 5)],
                    question: TestQuestion(), errorCount: 0))
        }

        private func same(_ a: SyncCopies, _ b: SyncCopies, file: StaticString = #filePath, line: UInt = #line) {
            XCTAssertEqual(a.log, b.log, file: file, line: line)
            XCTAssertEqual(a.after, b.after, file: file, line: line)
            XCTAssertEqual(a.start, b.start, file: file, line: line)
            XCTAssertEqual(Set(a.copies.keys), Set(b.copies.keys), file: file, line: line)
            for (key, copy) in a.copies {
                XCTAssertEqual(copy.mark, b.copies[key]?.mark, file: file, line: line)
                XCTAssertTrue(b.copies[key].map { copy.record.same($0.record) } ?? false, "\(key)", file: file, line: line)
            }
        }

        private func store(_ name: String) throws -> (SqlDatabase, SyncStore) {
            let db = try newAppDatabase(name)
            return (db, Storage.Parts(db, clock: { 1 }).sync)
        }

        func testWhatThePhoneKnowsOfEachLogIsReadBackAsItWasWritten() throws {
            let (db, store) = try store("sync-store-both")
            defer { db.close() }
            let records = SyncCopies(log: .records).taken(
                [SyncChange(mark: "m1", record: try tag()), SyncChange(mark: "m2", record: try setting())], upTo: 12)
            try store.write(account: "a1", before: SyncCopies(log: .records), after: records)
            let history = SyncCopies(log: .history).taken([SyncChange(mark: "m3", record: try test())], upTo: 4)
            try store.write(account: "a1", before: SyncCopies(log: .history), after: history)

            same(records, try store.read(.records, account: "a1"))
            let readHistory = try store.read(.history, account: "a1")
            XCTAssertEqual(4, readHistory.after)
            XCTAssertEqual(.again, readHistory.start)
            // A test's copy is its id alone; its sum is the same.
            XCTAssertEqual([try test().key], Set(readHistory.copies.keys))
            XCTAssertEqual(history.sum, readHistory.sum)
            XCTAssertEqual(
                [["history", "old-5-10", "m3", nil]],
                try rows(db, "SELECT * FROM sync_copies WHERE part = 'history'", columns: ["part", "id", "mark", "record"]))
        }

        func testOnlyTheCopiesThatChangedAreWrittenAndTheOthersStay() throws {
            let (db, store) = try store("sync-store-changed")
            defer { db.close() }
            let first = SyncCopies(log: .records).taken(
                [SyncChange(mark: "m1", record: try tag()), SyncChange(mark: "m2", record: try setting())], upTo: 2)
            try store.write(account: "a1", before: SyncCopies(log: .records), after: first)
            let read = try store.read(.records, account: "a1")
            var renamed = try tag().json
            renamed["name"] = .string("Faith")
            let second = read.taken([SyncChange(mark: "m4", record: try SyncRecord(part: .tags, json: renamed))], upTo: 3)
            // A stale copy the store must not touch: it was not changed between read and write.
            try db.execute("UPDATE sync_copies SET mark = 'kept' WHERE id = 'level-target'")
            try store.write(account: "a1", before: read, after: second)
            XCTAssertEqual(
                [["level-target", "kept"], ["t1", "m4"]],
                try rows(db, "SELECT id, mark FROM sync_copies ORDER BY id", columns: ["id", "mark"]))
            XCTAssertEqual(3, try store.read(.records, account: "a1").after)
        }

        func testAnotherAccountsCopiesAreNeverTakenForThisOnes() throws {
            let (db, store) = try store("sync-store-account")
            defer { db.close() }
            try store.write(
                account: "a1", before: SyncCopies(log: .records),
                after: SyncCopies(log: .records).taken([SyncChange(mark: "m1", record: try tag())], upTo: 2))
            same(SyncCopies(log: .records), try store.read(.records, account: "a2"))
            let theirs = SyncCopies(log: .records).taken([SyncChange(mark: "m2", record: try setting())], upTo: 1)
            try store.write(account: "a2", before: try store.read(.records, account: "a2"), after: theirs)
            same(theirs, try store.read(.records, account: "a2"))
            same(SyncCopies(log: .records), try store.read(.records, account: "a1"))
        }

        func testStartingOverForgetsTheNumberAndTheCopiesOfThatLogAlone() throws {
            let (db, store) = try store("sync-store-over")
            defer { db.close() }
            let records = SyncCopies(log: .records).taken([SyncChange(mark: "m1", record: try tag())], upTo: 2)
            try store.write(account: "a1", before: SyncCopies(log: .records), after: records)
            let history = SyncCopies(log: .history).taken([SyncChange(mark: "m3", record: try test())], upTo: 4)
            try store.write(account: "a1", before: SyncCopies(log: .history), after: history)
            try store.write(account: "a1", before: records, after: records.startOver())
            same(SyncCopies(log: .records, start: .again), try store.read(.records, account: "a1"))
            XCTAssertEqual([try test().key], Set(try store.read(.history, account: "a1").copies.keys))
        }
    }
#endif
