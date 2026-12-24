import Core
import Foundation
import XCTest

/// Which days and numbers a phone sends, held to Android's, and sending them.
final class AnonymousStatisticsTest: XCTestCase {
    private func date(_ testCase: JsonValue, _ key: String) throws -> LocalDate {
        try XCTUnwrap(LocalDate.parse(try testCase.string(key)))
    }

    func testTheDaysAndTheirNumbersAreAndroids() throws {
        for testCase in try Fixtures.cases("statistics-days") {
            let from = try date(testCase, "from")
            let today = try date(testCase, "today")
            guard let body = testCase["body"] else {
                XCTAssertEqual(try date(testCase, "first"), AnonymousStatistics.firstDay(from: from, today: today))
                continue
            }
            let tests = try testCase.array("tests").map { test in
                let at = try test.int64("at")
                return HistoryEntry(
                    id: "\(at)", createdAt: at, sessionId: try test.string("session"), passageId: "p", level: .l10,
                    tries: [TestTry(startedAt: at - 1, finishedAt: at)], question: TestQuestion(), errorCount: 0)
            }
            let passages = try testCase.array("passages").map { learned in
                var reached: [PassageLevel: Int64] = [:]
                for level in PassageLevel.allCases {
                    if let at = learned["reached"]?["\(level.number)"] { reached[level] = try at.integer() }
                }
                return try Passage(
                    id: "p", updatedAt: 1, deleted: try learned.bool("deleted"), joinedInto: try learned.bool("joined") ? "q" : nil,
                    createdAt: 1, translationId: nil, address: try Address(book: 42, startChapter: 3, startVerse: 16),
                    text: "For God so loved the world", levelReachedAt: reached)
            }
            let target = try XCTUnwrap(PassageLevel.of(try testCase.int("target")))
            let days = AnonymousStatistics.days(tests: tests, passages: passages, target: target, from: from, today: today)
            XCTAssertEqual(body, AnonymousStatistics.body(days), "\(from) to \(today), target \(target)")
        }
    }

    private func send(_ answer: ServerAnswer, health: ServerAnswer = ServerAnswer(200, "OK")) -> (Bool, FakeServer) {
        let server = FakeServer()
        server.speaks()
        server[.healthcheck] = health
        server[.statisticsAdd] = answer
        let day = AnonymousStatistics.Day(day: LocalDate(epochDay: 20_810), tests: 12, trainings: 2, reached: 1)
        return (AnonymousStatistics.send(testClient(server), [day]), server)
    }

    func testTheDaysGoWithNoAccount() throws {
        let (sent, server) = send(ServerAnswer(200, "{}"))
        XCTAssertTrue(sent)
        let call = try XCTUnwrap(server.sent.last)
        XCTAssertEqual("POST", call.method)
        XCTAssertNil(call.headers["Authorization"])
    }

    func testOfflineNothingIsSentAndTheDaysWait() {
        let (sent, server) = send(ServerAnswer(200, "{}"), health: ServerAnswer(0, failure: "offline"))
        XCTAssertFalse(sent)
        XCTAssertEqual(0, server.calls(.statisticsAdd))
    }

    func testALostAnswerCountsAsSentSoNoDayIsCountedTwice() {
        XCTAssertTrue(send(ServerAnswer(0, failure: "no answer")).0)
    }

    func testAServerThatDidNotCountThemLetsTheDaysWait() {
        for status in [404, 429, 500, 503] { XCTAssertFalse(send(ServerAnswer(status, "later")).0, "\(status)") }
    }

    func testDaysTheServerCanNeverTakeAreNotSentAgain() {
        XCTAssertTrue(send(ServerAnswer(400, "day is not one of the last days")).0)
    }
}

