#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// Restoring a backup file over the state, on real sqlite.
    final class StorageRestoreTest: XCTestCase {
        private func passage(_ id: String, _ text: String) throws -> Passage {
            try Passage(
                id: id, updatedAt: 1, createdAt: 1, translationId: "ukr-turk",
                address: try Address(book: 42, startChapter: 3, startVerse: 16), text: text
            )
        }

        /// A storage over `file` whose work runs at once, on this thread.
        private func storageOver(_ file: URL) -> Storage {
            Storage(file: file, executor: inlineExecutor, clock: { 1 }, open: openSqlite)
        }

        private func restore(_ storage: Storage, _ source: URL) -> Result<Void, any Error>? {
            answer { storage.restore(source, onResult: $0) }
        }

        private func texts(_ storage: Storage) throws -> [String] {
            try read(storage) { parts in try parts.passages.all().map { "\($0.id) \($0.text)" } }
        }

        private func save(_ storage: Storage, _ passage: Passage) throws {
            _ = try read(storage) { try $0.passages.save(passage) }
        }

        private func isSuccess(_ result: Result<Void, any Error>?) -> Bool {
            if case .success = result { return true }
            return false
        }

        func testABackupAtTheCurrentVersionReplacesTheStateAndKeepsTheStateBefore() throws {
            let live = try newDatabaseFile("restore-current-live")
            let storage = storageOver(live)
            try save(storage, try passage("p1", "Псалом 23"))

            let backup = try newDatabaseFile("restore-current-backup")
            let db = try Database.open(backup, schema: AppSchema.schema)
            try Storage.Parts(db, clock: { 1 }).passages.save(try passage("p2", "Псалом 24"))
            db.close()

            XCTAssertTrue(isSuccess(restore(storage, backup)))

            XCTAssertEqual(["p2 Псалом 24"], try texts(storage))
            let kept = try SqliteDatabase(Storage.beforeRestoreFile(live))
            defer { kept.close() }
            XCTAssertEqual([["p1"]], try rows(kept, "SELECT id FROM passages", columns: ["id"]))
        }

        func testABackupNeverBringsASignInNorWhatWasSyncedThePhoneKeepsItsOwnAndStartsOver() throws {
            let tag = try SyncRecord(part: .tags, json: JsonObject([("id", .string("t1")), ("updatedAt", .integer(1))]))
            let synced = SyncCopies(log: .records).taken([SyncChange(mark: "m1", record: tag)], upTo: 9)
            @Sendable func signIn(_ parts: Storage.Parts, _ session: String, _ account: String, _ choice: SyncChoice, _ at: Int64) throws {
                try parts.device.setAccountSession(session)
                try parts.sync.write(account: account, before: SyncCopies(log: .records), after: synced)
                try parts.device.setSyncChoice(choice)
                try parts.device.setSyncedAt(at)
            }
            let storage = storageOver(try newDatabaseFile("restore-sync-live"))
            try read(storage) { try signIn($0, "sealed-phone", "phone-account", .on, 5) }
            let backup = try newDatabaseFile("restore-sync-backup")
            let db = try Database.open(backup, schema: AppSchema.schema)
            try signIn(Storage.Parts(db, clock: { 1 }), "sealed-backup", "backup-account", .notNow, 7)
            db.close()

            XCTAssertTrue(isSuccess(restore(storage, backup)))

            let (session, after, start, count, accounts) = try read(storage) { parts in
                let copies = try parts.sync.read(.records, account: "phone-account")
                return (try parts.device.accountSession(), copies.after, copies.start, copies.copies.count, try parts.sync.accounts())
            }
            XCTAssertEqual("sealed-phone", session)
            XCTAssertEqual(0, after)
            XCTAssertEqual(.restoredBackup, start)
            XCTAssertEqual(0, count)
            XCTAssertEqual([.records: "phone-account"], accounts)
            XCTAssertEqual(.on, try read(storage) { try $0.device.syncChoice() })
            XCTAssertEqual(5, try read(storage) { try $0.device.syncedAt() })
        }

        func testARecordWrittenHereIsToldAndWhatASyncOrTheDeviceWritesIsNot() throws {
            let storage = storageOver(try newDatabaseFile("local-writes"))
            final class Told: @unchecked Sendable { var count = 0 }
            let told = Told()
            storage.onLocalWrite = { told.count += 1 }
            try read(storage) { try $0.device.setCopyNoteSeenAt(1) }
            _ = try read(storage) { try $0.passages.all() }
            let p0 = try passage("p0", "Псалом 1")
            try storage.runHere { try $0.passages.putSynced(p0) }
            XCTAssertEqual(0, told.count)

            try save(storage, try passage("p1", "Псалом 23"))
            _ = try read(storage) { try $0.passages.delete("p1") }
            try read(storage) { parts in
                var settings = try parts.settings.read()
                settings.haptics = false
                try parts.settings.save(settings)
            }
            try read(storage) { try $0.settings.save(try $0.settings.read()) }
            XCTAssertEqual(3, told.count)
        }

        func testABackupRestoredOnAPhoneSignedOutStaysSignedOut() throws {
            let storage = storageOver(try newDatabaseFile("restore-signed-out-live"))
            try save(storage, try passage("p1", "Псалом 23"))
            let backup = try newDatabaseFile("restore-signed-out-backup")
            let db = try Database.open(backup, schema: AppSchema.schema)
            try Storage.Parts(db, clock: { 1 }).device.setAccountSession("sealed-backup")
            try Storage.Parts(db, clock: { 1 }).device.setSyncChoice(.on)
            db.close()

            XCTAssertTrue(isSuccess(restore(storage, backup)))

            XCTAssertNil(try read(storage) { try $0.device.accountSession() })
            XCTAssertNil(try read(storage) { try $0.device.syncChoice() })
            XCTAssertEqual([:], try read(storage) { try $0.sync.accounts() })
        }

        func testABackupFromAnOlderVersionIsMigratedThroughTheLaterMigrations() throws {
            let live = try newDatabaseFile("restore-older-live")
            let storage = storageOver(live)
            try save(storage, try passage("p1", "Псалом 23"))

            // The oldest version of the schema: only the passages table and its first columns.
            let backup = try newDatabaseFile("restore-older-backup")
            let older = try Database.open(backup, schema: try XCTUnwrap(AppSchema.schema.upTo(1)))
            try older.execute(
                "INSERT INTO passages (id, updated_at, created_at, translation_id, book, start_chapter, "
                    + "start_verse, text, level, max_level, level_up_available, repeat_reminder_on, collapsed) "
                    + "VALUES ('p2', 1, 1, 'ukr-turk', 42, 3, 16, 'Бо так полюбив Бог світ', 1, 1, 0, 0, 0)"
            )
            older.close()

            XCTAssertTrue(isSuccess(restore(storage, backup)))

            XCTAssertEqual(["p2 Бо так полюбив Бог світ"], try texts(storage))
            let migrated = try SqliteDatabase(live)
            defer { migrated.close() }
            XCTAssertEqual(AppSchema.schema.version, try migrated.version())
            XCTAssertEqual([["app_log"]], try rows(migrated, "SELECT name FROM sqlite_master WHERE name = 'app_log'", columns: ["name"]))
        }

        func testABackupFromANewerVersionIsRefusedAndTheStateStaysAsItWas() throws {
            let live = try newDatabaseFile("restore-newer-live")
            let storage = storageOver(live)
            try save(storage, try passage("p1", "Псалом 23"))

            let backup = try newDatabaseFile("restore-newer-backup")
            let newer = Schema(AppSchema.schema.migrations + [Migration("CREATE TABLE future_part (id TEXT PRIMARY KEY NOT NULL)")])
            try Database.open(backup, schema: newer).close()

            guard case .failure(let error) = restore(storage, backup) else { return XCTFail("a newer backup was taken") }
            guard case .newer = error as? DatabaseError else { return XCTFail("refused as newer, got \(error)") }
            XCTAssertEqual(["p1 Псалом 23"], try texts(storage))
            XCTAssertFalse(FileManager.default.fileExists(atPath: Storage.beforeRestoreFile(live).path))
        }

        func testABackupReplacesALiveDatabaseThatCannotBeOpened() throws {
            let live = try newDatabaseFile("restore-damaged-live")
            try String(repeating: "This is not a database. ", count: 40).write(to: live, atomically: false, encoding: .utf8)
            let storage = storageOver(live)

            let backup = try newDatabaseFile("restore-damaged-backup")
            let db = try Database.open(backup, schema: AppSchema.schema)
            try Storage.Parts(db, clock: { 1 }).passages.save(try passage("p2", "Псалом 24"))
            db.close()

            XCTAssertTrue(isSuccess(restore(storage, backup)))
            XCTAssertEqual(["p2 Псалом 24"], try texts(storage))
        }

        func testAFileThatIsNotADatabaseIsRefusedAndTheStateStaysAsItWas() throws {
            let live = try newDatabaseFile("restore-garbage-live")
            let storage = storageOver(live)
            try save(storage, try passage("p1", "Псалом 23"))

            let backup = try newDatabaseFile("restore-garbage-backup")
            try String(repeating: "This is not a database. ", count: 40).write(to: backup, atomically: false, encoding: .utf8)

            XCTAssertFalse(isSuccess(restore(storage, backup)))
            XCTAssertEqual(["p1 Псалом 23"], try texts(storage))

            try Data().write(to: backup)
            XCTAssertFalse(isSuccess(restore(storage, backup)))
            XCTAssertEqual(["p1 Псалом 23"], try texts(storage))
        }
    }
#endif
