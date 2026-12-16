#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// Home's summary as it is read from the phone's storage.
    final class HomeSummarySqliteTest: XCTestCase {
        private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }

        /// Monday 7 December 2026, in the morning.
        private func now() throws -> Int64 { try LocalTimes.at("2026-12-07T09:00", try kyiv()) }

        private func open(_ name: String) throws -> (SqlDatabase, Storage.Parts) {
            let db = try newAppDatabase(name)
            return (db, Storage.Parts(db, clock: { 1_000 }))
        }

        private func passage(_ id: String, _ address: Address) throws -> Passage {
            try Passage(id: id, updatedAt: 0, createdAt: 500, translationId: "kjv", address: address, text: "For God so loved")
        }

        private func test(_ passageId: String, _ finishedAt: Int64) -> HistoryEntry {
            HistoryEntry(
                id: "h\(passageId)\(finishedAt)", createdAt: finishedAt, sessionId: "s", passageId: passageId, level: .l10,
                tries: [TestTry(startedAt: finishedAt - 1000, finishedAt: finishedAt)], question: TestQuestion(), errorCount: 0
            )
        }

        func testTheWeekCountsTheVersesOfDeletedPassagesToo() throws {
            let (db, parts) = try open("home-week")
            defer { db.close() }
            try parts.passages.save(try passage("kept", try addr(42, 3, 16, 3, 18)))
            try parts.passages.save(try passage("gone", try addr(19, 23, 1)))
            try parts.history.append(test("kept", try now() - 60_000))
            try parts.history.append(test("gone", try now() - 50_000))
            XCTAssertTrue(try parts.passages.delete("gone"))
            let week = try HomeSummary.load(parts, now: try now(), zone: try kyiv()).week
            XCTAssertEqual(.verses, week?.metric)
            XCTAssertEqual(try LocalTimes.date("2026-12-07"), week?.today)
            XCTAssertEqual([4, 0, 0, 0, 0, 0, 0], week?.days.map(\.total))
        }

        func testAnUnreadablePassageLeavesOutOnlyTheWeek() throws {
            let (db, parts) = try open("home-week-damaged")
            defer { db.close() }
            try parts.passages.save(try passage("p1", try addr(42, 3, 16)))
            try parts.history.append(test("p1", try now() - 60_000))
            try db.execute("UPDATE passages SET level = 9")
            XCTAssertTrue(try parts.passages.delete("p1"), "a damaged record can still be deleted")
            let home = try HomeSummary.load(parts, now: try now(), zone: try kyiv())
            XCTAssertNil(home.week)
            XCTAssertTrue(home.streak.today)
        }

        func testTrainModesAreListedOnlyWhenMoreThanOneIsTurnedOn() throws {
            let (db, parts) = try open("home-modes")
            defer { db.close() }
            try parts.passages.save(try passage("p1", try addr(42, 3, 16)))
            try parts.trainModes.save(TrainMode(id: "m1", updatedAt: 1, name: "Daily"))
            try parts.trainModes.save(TrainMode(id: "m2", updatedAt: 1, name: "Off", enabled: false))
            XCTAssertFalse(try HomeSummary.load(parts, now: try now(), zone: try kyiv()).choosesTrainMode)
            try parts.trainModes.save(TrainMode(id: "m3", updatedAt: 1, name: "Psalms", translationId: "ukr-ogi"))
            let home = try HomeSummary.load(parts, now: try now(), zone: try kyiv())
            XCTAssertEqual(
                [HomeTrainMode(id: "m1", name: "Daily", passages: 1), HomeTrainMode(id: "m3", name: "Psalms", passages: 0)], home.trainModes
            )
            try HomeSummary.chooseTrainMode(parts, "m3")
            XCTAssertEqual("m3", try HomeSummary.load(parts, now: try now(), zone: try kyiv()).activeTrainModeId)
        }

        func testTodaysFirstTrainingIsTheMilestoneAndHapticsFollowTheSettings() throws {
            let (db, parts) = try open("home-milestone")
            defer { db.close() }
            try parts.passages.save(try passage("p1", try addr(42, 3, 16)))
            XCTAssertNil(try HomeSummary.load(parts, now: try now(), zone: try kyiv()).milestone)
            try parts.history.append(test("p1", try now() - 60_000))
            try parts.settings.save(Settings(haptics: false))
            let home = try HomeSummary.load(parts, now: try now(), zone: try kyiv())
            XCTAssertEqual(.firstTraining, home.milestone)
            XCTAssertFalse(home.haptics)
            XCTAssertTrue(home.hasPassages)
        }
    }
#endif
