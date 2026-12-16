#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import Foundation
    import XCTest

    /// Restoring a backup file the person picked.
    final class BackupRestoreTest: XCTestCase {
        private func storageOver(_ name: String) throws -> Storage {
            Storage(file: try newDatabaseFile(name), executor: inlineExecutor, clock: { 1 }, open: openSqlite)
        }

        private func passage(_ id: String, _ text: String) throws -> Passage {
            try Passage(
                id: id, updatedAt: 1, createdAt: 1, translationId: "ukr-turk",
                address: try Address(book: 42, startChapter: 3, startVerse: 16), text: text
            )
        }

        private func save(_ storage: Storage, _ passage: Passage) throws {
            _ = try read(storage) { try $0.passages.save(passage) }
        }

        private func texts(_ storage: Storage) throws -> [String] {
            try read(storage) { parts in try parts.passages.all().map { "\($0.id) \($0.text)" } }
        }

        private func restore(_ storage: Storage, _ source: URL, caches: URL) -> Result<Void, any Error>? {
            answer {
                BackupRestore.start(storage, source: source, caches: caches, now: 1_800_000_000_000, executor: inlineExecutor, onResult: $0)
            }
        }

        func testAPickedDatabaseReplacesTheStateAndItsCopyIsRemoved() throws {
            let storage = try storageOver("pick-live")
            try save(storage, try passage("p1", "Псалом 23"))
            let picked = try newDatabaseFile("pick-backup")
            let db = try Database.open(picked, schema: AppSchema.schema)
            _ = try Storage.Parts(db, clock: { 1 }).passages.save(try passage("p2", "Псалом 24"))
            db.close()
            let caches = try newFolder("pick-caches")

            try XCTUnwrap(restore(storage, picked, caches: caches)).get()

            XCTAssertEqual(["p2 Псалом 24"], try texts(storage))
            XCTAssertFalse(FileManager.default.fileExists(atPath: caches.appendingPathComponent(BackupRestore.copyName).path))
            XCTAssertTrue(FileManager.default.fileExists(atPath: picked.path))
        }

        func testAPickedFileTheOldAppExportedReplacesTheStateWithItsRecords() throws {
            let storage = try storageOver("pick-old-live")
            try save(storage, try passage("p1", "Псалом 23"))
            let picked = try newFolder("pick-old").appendingPathComponent("backup.bbhbackup")
            try Data("{\"app\": \"bible-by-heart\", \"state\": \(OldSampleState.json)}".utf8).write(to: picked)
            let caches = try newFolder("pick-old-caches")

            try XCTUnwrap(restore(storage, picked, caches: caches)).get()

            XCTAssertEqual(2, try read(storage) { try $0.passages.all().count })
            XCTAssertFalse(try texts(storage).contains("p1 Псалом 23"))
            XCTAssertFalse(FileManager.default.fileExists(atPath: caches.appendingPathComponent(BackupRestore.copyName).path))
        }

        func testAPickedFileThatIsNotADatabaseIsRefusedAndTheStateStaysAsItWas() throws {
            let storage = try storageOver("pick-text-live")
            try save(storage, try passage("p1", "Псалом 23"))
            let picked = try newFolder("pick-text").appendingPathComponent("notes.txt")
            try Data("Псалом 24".utf8).write(to: picked)
            let caches = try newFolder("pick-text-caches")

            XCTAssertThrowsError(try XCTUnwrap(restore(storage, picked, caches: caches)).get())

            XCTAssertEqual(["p1 Псалом 23"], try texts(storage))
            XCTAssertFalse(FileManager.default.fileExists(atPath: caches.appendingPathComponent(BackupRestore.copyName).path))
        }

        func testAFileThatCannotBeReadIsRefusedAndTheStateStaysAsItWas() throws {
            let storage = try storageOver("pick-missing-live")
            try save(storage, try passage("p1", "Псалом 23"))
            let missing = try newFolder("pick-missing").appendingPathComponent("gone.db")

            XCTAssertThrowsError(try XCTUnwrap(restore(storage, missing, caches: try newFolder("pick-missing-caches"))).get())

            XCTAssertEqual(["p1 Псалом 23"], try texts(storage))
        }
    }
#endif
