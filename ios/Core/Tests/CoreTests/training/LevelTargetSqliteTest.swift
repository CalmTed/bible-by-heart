#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// How far levels rise, through the stored state: a session's end, its finish screen and a choice there.
    final class LevelTargetSqliteTest: XCTestCase {
        private func started(_ name: String) throws -> (SqlDatabase, Storage.Parts) {
            let db = try newAppDatabase(name)
            let parts = Storage.Parts(db, clock: { 1 })
            try parts.passages.save(
                try Passage(
                    id: "p", updatedAt: 1, createdAt: 1, translationId: nil, address: try addr(42, 3, 16),
                    text: "For God so loved the world"
                ))
            return (db, parts)
        }

        private func finish(_ parts: Storage.Parts, _ session: String, now: Int64) throws -> FinishSummary {
            try FinishSummary.load(parts, session, .english, now: now, zone: try XCTUnwrap(TimeZone(identifier: "UTC")))
        }

        private func train(_ parts: Storage.Parts, _ session: String, at: Int64, _ level: TestLevel) throws -> FinishSummary {
            for i in 0..<TestRules.perfectRunToLevelUp {
                let done = at + Int64(i)
                let entry = HistoryEntry(
                    id: "\(session)\(i)", createdAt: done, sessionId: session, passageId: "p", level: level,
                    tries: [TestTry(startedAt: done - 1, finishedAt: done)], question: TestQuestion(), errorCount: 0
                )
                try TrainingResults.store(parts, .done(entry), now: done)
            }
            try TrainingResults.store(parts, .ended(passageIds: ["p"]), now: at + 10)
            return try finish(parts, session, now: at + 11)
        }

        func testTheFirstRiseAsksOnceAndLeftUnansweredThePassageStaysAtTheSecondLevel() throws {
            let (db, parts) = try started("target-unanswered")
            defer { db.close() }
            let first = try train(parts, "s1", at: 1_000, .l10)
            XCTAssertEqual([2], first.risen.map(\.level))
            XCTAssertTrue(first.askLevelTarget)
            XCTAssertTrue(try finish(parts, "s1", now: 1_500).askLevelTarget, "shown again on the way back")

            let second = try train(parts, "s2", at: 2_000, .l20)
            XCTAssertFalse(second.askLevelTarget)
            XCTAssertEqual([], second.offered + second.risen)
            XCTAssertEqual(.two, try parts.passages.get("p")?.level)
        }

        func testLevelsEarnedBeforeThereWasATargetKeepRisingAsFarAsTheyHad() throws {
            for highest in PassageLevel.allCases {
                let file = try newDatabaseFile("target-migrated-\(highest.number)")
                let older = try Database.open(file, schema: try XCTUnwrap(AppSchema.schema.upTo(12)))
                try older.execute(
                    "INSERT INTO passages (id, updated_at, created_at, book, start_chapter, start_verse, text, "
                        + "level, max_level, level_up_available, repeat_reminder_on, collapsed) "
                        + "VALUES ('p', 1, 1, 42, 3, 16, 'For God so loved the world', 1, \(highest.number), 0, 0, 0)"
                )
                older.close()
                let db = try Database.open(file, schema: AppSchema.schema)
                defer { db.close() }
                XCTAssertEqual(LevelTarget.reaching(highest), try Storage.Parts(db, clock: { 1 }).settings.read().levelTarget)
            }
        }

        func testAHigherTargetChosenRaisesAPassageThatWaited() throws {
            let (db, parts) = try started("target-chosen")
            defer { db.close() }
            _ = try train(parts, "s1", at: 1_000, .l10)
            _ = try train(parts, "s2", at: 2_000, .l20)
            let choose = { (target: LevelTarget) in
                _ = try SettingsPage.change(parts) { settings in
                    var next = settings
                    next.levelTarget = target
                    return next
                }
            }
            try choose(.words)
            XCTAssertEqual(.three, try parts.passages.get("p")?.level)
            XCTAssertEqual([3], try finish(parts, "s2", now: 2_500).risen.map(\.level))
            try choose(.address)
            XCTAssertEqual(.three, try parts.passages.get("p")?.level, "a lower target takes nothing back")
        }
    }
#endif
