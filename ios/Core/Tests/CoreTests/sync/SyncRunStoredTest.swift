#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// Two phones of one account syncing through the run, each on its own sqlite, over a fake server.
    final class SyncRunStoredTest: XCTestCase {
        private final class Clock: @unchecked Sendable { var now: Int64 = 1_800_000_000_000 }

        private let server = FakeSyncServer(pageSize: 2)
        private let clock = Clock()

        private func phone(_ name: String) throws -> Storage {
            let clock = clock
            return Storage(file: try newDatabaseFile(name), executor: inlineExecutor, clock: { clock.now }, open: openSqlite)
        }

        @discardableResult
        private func sync(_ storage: Storage, _ exchange: ((SyncAsk) -> SyncAnswer)? = nil) throws -> AccountResult<Bool> {
            clock.now += 60_000
            let server = server
            let clock = clock
            return try SyncRun(
                phone: SyncStoredPhone(storage: storage, account: "account-1"),
                exchange: { .done(exchange?($0) ?? server.exchange($0)) },
                clock: { clock.now }
            ).run()
        }

        private func passage(
            _ id: String, translation: String = "kjv", text: String = "For God so loved the world", tagIds: [String] = [],
            ownText: Bool = false,
            level: PassageLevel = .one
        ) throws -> Passage {
            try Passage(
                id: id, updatedAt: clock.now, createdAt: clock.now, translationId: translation,
                address: try Address(book: 43, startChapter: 3, startVerse: 16), text: text, tagIds: tagIds, level: level, maxLevel: level,
                ownText: ownText
            )
        }

        private func test(_ id: String, _ passageId: String) -> HistoryEntry {
            HistoryEntry(
                id: id, createdAt: clock.now, sessionId: "s-\(id)", passageId: passageId, level: .l10,
                tries: [TestTry(startedAt: clock.now - 1000, finishedAt: clock.now)], question: TestQuestion(), errorCount: 0
            )
        }

        func testANewPhonesOwnSelectedTagBuiltInModeAndSettingsGiveWayToTheAccounts() throws {
            let first = try phone("sync-run-first")
            let p1 = try passage("p1", tagIds: ["a-selected"])
            let t1 = test("t1", "p1")
            let now = clock.now
            try read(first) { parts in
                try SelectedTag.ensure(parts, name: "Selected", now: now) { "a-selected" }
                try parts.trainModes.save(
                    TrainMode(id: "a-mode", updatedAt: 0, name: "Default", builtIn: true, includeTagIds: ["a-selected"]))
                _ = try SettingsPage.change(parts) {
                    var s = $0
                    s.activeTrainModeId = "a-mode"
                    return s
                }
                try parts.passages.save(p1)
                try parts.history.append(t1)
            }
            XCTAssertEqual(try sync(first), .done(false))

            clock.now += 3_600_000
            let second = try phone("sync-run-second")
            let later = clock.now
            try read(second) { parts in
                try SelectedTag.ensure(parts, name: "Selected", now: later) { "b-selected" }
                try parts.trainModes.save(TrainMode(id: "b-mode", updatedAt: 0, name: "Default", builtIn: true, enabled: false))
                _ = try SettingsPage.change(parts) {
                    var s = $0
                    s.activeTrainModeId = "b-mode"
                    return s
                }
            }
            XCTAssertEqual(try sync(second), .done(true))

            try read(second) { parts in
                XCTAssertEqual(try parts.tags.all().map(\.id), ["a-selected"])
                XCTAssertEqual(try parts.tags.allWithDeleted().first { $0.id == "b-selected" }?.joinedInto, "a-selected")
                let modes = try parts.trainModes.all()
                XCTAssertEqual(modes.map(\.id), ["a-mode"])
                XCTAssertEqual(modes.first?.includeTagIds, ["a-selected"])
                XCTAssertEqual(modes.first?.enabled, true)
                let settings = try parts.settings.read()
                XCTAssertEqual(settings.swipeTagId, "a-selected")
                XCTAssertEqual(settings.activeTrainModeId, "a-mode")
                XCTAssertEqual(try parts.passages.all().map(\.id), ["p1"])
                XCTAssertEqual(try parts.history.all().map(\.id), ["t1"])
            }
            try sync(first)
            try read(first) { parts in
                XCTAssertEqual(try parts.tags.all().map(\.id), ["a-selected"])
                XCTAssertEqual(try parts.trainModes.all().map(\.id), ["a-mode"])
                XCTAssertEqual(try parts.settings.read().activeTrainModeId, "a-mode")
            }
        }

        func testAnEsvTextTypedByHandStaysWhileItsAddressStays() throws {
            let first = try phone("sync-run-esv-first")
            let typed = try passage("p1", translation: TranslationText.esv, text: "typed by hand", ownText: true)
            try read(first) { try $0.passages.save(typed) }
            try sync(first)
            XCTAssertTrue(try server.records(.records).values.allSatisfy { try !Json.encode(.object($0.json)).contains("typed by hand") })

            let second = try phone("sync-run-esv-second")
            try sync(second)
            let raised = try passage("p1", translation: TranslationText.esv, text: "", level: .two)
            try read(second) { parts in
                XCTAssertEqual(try parts.passages.get("p1")?.text, "")
                try parts.passages.save(raised)
            }
            try sync(second)
            try sync(first)

            try read(first) { parts in
                let passage = try parts.passages.get("p1")
                XCTAssertEqual(passage?.text, "typed by hand")
                XCTAssertEqual(passage?.level, .two)
            }
        }

        func testAChangeMadeOnThePhoneWhileTheAnswerCameIsJoinedNeverOverwritten() throws {
            let first = try phone("sync-run-meanwhile-first")
            let original = try passage("p1")
            try read(first) { try $0.passages.save(original) }
            try sync(first)
            let second = try phone("sync-run-meanwhile-second")
            try read(second) { try $0.tags.save(Tag(id: "church", updatedAt: 0, name: "Church")) }
            try sync(second)

            let mended = try passage("p1", text: "For God so loved")
            try read(first) { try $0.passages.save(mended) }
            try sync(first)
            var changed = false
            let server = server
            try sync(second) { ask in
                let answer = server.exchange(ask)
                // While the answer is on its way, nothing of the phone's storage is held: a screen stores a change.
                if case .newer = answer, !changed {
                    changed = true
                    _ = try? read(second) { parts in
                        if var passage = try parts.passages.get("p1") {
                            passage.tagIds = ["church"]
                            try parts.passages.save(passage)
                        }
                    }
                }
                return answer
            }

            XCTAssertTrue(changed)
            try read(second) { parts in
                let passage = try parts.passages.get("p1")
                XCTAssertEqual(passage?.text, "For God so loved")
                XCTAssertEqual(passage?.tagIds, ["church"])
            }
            XCTAssertEqual(server.records(.records)[SyncKey(part: .passages, id: "p1")]?.ids("tagIds"), ["church"])
        }

        func testABackupRestoredWhileASyncWaitsKeepsItsWin() throws {
            let phone = try phone("sync-run-restored")
            let original = try passage("p1")
            try read(phone) { try $0.passages.save(original) }
            try sync(phone)
            let raised = try passage("p1", level: .two)
            try read(phone) { try $0.passages.save(raised) }
            let server = server
            XCTAssertThrowsError(
                try sync(phone) { ask in
                    let answer = server.exchange(ask)
                    // A restore lands while the answer is on its way.
                    if case .taken = answer { _ = try? read(phone) { parts in try parts.sync.restored(over: try parts.sync.accounts()) } }
                    return answer
                })
            XCTAssertEqual(try read(phone) { try $0.sync.read(.records, account: "account-1").start }, .restoredBackup)
        }

        func testAValueOnlyANewerAppKnowsWaitsAsItsCopyAndIsNeverSentOver() throws {
            let stored = try phone("sync-run-newer-app")
            let p1 = try passage("p1")
            let t1 = test("t1", "p1")
            try read(stored) { parts in
                try parts.trainModes.save(TrainMode(id: "m", updatedAt: 0, name: "Mine"))
                try parts.passages.save(p1)
                try parts.history.append(t1)
            }
            try sync(stored)
            let key = SyncKey(part: .trainModes, id: "m")
            let mode = try XCTUnwrap(server.records(.records)[key])
            let newerMode = mode.with("order", .string("by-mood")).with("mood", .string("calm")).withUpdatedAt(clock.now + 1)
            server.sentByAnother(.records, newerMode)
            let newerTest = SyncForm.test(test("t2", "p1")).with("level", .integer(99))
            server.sentByAnother(.history, newerTest)

            XCTAssertEqual(try sync(stored), .done(false))
            try read(stored) { parts in
                XCTAssertEqual(.oldestTrained, try parts.trainModes.get("m")?.order)
                XCTAssertEqual(["t1"], try parts.history.all().map(\.id))
                XCTAssertTrue(
                    try parts.sync.read(.history, account: "account-1").copies[newerTest.key]?.record.same(newerTest) ?? false)
            }
            try read(stored) { parts in
                if var passage = try parts.passages.get("p1") {
                    passage.repeatEveryDays = 30
                    passage.repeatReminderOn = true
                    try parts.passages.save(passage)
                }
            }
            try sync(stored)
            XCTAssertTrue(server.records(.records)[key]?.same(newerMode) ?? false)

            // An update of the app reads the copy that waited: it is written on the phone.
            try read(stored) { parts in
                let before = try parts.sync.read(.records, account: "account-1")
                var copies = before.copies
                let mark = try XCTUnwrap(before.copies[key]).mark
                copies[key] = SyncCopy(
                    record: newerMode.with("order", .string(PassageOrder.oldestTrained.rawValue)).with("name", .string("Ours")),
                    mark: mark)
                try parts.sync.write(
                    account: "account-1", before: before,
                    after: SyncCopies(log: .records, after: before.after, copies: copies, start: before.start))
            }
            XCTAssertEqual(try sync(stored), .done(true))
            try read(stored) { parts in XCTAssertEqual("Ours", try parts.trainModes.get("m")?.name) }
        }

        /// `phone`, timing how long each of its calls holds the storage: a history page's join takes the
        /// time it is joined before the storage is held off.
        private final class Timed: SyncPhone {
            let phone: any SyncPhone
            var longestMs: Int64 = 0
            var longestCall = ""
            var historyJoins = 0

            init(_ phone: any SyncPhone) { self.phone = phone }

            private func timed<T>(_ call: String, asideMs: Int64 = 0, _ work: () throws -> T) rethrows -> T {
                let start = DispatchTime.now().uptimeNanoseconds
                defer {
                    let ms = Int64((DispatchTime.now().uptimeNanoseconds - start) / 1_000_000) - asideMs
                    if ms > longestMs { (longestMs, longestCall) = (ms, call) }
                }
                return try work()
            }

            func read(_ log: SyncLog) throws -> SyncSide { try timed("read \(log)") { try phone.read(log) } }

            func keep(before: SyncCopies, after: SyncCopies) throws {
                try timed("keep \(after.log)") { try phone.keep(before: before, after: after) }
            }

            func join(before: SyncCopies, pages: [SyncNewer], now: Int64) throws -> SyncCopies.Joined? {
                if before.log != .history {
                    return try timed("join \(before.log)") { try phone.join(before: before, pages: pages, now: now) }
                }
                historyJoins += 1
                let start = DispatchTime.now().uptimeNanoseconds
                _ = before.joined(pages, records: [], now: now)
                let asideMs = Int64((DispatchTime.now().uptimeNanoseconds - start) / 1_000_000)
                return try timed("join history after \(before.after)", asideMs: asideMs) {
                    try phone.join(before: before, pages: pages, now: now)
                }
            }
        }

        func testFiveYearsOfHistoryComePageByPageAndNoWriteHoldsTheStorageOverASecond() throws {
            let paged = FakeSyncServer(pageSize: 200)
            let days = 5 * 365
            let perDay = 15
            let passages = try (0..<275).map { try passage("p\($0)") }
            for passage in passages { paged.sentByAnother(.records, SyncForm.passage(passage, copy: nil)) }
            let start = clock.now - Int64(days) * 86_400_000
            for day in 0..<days {
                for n in 0..<perDay {
                    let at = start + Int64(day) * 86_400_000 + Int64(n) * 30_000
                    let entry = HistoryEntry(
                        id: "d\(day)-\(n)", createdAt: at, sessionId: "s-\(day)",
                        passageId: passages[(day * perDay + n) % passages.count].id,
                        level: .l10, tries: [TestTry(startedAt: at - 20_000, finishedAt: at)], question: TestQuestion(), errorCount: 0
                    )
                    paged.sentByAnother(.history, SyncForm.test(entry))
                }
            }
            let storage = try phone("sync-run-five-years")
            let timed = Timed(SyncStoredPhone(storage: storage, account: "account-1"))
            var left: [Int64] = []
            let clock = clock
            let began = DispatchTime.now().uptimeNanoseconds
            let outcome = try SyncRun(
                phone: timed, exchange: { .done(paged.exchange($0)) }, clock: { clock.now }, onHistoryLeft: { left.append($0) }
            ).run()
            let tookMs = (DispatchTime.now().uptimeNanoseconds - began) / 1_000_000
            print(
                "five years: \(days * perDay) tests in \(tookMs) ms, \(timed.historyJoins) joins, the longest call \(timed.longestMs) ms (\(timed.longestCall))"
            )

            XCTAssertEqual(outcome, .done(true))
            try read(storage) { parts in XCTAssertEqual(days * perDay, try parts.history.ids().count) }
            XCTAssertEqual((days * perDay + 199) / 200, timed.historyJoins)
            XCTAssertEqual(0, left.last)
            XCTAssertLessThan(timed.longestMs, 1000, "the longest call held the storage")
        }
    }
#endif
