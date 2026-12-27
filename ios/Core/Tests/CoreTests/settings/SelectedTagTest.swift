#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import Foundation
    import XCTest

    /// The built-in tag «Selected», on real sqlite.
    final class SelectedTagTest: XCTestCase {
        private func open(_ name: String) throws -> (SqlDatabase, Storage.Parts) {
            let db = try newAppDatabase("selected-\(name)")
            return (db, Storage.Parts(db, clock: { 1_000 }))
        }

        func testTheFirstStartMakesTheTagAndSetsItAsTheSwipeTag() throws {
            let (db, parts) = try open("first")
            defer { db.close() }
            XCTAssertTrue(try SelectedTag.ensure(parts, name: "Selected", now: 5, newId: { "t1" }))
            XCTAssertEqual(["Selected"], try parts.tags.all().map(\.name))
            XCTAssertEqual("t1", try parts.settings.read().swipeTagId)
            XCTAssertEqual(5, try parts.device.selectedTagMadeAt())
        }

        func testALaterStartMakesNothing() throws {
            let (db, parts) = try open("later")
            defer { db.close() }
            try SelectedTag.ensure(parts, name: "Selected", now: 5, newId: { "t1" })
            XCTAssertFalse(try SelectedTag.ensure(parts, name: "Обране", now: 6, newId: { "t2" }))
            XCTAssertEqual(["t1"], try parts.tags.all().map(\.id))
        }

        func testASwipeTagAlreadySetIsKept() throws {
            let (db, parts) = try open("kept")
            defer { db.close() }
            var settings = try parts.settings.read()
            settings.swipeTagId = "own"
            try parts.settings.save(settings)
            try SelectedTag.ensure(parts, name: "Selected", now: 5, newId: { "t1" })
            XCTAssertEqual("own", try parts.settings.read().swipeTagId)
        }
    }
#endif
