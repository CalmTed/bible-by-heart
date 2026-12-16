#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import Foundation
    import XCTest

    /// Moving the old app's data into the app's own storage, on real sqlite.
    final class OldAppMoveTest: XCTestCase {
        typealias Outcome = OldAppMove.Outcome

        private let now: Int64 = 1_800_000_000_000
        private let sampleState = OldSampleState.json

        private func store(_ name: String) throws -> (SqlDatabase, Storage.Parts) {
            let db = try newAppDatabase("move-\(name)")
            let now = self.now
            return (db, Storage.Parts(db, clock: { now }))
        }

        /// The old app's folder holding `state` as its `data` value.
        private func oldFolderWith(_ name: String, _ state: String? = nil) throws -> [URL] {
            [try writeOldFolder("move-old-\(name)", values: ["data": "{\"rawData\":\(state ?? sampleState)}"])]
        }

        private func move(_ parts: Storage.Parts, _ folders: [URL]) -> Outcome {
            OldAppMove.run(parts, oldFolders: folders, now: now, newId: counter())
        }

        /// The number of rows in each table of the app's own data, tombstones and history included.
        private func counts(_ db: SqlDatabase) throws -> [String?] {
            try ["named_translations", "tags", "passages", "train_modes", "history", "settings", "device"].map { table in
                try rows(db, "SELECT count(*) AS n FROM \(table)", columns: ["n"]).first?.first ?? nil
            }
        }

        private let empty: [String?] = ["0", "0", "0", "0", "0", "0", "0"]

        func testEveryRecordArrivesAsConvertedAndTheMoveIsRemembered() throws {
            let (db, parts) = try store("full")
            defer { db.close() }
            XCTAssertEqual(.moved(row: "data", skipped: nil, copiedAt: nil), move(parts, try oldFolderWith("full")))
            let expected = try convertOld(sampleState, now: now)
            XCTAssertEqual(expected.tags, try parts.tags.all())
            // The store stamps every record it saves with its clock.
            XCTAssertEqual(
                expected.passages.map { passage -> Passage in
                    var stamped = passage
                    stamped.updatedAt = now
                    return stamped
                }, try parts.passages.all())
            XCTAssertEqual(expected.trainModes, try parts.trainModes.all())
            // The history reads back oldest first; the old list is not in that order.
            XCTAssertEqual(expected.history.sorted { $0.createdAt < $1.createdAt }, try parts.history.all())
            XCTAssertEqual(expected.settings, try parts.settings.read())
            XCTAssertEqual(now, try parts.device.oldAppMovedAt())
            XCTAssertEqual(1, try parts.passages.all().filter { $0.translationId == nil }.count)
            XCTAssertEqual(2, try parts.history.all().count)
        }

        func testAnEsvPassageArrivesWithoutTextAndItsOldTextIsCached() throws {
            let (db, parts) = try store("esv")
            defer { db.close() }
            _ = move(parts, try oldFolderWith("esv"))
            let john = try XCTUnwrap(try parts.passages.all().first { $0.translationId == "esv" })
            XCTAssertEqual("", john.text)
            XCTAssertEqual("For God so loved the world, that he gave his only Son.", try parts.passageTexts.get("esv", john.address))
        }

        func testAnEsvPassagePastTheLimitArrivesWithItsTextLeftToFetch() throws {
            let (db, parts) = try store("esv-past-limit")
            defer { db.close() }
            // Genesis 1:1 to 20:18 holds 534 verses, past the 500 the ESV allows.
            let state = sampleState.with(
                #""bookIndex": 42, "startChapterNum": 2, "startVerseNum": 15, "endChapterNum": 2, "endVerseNum": 16"#,
                #""bookIndex": 0, "startChapterNum": 0, "startVerseNum": 0, "endChapterNum": 19, "endVerseNum": 17"#
            )
            guard case .moved = move(parts, try oldFolderWith("esv-past-limit", state)) else { return XCTFail("not moved") }
            let genesis = try XCTUnwrap(try parts.passages.all().first { $0.translationId == "esv" })
            XCTAssertEqual(try addr(0, 1, 1, 20, 18), genesis.address)
            XCTAssertEqual("", genesis.text)
            XCTAssertEqual([], try parts.passageTexts.kept("esv"))
        }

        func testASecondStartMovesNothingAgain() throws {
            let (db, parts) = try store("twice")
            defer { db.close() }
            let folders = try oldFolderWith("twice")
            _ = move(parts, folders)
            let after = try counts(db)
            XCTAssertEqual(.alreadyDone, move(parts, folders))
            XCTAssertEqual(after, try counts(db))
        }

        func testAMoveFinishedMeanwhileByAnotherRunIsNotStoredAgain() throws {
            let (db, parts) = try store("meanwhile")
            defer { db.close() }
            let ids = counter()
            let now = self.now
            // The conversion runs before the transaction; another run finishing then is what this stands for.
            let outcome = OldAppMove.run(parts, oldFolders: try oldFolderWith("meanwhile"), now: now) {
                if (try? parts.device.oldAppMovedAt()) == nil { try? parts.device.setOldAppMovedAt(now - 1) }
                return ids()
            }
            XCTAssertEqual(.alreadyDone, outcome)
            XCTAssertEqual(["0", "0", "0", "0", "0", "0", "1"], try counts(db))
            XCTAssertEqual(now - 1, try parts.device.oldAppMovedAt())
        }

        func testNoOldAppMeansNothingToMoveAndIsRemembered() throws {
            let (db, parts) = try store("none")
            defer { db.close() }
            let folders = [try newFolder("move-old-none").appendingPathComponent(OldAppStorage.folderName)]
            XCTAssertEqual(.nothingToMove, move(parts, folders))
            XCTAssertEqual(now, try parts.device.oldAppMovedAt())
            XCTAssertEqual(.alreadyDone, move(parts, folders))
            XCTAssertEqual(["0", "0", "0", "0", "0", "0", "1"], try counts(db))
        }

        func testTheBackupValueIsMovedWhenTheDataValueCannotBeRead() throws {
            let (db, parts) = try store("backup")
            defer { db.close() }
            let folders = [
                try writeOldFolder("move-old-backup", values: ["data": #"{"rawData":"#, "backup": "{\"rawData\":\(sampleState)}"])
            ]
            let outcome = move(parts, folders)
            guard case .moved(let row, let skipped, _) = outcome else { return XCTFail("not moved: \(outcome)") }
            XCTAssertEqual("backup", row)
            XCTAssertTrue(skipped?.hasPrefix("data: ") == true, skipped ?? "nil")
            XCTAssertTrue(outcome.fromCopy)
            XCTAssertEqual(2, try parts.passages.all().count)
        }

        func testAMoveFromTheCopyRemembersWhenTheCopyWasLastChanged() throws {
            let (db, parts) = try store("copied-at")
            defer { db.close() }
            // The copy's own last change is later than its newest test.
            let changed = sampleState.replacingOccurrences(
                of: #""version": "0.1.1","#, with: #""version": "0.1.1", "lastChange": 1796030000000,"#
            )
            let folders = [try writeOldFolder("move-old-copied-at", values: ["backup": "{\"rawData\":\(changed)}"])]
            XCTAssertEqual(.moved(row: "backup", skipped: nil, copiedAt: 1_796_030_000_000), move(parts, folders))
            XCTAssertEqual(1_796_030_000_000, try parts.device.oldAppCopiedAt())
        }

        func testACopyWithNoRecordOfItsLastChangeIsDatedByItsNewestTest() throws {
            let (db, parts) = try store("copied-at-test")
            defer { db.close() }
            let folders = [try writeOldFolder("move-old-copied-at-test", values: ["backup": "{\"rawData\":\(sampleState)}"])]
            XCTAssertEqual(.moved(row: "backup", skipped: nil, copiedAt: 1_796_029_220_000), move(parts, folders))
            XCTAssertEqual(1_796_029_220_000, try parts.device.oldAppCopiedAt())
        }

        func testAMoveOfTheLatestDataRemembersNoCopy() throws {
            let (db, parts) = try store("no-copy")
            defer { db.close() }
            let outcome = move(parts, try oldFolderWith("no-copy"))
            XCTAssertEqual(.moved(row: "data", skipped: nil, copiedAt: nil), outcome)
            XCTAssertFalse(outcome.fromCopy)
            XCTAssertNil(try parts.device.oldAppCopiedAt())
        }

        func testAStartThatMovesOnlyTheCopySaysFromWhenAndWhy() throws {
            let (db, parts) = try store("start-copy")
            defer { db.close() }
            let folders = [
                try writeOldFolder("move-old-start-copy", values: ["data": #"{"rawData":"#, "backup": "{\"rawData\":\(sampleState)}"])
            ]
            let route = try StartRoute.find(parts, oldFolders: folders, now: now)
            guard case .movedFromCopy(let copiedAt, let reason) = route else { return XCTFail("\(route)") }
            XCTAssertTrue(reason.hasPrefix("data: "), reason)
            XCTAssertEqual(1_796_029_220_000, copiedAt)
            XCTAssertEqual(
                .movedFromCopy(copiedAt: 1_796_029_220_000, reason: ""), try StartRoute.find(parts, oldFolders: folders, now: now))
            try parts.device.setCopyNoteSeenAt(now)
            XCTAssertEqual(.home, try StartRoute.find(parts, oldFolders: folders, now: now))
        }

        func testAnUnreadableOldStateStoresNothingAndLeavesTheOldFilesAsTheyWere() throws {
            let (db, parts) = try store("unreadable")
            defer { db.close() }
            let folder = try writeOldFolder("move-old-unreadable", values: ["data": "not json"])
            let before = try Data(contentsOf: folder.appendingPathComponent(OldAppStorage.manifestName))
            let outcome = move(parts, [folder])
            guard case .missed(let reason) = outcome else { return XCTFail("\(outcome)") }
            XCTAssertTrue(reason.hasPrefix("data: "), reason)
            XCTAssertEqual(empty, try counts(db))
            XCTAssertNil(try parts.device.oldAppMovedAt())
            XCTAssertEqual(before, try Data(contentsOf: folder.appendingPathComponent(OldAppStorage.manifestName)))
        }

        func testAStateThatCannotBeConvertedStoresNothing() throws {
            let (db, parts) = try store("unconvertible")
            defer { db.close() }
            let outcome = move(parts, try oldFolderWith("unconvertible", sampleState.with(#""l": 50"#, #""l": 99"#)))
            XCTAssertEqual(.missed(reason: "OldStateException: testsHistory[1]: unknown test level 99"), outcome)
            XCTAssertEqual(empty, try counts(db))
        }

        func testARecordThatReadsBackDifferentlyUndoesTheWholeMoveAndATryAgainSucceeds() throws {
            let (db, parts) = try store("differs")
            defer { db.close() }
            try db.execute("CREATE TRIGGER rename_tag AFTER INSERT ON tags BEGIN UPDATE tags SET name = 'changed' WHERE id = NEW.id; END")
            let folders = try oldFolderWith("differs")
            let outcome = move(parts, folders)
            guard case .missed(let reason) = outcome else { return XCTFail("\(outcome)") }
            XCTAssertTrue(reason.contains("did not read back as written: tag id"), reason)
            XCTAssertEqual(empty, try counts(db))
            XCTAssertNil(try parts.device.oldAppMovedAt())

            try db.execute("DROP TRIGGER rename_tag")
            XCTAssertEqual(.moved(row: "data", skipped: nil, copiedAt: nil), move(parts, folders))
            XCTAssertEqual(2, try parts.passages.all().count)
        }

        func testAWriteThatFailsUndoesTheWholeMove() throws {
            let (db, parts) = try store("fails")
            defer { db.close() }
            try db.execute("CREATE TRIGGER refuse_history BEFORE INSERT ON history BEGIN SELECT RAISE(ABORT, 'disk full'); END")
            let outcome = move(parts, try oldFolderWith("fails"))
            guard case .missed(let reason) = outcome else { return XCTFail("\(outcome)") }
            XCTAssertTrue(reason.contains("disk full"), reason)
            XCTAssertEqual(empty, try counts(db))
        }

        func testAStartMovesTheOldPassagesBeforeLookingForPassages() throws {
            let (db, parts) = try store("start-old")
            defer { db.close() }
            XCTAssertEqual(.home, try StartRoute.find(parts, oldFolders: try oldFolderWith("start-old"), now: now))
            XCTAssertEqual(now, try parts.device.oldAppMovedAt())
        }

        func testAStartWithNoOldAppAndNoPassagesFindsNone() throws {
            let (db, parts) = try store("start-none")
            defer { db.close() }
            let folders = [try newFolder("move-old-start-none").appendingPathComponent(OldAppStorage.folderName)]
            XCTAssertEqual(.onboarding, try StartRoute.find(parts, oldFolders: folders, now: now))
            XCTAssertEqual(now, try parts.device.oldAppMovedAt())
        }

        func testAStartWhoseOldDataCannotBeMovedSaysWhy() throws {
            let (db, parts) = try store("start-missed")
            defer { db.close() }
            let folders = [try writeOldFolder("move-old-start-missed", values: ["data": "not json"])]
            let route = try StartRoute.find(parts, oldFolders: folders, now: now)
            guard case .moveMissed(let reason) = route else { return XCTFail("\(route)") }
            XCTAssertFalse(reason.isEmpty)
            XCTAssertNil(try parts.device.oldAppMovedAt())
        }

        func testAStoreThatCannotBeReadGoesHome() {
            XCTAssertEqual(.home, StartRoute.of(.failure(FixtureError("no store"))))
            XCTAssertEqual(.onboarding, StartRoute.of(.success(.onboarding)))
        }

        func testAMoveAndAMissedMoveAreKeptInTheDeviceLogUnderTheOldAppTag() throws {
            let (movedDb, moved) = try store("log-moved")
            defer { movedDb.close() }
            _ = move(moved, try oldFolderWith("log-moved"))
            XCTAssertEqual(["EVENT old app data moved"], try logged(moved))

            let (missedDb, missed) = try store("log-missed")
            defer { missedDb.close() }
            _ = move(missed, [try writeOldFolder("move-old-log-missed", values: ["data": "not json"])])
            XCTAssertEqual(["ERROR unreadable old state"], try logged(missed))
        }

        private func logged(_ parts: Storage.Parts) throws -> [String] {
            try parts.log.newest().filter { $0.tag == Storage.oldAppTag }.map { "\($0.kind.rawValue) \($0.message)" }
        }
    }
#endif
