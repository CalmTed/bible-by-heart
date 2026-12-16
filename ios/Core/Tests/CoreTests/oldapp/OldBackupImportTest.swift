#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import Foundation
    import XCTest

    /// Restoring a backup file the old app exported over the state, on real sqlite.
    final class OldBackupImportTest: XCTestCase {
        private let now: Int64 = 1_800_000_000_000

        private func passage(_ id: String, _ text: String) throws -> Passage {
            try Passage(
                id: id, updatedAt: 1, createdAt: 1, translationId: "ukr-turk",
                address: try Address(book: 42, startChapter: 3, startVerse: 16), text: text
            )
        }

        private func storageOver(_ file: URL) -> Storage {
            let now = self.now
            return Storage(file: file, executor: inlineExecutor, clock: { now }, open: openSqlite)
        }

        private func restore(_ storage: Storage, _ content: String) -> Result<Void, any Error>? {
            answer { OldBackupImport.restore(storage, content: content, now: now, onResult: $0) }
        }

        private func texts(_ storage: Storage) throws -> [String] {
            try read(storage) { parts in try parts.passages.all().map(\.text).sorted() }
        }

        /// The old app's backup envelope, as it writes the file.
        private func envelope(_ state: String, version: String = "0.1.1") -> String {
            "{\"app\": \"bible-by-heart\", \"exportedAt\": \(now), \"stateVersion\": \"\(version)\", \"state\": \(state)}"
        }

        private let oldTexts = ["", "На початку"].sorted()

        private func failed(_ result: Result<Void, any Error>?) -> (any Error)? {
            guard let result else { return FixtureError("no answer") }
            if case .failure(let error) = result { return error }
            return nil
        }

        func testAnEnvelopeFromTheOldAppReplacesTheStateWithItsRecords() throws {
            let live = try newDatabaseFile("old-backup-live")
            let storage = storageOver(live)
            let kept = try passage("p1", "Псалом 23")
            _ = try read(storage) { try $0.passages.save(kept) }

            try XCTUnwrap(restore(storage, envelope(OldSampleState.json))).get()

            XCTAssertEqual(oldTexts, try texts(storage))
            XCTAssertEqual(1, try read(storage) { try $0.passages.all().filter { $0.translationId == nil }.count })
            XCTAssertEqual(2, try read(storage) { try $0.history.all().count })
            // The old app's own data is marked as moved, so a start does not move it over this state.
            XCTAssertEqual(now, try read(storage) { try $0.device.oldAppMovedAt() })
            XCTAssertFalse(FileManager.default.fileExists(atPath: live.path + ".restore"))
        }

        func testABareStateFromAnOlderVersionIsConvertedForward() throws {
            let storage = storageOver(try newDatabaseFile("old-backup-older"))
            let older = OldSampleState.json.with(#""version": "0.1.1""#, #""version": "0.1.0""#)

            try XCTUnwrap(restore(storage, older)).get()

            XCTAssertEqual(oldTexts, try texts(storage))
        }

        func testAStateThatCannotBeConvertedLeavesTheStateAsItWas() throws {
            let live = try newDatabaseFile("old-backup-unconvertible")
            let storage = storageOver(live)
            let kept = try passage("p1", "Псалом 23")
            _ = try read(storage) { try $0.passages.save(kept) }

            let broken = OldSampleState.json.with(#""l": 50"#, #""l": 99"#)
            let error = failed(restore(storage, envelope(broken)))
            XCTAssertTrue(error is OldStateException, "refused, got \(String(describing: error))")

            XCTAssertEqual(["Псалом 23"], try texts(storage))
            XCTAssertFalse(FileManager.default.fileExists(atPath: Storage.beforeRestoreFile(live).path))
        }

        func testAFileThatIsNotAStateLeavesTheStateAsItWas() throws {
            let storage = storageOver(try newDatabaseFile("old-backup-garbage"))
            let kept = try passage("p1", "Псалом 23")
            _ = try read(storage) { try $0.passages.save(kept) }

            XCTAssertNotNil(failed(restore(storage, "not json")))
            XCTAssertNotNil(failed(restore(storage, "[1, 2, 3]")))
            XCTAssertNotNil(failed(restore(storage, #"{"app": "bible-by-heart", "state": "text"}"#)))

            XCTAssertEqual(["Псалом 23"], try texts(storage))
        }
    }
#endif