#if canImport(SQLite3) || canImport(WinSQLite3)
    /// Which days the phone still has to send, as it keeps them.
    final class AnonymousStatisticsSqliteTest: XCTestCase {
        private func on(_ name: String, _ work: (Storage.Parts) throws -> Void) throws {
            let db = try newAppDatabase(name)
            defer { db.close() }
            try work(Storage.Parts(db, clock: { 1 }))
        }

        /// The `hour` of the `day` of December 2026, UTC.
        private func at(_ day: Int, _ hour: Int = 12) throws -> Int64 {
            try LocalDate(year: 2026, month: 12, day: day).start(in: .gmt) + Int64(hour) * 3_600_000
        }

        private func test(_ parts: Storage.Parts, _ at: Int64) throws {
            try parts.history.append(
                HistoryEntry(
                    id: "t\(at)", createdAt: at, sessionId: "s\(at)", passageId: "p", level: .l10,
                    tries: [TestTry(startedAt: at - 1, finishedAt: at)], question: TestQuestion(), errorCount: 0))
        }

        private func due(_ parts: Storage.Parts, _ now: Int64) throws -> [Int]? {
            try AnonymousStatistics.take(parts, now: now)?.days.map(\.day.day)
        }

        func testOffAtFirstNothingIsDue() throws {
            try on("statistics-off") { parts in
                try test(parts, try at(20))
                XCTAssertFalse(try AnonymousStatistics.isOn(parts))
                XCTAssertNil(try due(parts, try at(22)))
            }
        }

        func testTurnedOnADayGoesOnceWhenItIsOverAndNoDayBefore() throws {
            try on("statistics-on") { parts in
                for day in 19...22 { try test(parts, try at(day)) }
                try AnonymousStatistics.turn(parts, on: true, now: try at(20))
                XCTAssertNil(try due(parts, try at(20, 23)), "the day is not over")
                XCTAssertEqual([20, 21], try due(parts, try at(22)))
                XCTAssertNil(try due(parts, try at(22, 23)), "sent already")
                try AnonymousStatistics.turn(parts, on: true, now: try at(23))
                XCTAssertEqual([22], try due(parts, try at(23)), "on already, so nothing is skipped")
                try AnonymousStatistics.turn(parts, on: false, now: try at(23))
                try test(parts, try at(23))
                XCTAssertNil(try due(parts, try at(24)))
            }
        }

        func testDaysThatCouldNotGoWaitForTheNextTryUnlessTurnedOffMeanwhile() throws {
            try on("statistics-back") { parts in
                try test(parts, try at(20))
                try AnonymousStatistics.turn(parts, on: true, now: try at(20))
                let taken = try XCTUnwrap(try AnonymousStatistics.take(parts, now: try at(21)))
                try AnonymousStatistics.giveBack(parts, taken)
                XCTAssertEqual([20], try due(parts, try at(21)))
                try AnonymousStatistics.turn(parts, on: false, now: try at(21))
                try AnonymousStatistics.giveBack(parts, taken)
                XCTAssertFalse(try AnonymousStatistics.isOn(parts))
            }
        }

        func testNoDayOfSyncIsSentAlsoOnceSyncIsOffAgain() throws {
            try on("statistics-sync") { parts in
                for day in 20...23 { try test(parts, try at(day)) }
                try AnonymousStatistics.turn(parts, on: true, now: try at(20))
                try parts.device.setSyncChoice(.on)
                XCTAssertNil(try due(parts, try at(22)))
                XCTAssertTrue(try AnonymousStatistics.isOn(parts), "the answer stays for when sync is off")
                try parts.device.setSyncChoice(.notNow)
                XCTAssertNil(try due(parts, try at(23)), "the account counts the day sync was on")
                XCTAssertEqual([23], try due(parts, try at(24)))
            }
        }

        func testAClockThatWasAheadStopsNothingOnceItIsRight() throws {
            try on("statistics-clock") { parts in
                try test(parts, try at(21))
                try AnonymousStatistics.turn(parts, on: true, now: try at(20) + 1_000 * 86_400_000)
                XCTAssertNil(try due(parts, try at(21)))
                XCTAssertEqual([21], try due(parts, try at(22)))
            }
        }

        func testARestoredBackupKeepsThisPhonesAnswerNotItsOwn() throws {
            let day = LocalDate(epochDay: 20_807)
            for (backed, own) in [(day, nil), (nil, day)] as [(LocalDate?, LocalDate?)] {
                let backup = try newDatabaseFile("statistics-backup")
                let db = try Database.open(backup, schema: AppSchema.schema)
                try Storage.Parts(db, clock: { 1 }).device.setStatisticsFrom(backed)
                db.close()
                let storage = Storage(
                    file: try newDatabaseFile("statistics-restore"), executor: inlineExecutor, clock: { 1 }, open: openSqlite)
                try storage.runHere { try $0.device.setStatisticsFrom(own) }
                storage.restore(backup) { restored in
                    if case .failure(let error) = restored { XCTFail("\(error)") }
                }
                XCTAssertEqual(own, try storage.runHere { try $0.device.statisticsFrom() })
            }
        }
    }
#endif
