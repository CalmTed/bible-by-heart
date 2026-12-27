#if canImport(SQLite3) || canImport(WinSQLite3)
    @testable import Core
    import Foundation
    import XCTest

    /// Where a fresh start opens, on real sqlite; the old app's move itself is in `OldAppMoveTest`.
    final class StartRouteTest: XCTestCase {
        private func open(_ name: String) throws -> (SqlDatabase, Storage.Parts) {
            let db = try newAppDatabase("route-\(name)")
            return (db, Storage.Parts(db, clock: { 1_000 }))
        }

        func testSavedPassagesOpenHome() throws {
            let (db, parts) = try open("passages")
            defer { db.close() }
            _ = try parts.passages.save(
                try Passage(
                    id: "p1", updatedAt: 0, createdAt: 0, translationId: "kjv",
                    address: try Address(book: 43, startChapter: 3, startVerse: 16), text: "For God"
                )
            )
            XCTAssertEqual(.home, try StartRoute.find(parts, oldFolders: [], now: 5))
        }

        func testACopyNoteNotGoneOnFromComesBackUntilSeen() throws {
            let (db, parts) = try open("copy")
            defer { db.close() }
            try parts.device.setOldAppMovedAt(1)
            try parts.device.setOldAppCopiedAt(2)
            XCTAssertEqual(.movedFromCopy(copiedAt: 2, reason: ""), try StartRoute.find(parts, oldFolders: [], now: 5))
            try parts.device.setCopyNoteSeenAt(3)
            XCTAssertEqual(.onboarding, try StartRoute.find(parts, oldFolders: [], now: 5))
        }

        func testAMissedMovesReasonIsCutToTheLongestKept() throws {
            let (db, parts) = try open("long")
            defer { db.close() }
            let long = String(repeating: "x", count: StartRoute.maxReason * 2)
            try db.execute("CREATE TRIGGER refuse_history BEFORE INSERT ON history BEGIN SELECT RAISE(ABORT, '\(long)'); END")
            let folder = try writeOldFolder("route-old-long", values: ["data": "{\"rawData\":\(OldSampleState.json)}"])
            let route = try StartRoute.find(parts, oldFolders: [folder], now: 5)
            guard case .moveMissed(let reason) = route else { return XCTFail("\(route)") }
            XCTAssertEqual(StartRoute.maxReason, reason.count)
        }
    }
#endif
