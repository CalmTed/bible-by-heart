#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import Foundation
    import XCTest

    /// The backup file made from the phone's own database.
    final class BackupExportTest: XCTestCase {
        private func passage(_ id: String, _ text: String) throws -> Passage {
            try Passage(
                id: id, updatedAt: 1, createdAt: 1, translationId: "ukr-turk",
                address: try Address(book: 42, startChapter: 3, startVerse: 16), text: text
            )
        }

        func testTheBackupFileReadsBackAsTheWholeDatabaseAtItsVersion() throws {
            let db = try newAppDatabase("backup-export")
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { 1 })
            _ = try parts.passages.save(try passage("p1", "Бо так полюбив Бог світ"))
            let folder = BackupFile.folder(in: try newFolder("backup-export-caches"))

            let made = try BackupExport.write(parts, folder: folder)

            XCTAssertEqual(BackupFile.name, made.lastPathComponent)
            let copy = try SqliteDatabase(made)
            defer { copy.close() }
            XCTAssertEqual(AppSchema.schema.version, try copy.version())
            XCTAssertEqual([["p1", "Бо так полюбив Бог світ"]], try rows(copy, "SELECT id, text FROM passages", columns: ["id", "text"]))
            XCTAssertFalse(FileManager.default.fileExists(atPath: folder.appendingPathComponent(BackupFile.name + ".tmp").path))
        }

        func testALaterBackupReplacesTheEarlierOneWithTheRecordsOfNow() throws {
            let db = try newAppDatabase("backup-replace")
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { 1 })
            let folder = BackupFile.folder(in: try newFolder("backup-replace-caches"))
            _ = try parts.passages.save(try passage("p1", "Псалом 23"))
            _ = try BackupExport.write(parts, folder: folder)
            _ = try parts.passages.save(try passage("p2", "Псалом 24"))

            let made = try BackupExport.write(parts, folder: folder)

            let copy = try SqliteDatabase(made)
            defer { copy.close() }
            XCTAssertEqual([["p1"], ["p2"]], try rows(copy, "SELECT id FROM passages ORDER BY id", columns: ["id"]))
        }

        func testStartHandsTheBackupFileToItsCallerAndAFailureToo() throws {
            let storage = Storage(file: try newDatabaseFile("backup-start"), executor: inlineExecutor, clock: { 1 }, open: openSqlite)
            let folder = BackupFile.folder(in: try newFolder("backup-start-caches"))
            let made = ResultBox<URL>()
            BackupExport.start(storage, folder: folder) { made.result = $0 }
            XCTAssertEqual(folder.appendingPathComponent(BackupFile.name), try made.get())

            // A file where the folder should be: the copy cannot be written.
            let blocked = try newFolder("backup-start-blocked").appendingPathComponent("taken")
            try Data("not a folder".utf8).write(to: blocked)
            let failed = ResultBox<URL>()
            BackupExport.start(storage, folder: blocked) { failed.result = $0 }
            XCTAssertThrowsError(try failed.get())
        }
    }
#endif
