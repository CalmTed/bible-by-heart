#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import Foundation
    import XCTest

    /// A backup made by either app restores here with every record of `BackupSample`; this app's
    /// backup is kept in `fixtures/` for the Android app's device tests.
    final class BackupAcrossPlatformsTest: XCTestCase {
        /// Restores `backup` over a new storage and asserts it then holds the sample.
        private func assertRestoresTheSample(_ backup: URL, _ name: String) throws {
            let storage = Storage(file: try newDatabaseFile(name), executor: inlineExecutor, clock: { BackupSample.now }, open: openSqlite)
            try XCTUnwrap(answer { storage.restore(backup, onResult: $0) }).get()
            try read(storage) { parts in try BackupSample.assertHeld(by: parts) }
        }

        /// This app's backup of the sample, made by its own export.
        private func exportTheSample(_ name: String) throws -> URL {
            let db = try newAppDatabase(name)
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { BackupSample.now })
            try BackupSample.write(parts)
            return try BackupExport.write(parts, folder: try newFolder("\(name)-export"))
        }

        func testTheAndroidAppsBackupOfTheSampleRestoresWithEveryRecord() throws {
            try assertRestoresTheSample(Fixtures.folder.appendingPathComponent(BackupSample.androidFile), "backup-android")
        }

        func testThisAppsBackupOfTheSampleRestoresWithEveryRecord() throws {
            try assertRestoresTheSample(try exportTheSample("backup-sample"), "backup-sample-live")
        }

        /// Writes `fixtures/backup-ios.db` when it is missing or older than the schema; an older one
        /// is left in place until then, as a restore takes older versions too.
        func testThisAppsBackupIsInTheFixturesForTheAndroidApp() throws {
            let target = Fixtures.folder.appendingPathComponent(BackupSample.iosFile)
            if FileManager.default.fileExists(atPath: target.path) {
                let kept = try SqliteDatabase(target)
                let version = try kept.version()
                kept.close()
                if version >= AppSchema.schema.version { return try assertRestoresTheSample(target, "backup-ios") }
                try FileManager.default.removeItem(at: target)
            }
            try FileManager.default.copyItem(at: try exportTheSample("backup-ios-fixture"), to: target)
            try assertRestoresTheSample(target, "backup-ios")
        }
    }
#endif
