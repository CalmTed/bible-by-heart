#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// The finish screen's summary as read from the phone's storage, and the levels it takes.
    final class FinishSummarySqliteTest: XCTestCase {
        private func utc() throws -> TimeZone { try XCTUnwrap(TimeZone(identifier: "UTC")) }

        private let noon: Int64 = 20_000 * 86_400_000 + 12 * 3_600_000

        private func test(_ id: String, _ passageId: String, _ at: Int64, session: String = "s", wrongWords: [WrongWord] = [])
            -> HistoryEntry
        {
            HistoryEntry(
                id: id, createdAt: at, sessionId: session, passageId: passageId, level: .l10,
                tries: [TestTry(startedAt: at - 30_000, finishedAt: at)], question: TestQuestion(),
                errorCount: wrongWords.count, wrongWords: wrongWords
            )
        }

        /// A newcomer's first session: an ESV verse whose text the phone keeps, and a verse of its own text.
        private func firstSession(_ name: String) throws -> (SqlDatabase, Storage.Parts) {
            let db = try newAppDatabase(name)
            let parts = Storage.Parts(db, clock: { 1 })
            let john = try addr(43, 3, 16)
            try parts.passages.save(
                try Passage(id: "esv", updatedAt: 1, createdAt: 1, translationId: TranslationText.esv, address: john, text: ""))
            try parts.passageTexts.keep(TranslationText.esv, john, "For God so loved the world,")
            try parts.passages.save(
                try Passage(
                    id: "own", updatedAt: 1, createdAt: 1, translationId: nil, address: try addr(19, 23, 1), text: "The Lord is my shepherd"
                )
            )
            try parts.history.append(test("h1", "own", noon))
            try parts.history.append(test("h2", "esv", noon + 60_000, wrongWords: [WrongWord(index: 5, given: "earth")]))
            return (db, parts)
        }

        func testASessionIsReadWithItsWordsStreakAndFirstMilestone() throws {
            let (db, parts) = try firstSession("finish-first")
            defer { db.close() }
            let summary = try FinishSummary.load(parts, "s", .english, now: noon + 120_000, zone: try utc())
            XCTAssertEqual(["own", "esv"], summary.passages.map(\.id))
            XCTAssertEqual(["world"], summary.toRepeat.first?.slippedWords)
            XCTAssertEqual(Streak(1, today: true), summary.streak)
            XCTAssertEqual(60_000, summary.timeMs)
            XCTAssertEqual(.firstTraining, summary.milestone)
            XCTAssertTrue(summary.askNotifications)
        }

        func testOnceAskedOrWithRemindersOffNotificationsAreNotAskedAgain() throws {
            let (db, parts) = try firstSession("finish-asked")
            defer { db.close() }
            try parts.device.setNotificationsAskedAt(noon)
            XCTAssertFalse(try FinishSummary.load(parts, "s", .english, now: noon + 120_000, zone: try utc()).askNotifications)
            try parts.settings.save(Settings(reminders: false))
            XCTAssertFalse(try FinishSummary.load(parts, "s", .english, now: noon + 120_000, zone: try utc()).askNotifications)
        }

        func testASecondSessionTheSameDayReachesNoFirstTraining() throws {
            let (db, parts) = try firstSession("finish-second")
            defer { db.close() }
            try parts.history.append(test("h3", "own", noon + 3_600_000, session: "later"))
            XCTAssertNil(try FinishSummary.load(parts, "later", .english, now: noon + 3_700_000, zone: try utc()).milestone)
            XCTAssertEqual(.firstTraining, try FinishSummary.load(parts, "s", .english, now: noon + 3_700_000, zone: try utc()).milestone)
        }

        func testTakingLevelsTrainsEachOfferedPassageAtItsEarnedLevelAndLeavesTheRest() throws {
            let (db, parts) = try firstSession("finish-take")
            defer { db.close() }
            var offered = try XCTUnwrap(try parts.passages.get("own"))
            offered.maxLevel = .two
            offered.levelUpAvailable = true
            try parts.passages.save(offered)
            try FinishSummary.takeLevels(parts, ["own", "esv", "gone"])
            let taken = try XCTUnwrap(try parts.passages.get("own"))
            XCTAssertEqual(.two, taken.level)
            XCTAssertFalse(taken.levelUpAvailable)
            XCTAssertEqual(.one, try parts.passages.get("esv")?.level)
            XCTAssertNil(try parts.passages.get("gone"))
        }
    }
#endif
