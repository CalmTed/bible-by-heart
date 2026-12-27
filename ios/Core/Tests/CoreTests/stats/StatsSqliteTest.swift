#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// The stats screen's, the calendar's and a day's summaries as they are read from the phone's storage.
    final class StatsSqliteTest: XCTestCase {
        private func kyiv() throws -> TimeZone { try LocalTimes.kyiv() }
        private func at(_ text: String) throws -> Int64 { try LocalTimes.at(text, try kyiv()) }

        /// Tuesday 8 December 2026, at noon.
        private func now() throws -> Int64 { try at("2026-12-08T12:00") }

        private func open(_ name: String) throws -> (SqlDatabase, Storage.Parts) {
            let db = try newAppDatabase(name)
            return (db, Storage.Parts(db, clock: { 1_000 }))
        }

        private func passage(_ id: String, _ address: Address, level: PassageLevel = .one, reached: [PassageLevel: Int64] = [:]) throws
            -> Passage
        {
            try Passage(
                id: id, updatedAt: 0, createdAt: 500, translationId: "kjv", address: address, text: "For God so loved the world",
                level: level, levelReachedAt: reached
            )
        }

        private func test(_ passageId: String, _ finishedAt: Int64, session: String = "s", slips: [Int] = []) -> HistoryEntry {
            HistoryEntry(
                id: "h\(passageId)\(finishedAt)", createdAt: finishedAt, sessionId: session, passageId: passageId, level: .l10,
                tries: [TestTry(startedAt: finishedAt - 60_000, finishedAt: finishedAt)], question: TestQuestion(),
                errorCount: slips.count, wrongWords: slips.map { WrongWord(index: $0, given: "x") }
            )
        }

        func testTheStatsCountLevelsDaysRecordsAndThePassagesToRepeat() throws {
            let (db, parts) = try open("stats-summary")
            defer { db.close() }
            try parts.passages.save(
                try passage("john", try addr(42, 3, 16, 3, 18), level: .two, reached: [.two: try at("2026-12-07T10:00")]))
            try parts.passages.save(try passage("gone", try addr(19, 23, 1)))
            try parts.history.append(test("john", try at("2026-12-07T09:00"), session: "a"))
            try parts.history.append(test("john", try at("2026-12-08T09:00"), session: "b", slips: [3]))
            try parts.history.append(test("gone", try at("2026-12-08T09:05"), session: "b", slips: [0]))
            XCTAssertTrue(try parts.passages.delete("gone"))
            let summary = try StatsSummary.load(parts, .english, now: try now(), zone: try kyiv())
            XCTAssertEqual(try LocalTimes.date("2026-12-08"), summary.today)
            XCTAssertEqual(PassageCount(1, 3), summary.byLevel[.two])
            XCTAssertEqual(PassageCount(0, 0), summary.byLevel[.one])
            XCTAssertEqual(2, summary.days.inARow)
            XCTAssertEqual(3 + 1, summary.days.recent.last?.total)
            XCTAssertEqual(2, summary.totals.sessions)
            let john = TranslationNames.title(try addr(42, 3, 16, 3, 18), "kjv", .english)
            XCTAssertEqual([john], summary.records.recentLevelUps.map(\.name))
            XCTAssertEqual([john], summary.repeatPassages.map(\.address))
            XCTAssertEqual(["loved"], summary.repeatPassages.first?.slippedWords)
        }

        func testTheCalendarAndADayAreReadWithDeletedPassagesStillCounted() throws {
            let (db, parts) = try open("stats-calendar")
            defer { db.close() }
            try parts.passages.save(try passage("john", try addr(42, 3, 16, 3, 18)))
            try parts.passages.save(try passage("gone", try addr(19, 23, 1)))
            try parts.history.append(test("john", try at("2026-11-20T09:00"), session: "a"))
            try parts.history.append(test("gone", try at("2026-12-03T09:00"), session: "b", slips: [1]))
            XCTAssertTrue(try parts.passages.delete("gone"))
            let calendar = try CalendarDays.load(parts, zone: try kyiv())
            XCTAssertEqual(
                MonthTotals(timeMs: 60_000, verses: 1, sessions: 1, daysTrained: 1),
                try calendar.totals(try YearMonth(year: 2026, month: 12))
            )
            XCTAssertEqual(
                try YearMonth(year: 2026, month: 11),
                CalendarScreen.neighbour(try YearMonth(year: 2026, month: 12), calendar.time, forward: false))
            let day = try DaySummary.load(parts, try LocalTimes.date("2026-12-03"), .english, now: try now(), zone: try kyiv())
            XCTAssertEqual([TranslationNames.title(try addr(19, 23, 1), "kjv", .english)], day.sessions.flatMap(\.tests).map(\.address))
            XCTAssertEqual(try LocalTimes.date("2026-11-20"), day.dayBefore)
            XCTAssertEqual([], day.toRepeat, "a deleted passage is not offered to repeat")
        }
    }
#endif
