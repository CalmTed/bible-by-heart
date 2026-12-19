#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// The stores of every part, on real sqlite.
    final class StorageTest: XCTestCase {
        /// The time the stores see; tests move it by hand.
        private final class Clock: @unchecked Sendable {
            var now: Int64 = 1_000
        }

        private let clock = Clock()

        private func open(_ name: String) throws -> (SqlDatabase, Storage.Parts) {
            let db = try newAppDatabase(name)
            let clock = clock
            return (db, Storage.Parts(db, clock: { clock.now }))
        }

        private func john316() throws -> Passage {
            try Passage(
                id: "p1",
                updatedAt: 0,
                createdAt: 500,
                translationId: "ukr-turk",
                address: try Address(book: 42, startChapter: 3, startVerse: 16),
                text: "Бо так полюбив Бог світ",
                tagIds: ["t1", "t2"]
            )
        }

        private struct Stop: Error {
            let text: String
        }

        func testAPassageWithEveryFieldSetReadsBackAsSaved() throws {
            let (db, parts) = try open("store-passage")
            defer { db.close() }
            var passage = try john316()
            passage.address = try Address(book: 42, startChapter: 3, startVerse: 16, endChapter: 4, endVerse: 2)
            passage.level = .three
            passage.maxLevel = .four
            passage.levelUpAvailable = true
            passage.levelReachedAt = [.one: 10, .four: 40]
            passage.repeatEveryDays = 7
            passage.repeatReminderOn = true
            passage.collapsed = true
            let saved = try parts.passages.save(passage)
            var expected = passage
            expected.updatedAt = clock.now
            XCTAssertEqual(expected, saved)
            XCTAssertEqual([saved], try parts.passages.all())
            XCTAssertEqual(saved, try parts.passages.get("p1"))
        }

        func testAPassageWithEveryOptionalFieldEmptyReadsBackAsSaved() throws {
            let (db, parts) = try open("store-passage-empty")
            defer { db.close() }
            let base = try john316()
            let passage = try Passage(
                id: base.id, updatedAt: 0, createdAt: base.createdAt, translationId: nil, address: base.address, text: base.text)
            XCTAssertEqual([try parts.passages.save(passage)], try parts.passages.all())
        }

        func testAnEsvVerseTypedByHandReadsBackAsItsOwnText() throws {
            let (db, parts) = try open("store-passage-own")
            defer { db.close() }
            let passage = try Passage(
                id: "p1", updatedAt: 0, createdAt: 1, translationId: TranslationText.esv,
                address: try Address(book: 42, startChapter: 3, startVerse: 16), text: "For God so loved", ownText: true
            )
            XCTAssertEqual([try parts.passages.save(passage)], try parts.passages.all())
        }

        func testSavingAgainReplacesTheRecordAndMovesItsTime() throws {
            let (db, parts) = try open("store-replace")
            defer { db.close() }
            let first = try john316()
            try parts.passages.save(first)
            clock.now = 2_000
            let changed = try parts.passages.save(
                try Passage(
                    id: "p1", updatedAt: 0, createdAt: 500, translationId: "ukr-turk", address: first.address,
                    text: "Бо так Бог полюбив світ")
            )
            XCTAssertEqual(2_000, changed.updatedAt)
            XCTAssertEqual([changed], try parts.passages.all())
        }

        func testAClockSetBackStillMovesTheTimeForward() throws {
            let (db, parts) = try open("store-clock")
            defer { db.close() }
            try parts.tags.save(Tag(id: "t1", updatedAt: 0, name: "Hope"))
            clock.now = 10
            XCTAssertEqual(1_001, try parts.tags.save(Tag(id: "t1", updatedAt: 0, name: "Faith")).updatedAt)
            try parts.tags.delete("t1")
            XCTAssertEqual([["1", "1002"]], try rows(db, "SELECT deleted, updated_at FROM tags", columns: ["deleted", "updated_at"]))
        }

        func testDeletingLeavesATombstoneThatReadingSkips() throws {
            let (db, parts) = try open("store-tombstone")
            defer { db.close() }
            let passage = try john316()
            var other = passage
            other.id = "p2"
            try parts.passages.save(passage)
            try parts.passages.save(other)
            clock.now = 3_000
            XCTAssertTrue(try parts.passages.delete("p1"))
            XCTAssertEqual(["p2"], try parts.passages.all().map(\.id))
            XCTAssertNil(try parts.passages.get("p1"))
            let withDeleted = try parts.passages.allWithDeleted()
            XCTAssertEqual(["p1", "p2"], withDeleted.map(\.id))
            XCTAssertEqual([true, false], withDeleted.map(\.deleted))
            XCTAssertEqual(passage.address, withDeleted.first?.address)
            XCTAssertEqual(
                [["p1", "1", "3000", "Бо так полюбив Бог світ"], ["p2", "0", "1000", "Бо так полюбив Бог світ"]],
                try rows(
                    db, "SELECT id, deleted, updated_at, text FROM passages ORDER BY id", columns: ["id", "deleted", "updated_at", "text"])
            )
            XCTAssertFalse(try parts.passages.delete("p1"), "a tombstone is not deleted twice")
            XCTAssertFalse(try parts.passages.delete("missing"))
        }

        func testAPartWithOnlyTombstonesIsEmpty() throws {
            let (db, parts) = try open("store-empty")
            defer { db.close() }
            XCTAssertTrue(try parts.passages.isEmpty())
            try parts.passages.save(try john316())
            XCTAssertFalse(try parts.passages.isEmpty())
            try parts.passages.delete("p1")
            XCTAssertTrue(try parts.passages.isEmpty())
        }

        func testSavingATombstonedIdBringsItBack() throws {
            let (db, parts) = try open("store-revive")
            defer { db.close() }
            try parts.tags.save(Tag(id: "t1", updatedAt: 0, name: "Hope"))
            try parts.tags.delete("t1")
            clock.now = 5_000
            let back = try parts.tags.save(Tag(id: "t1", updatedAt: 0, deleted: true, name: "Hope"))
            XCTAssertFalse(back.deleted)
            XCTAssertEqual([back], try parts.tags.all())
        }

        func testTrainModesReadBackAsSaved() throws {
            let (db, parts) = try open("store-modes")
            defer { db.close() }
            let builtIn = TrainMode(id: "m1", updatedAt: 0, name: "Default", builtIn: true)
            let custom = TrainMode(
                id: "m2",
                updatedAt: 0,
                name: "Psalms",
                enabled: false,
                sessionLength: nil,
                translationId: "ukr-ogi",
                includeTagIds: ["t1"],
                excludeTagIds: ["t2", "t3"],
                testAsLevel: .five,
                order: .address
            )
            let saved = [try parts.trainModes.save(builtIn), try parts.trainModes.save(custom)]
            XCTAssertEqual(saved, try parts.trainModes.all())
        }

        func testAnUnreadableRowIsReportedNotGuessed() throws {
            let (db, parts) = try open("store-damaged")
            defer { db.close() }
            try parts.passages.save(try john316())
            try db.execute("UPDATE passages SET level = 9")
            XCTAssertThrowsError(try parts.passages.all()) { error in XCTAssertTrue(error is StoredDataError, "\(error)") }
            XCTAssertTrue(try parts.passages.delete("p1"), "a damaged record can still be deleted")
            XCTAssertEqual([], try parts.passages.all())
        }

        func testHistoryEntriesReadBackOldestFirst() throws {
            let (db, parts) = try open("store-history")
            defer { db.close() }
            let later = HistoryEntry(
                id: "h2",
                createdAt: 2_000,
                sessionId: "s1",
                passageId: "p1",
                level: .l21,
                tries: [TestTry(startedAt: 1_900, finishedAt: 1_950), TestTry(startedAt: 1_960, finishedAt: 2_000)],
                question: TestQuestion(
                    addressOptions: [
                        try Address(book: 42, startChapter: 3, startVerse: 16), try Address(book: 0, startChapter: 1, startVerse: 1),
                    ],
                    showsAddress: true
                ),
                errorCount: 1,
                errorKinds: [.wrongAddressForText],
                wrongAddresses: [try Address(book: 0, startChapter: 1, startVerse: 1)],
                wrongPassageIds: ["p9"],
                wrongWords: [WrongWord(index: 2, given: "любив")]
            )
            let earlier = HistoryEntry(
                id: "h1", createdAt: 1_000, sessionId: "s1", passageId: "p1", level: .l10,
                tries: [TestTry(startedAt: 900, finishedAt: 1_000)], question: TestQuestion(), errorCount: 0
            )
            try parts.history.append(later)
            try parts.history.append(earlier)
            XCTAssertEqual([earlier, later], try parts.history.all())
        }

        func testAHistoryEntryIsNeverAddedTwice() throws {
            let (db, parts) = try open("store-history-twice")
            defer { db.close() }
            let entry = HistoryEntry(
                id: "h1", createdAt: 1, sessionId: "s1", passageId: "p1", level: .l10,
                tries: [TestTry(startedAt: 0, finishedAt: 1)], question: TestQuestion(), errorCount: 0
            )
            try parts.history.append(entry)
            let again = HistoryEntry(
                id: "h1", createdAt: 1, sessionId: "s1", passageId: "p1", level: .l10,
                tries: [TestTry(startedAt: 0, finishedAt: 1)], question: TestQuestion(), errorCount: 3
            )
            XCTAssertThrowsError(try parts.history.append(again))
            XCTAssertEqual([entry], try parts.history.all())
        }

        func testSettingsNeverStoredReadAsDefaults() throws {
            let (db, parts) = try open("settings-defaults")
            defer { db.close() }
            XCTAssertEqual(Settings(), try parts.settings.read())
            try parts.settings.save(Settings())
            XCTAssertEqual([], try rows(db, "SELECT key FROM settings", columns: ["key"]), "saving the defaults stores nothing")
        }

        func testEverySettingReadsBackAsSaved() throws {
            let (db, parts) = try open("settings-all")
            defer { db.close() }
            let settings = Settings(
                language: .ukrainian,
                appearance: .dark,
                haptics: false,
                scriptureSize: .large,
                autoLevelUp: false,
                levelTarget: .words,
                swipeTagId: "t1",
                defaultTranslationId: "esv",
                reminders: false,
                smartReminderTime: false,
                reminderTime: try LocalTime(hour: 19, minute: 30),
                weeklyMetric: .minutes,
                activeTrainModeId: "m2",
                developerMode: true,
                passageListOrder: .level,
                passageListFilter: PassageFilter(
                    levels: try LevelRange(.two, .four),
                    hiddenTagIds: ["t2", "t1"],
                    hideArchived: false,
                    hideUntagged: true,
                    hiddenTranslationIds: ["esv"]
                )
            )
            // Every setting differs from its default, so this test covers each one.
            for key in Settings.Key.allCases {
                XCTAssertNotEqual(Settings(), onlySetting(settings, key), key.code)
            }
            try parts.settings.save(settings)
            XCTAssertEqual(settings, try parts.settings.read())
            XCTAssertEqual(Settings.Key.allCases.count, try rows(db, "SELECT key FROM settings", columns: ["key"]).count)
        }

        func testOnlyAChangedSettingGetsANewTime() throws {
            let (db, parts) = try open("settings-changed")
            defer { db.close() }
            try parts.settings.save(Settings(appearance: .light, haptics: false))
            clock.now = 2_000
            try parts.settings.save(Settings(appearance: .dark, haptics: false))
            let columns = ["key", "value", "updated_at"]
            XCTAssertEqual(
                [["appearance", "\"dark\"", "2000"], ["haptics", "false", "1000"]],
                try rows(db, "SELECT key, value, updated_at FROM settings ORDER BY key", columns: columns)
            )
            clock.now = 3_000
            try parts.settings.save(Settings(appearance: .dark))
            XCTAssertEqual(
                [["haptics", "true", "3000"]],
                try rows(db, "SELECT key, value, updated_at FROM settings WHERE key = 'haptics'", columns: columns),
                "a setting set back to its default is stored as the change it is"
            )
        }

        func testASettingFromANewerAppIsKeptAndSkipped() throws {
            let (db, parts) = try open("settings-newer")
            defer { db.close() }
            try db.execute("INSERT INTO settings VALUES ('font-size', '18', 1)")
            try db.execute("INSERT INTO settings VALUES ('haptics', 'false', 1)")
            XCTAssertEqual(Settings(haptics: false), try parts.settings.read())
            try parts.settings.save(Settings(haptics: true))
            XCTAssertEqual([["18"]], try rows(db, "SELECT value FROM settings WHERE key = 'font-size'", columns: ["value"]))
        }

        func testAFilterStoredAsHiddenLevelsReadsAsTheRangeAroundTheShownOnes() throws {
            let (db, parts) = try open("settings-hidden-levels")
            defer { db.close() }
            try db.execute(
                "INSERT INTO settings VALUES ('passage-list-filter', "
                    + "'{\"levels\":[1,3],\"max-levels\":[5],\"tags\":[],\"archived\":true,\"untagged\":false,\"translations\":[]}', 1)"
            )
            let filter = try parts.settings.read().passageListFilter
            XCTAssertEqual(try LevelRange(.two, .five), filter.levels)
            try parts.settings.save(Settings(passageListFilter: filter))
            XCTAssertEqual(Settings(passageListFilter: filter), try parts.settings.read())
            XCTAssertEqual(
                [[#"{"level-range":[2,5],"tags":[],"archived":true,"untagged":false,"translations":[]}"#]],
                try rows(db, "SELECT value FROM settings WHERE key = 'passage-list-filter'", columns: ["value"])
            )
        }

        func testAReminderTimeIsStoredAsAndroidWritesIt() throws {
            let (db, parts) = try open("settings-time")
            defer { db.close() }
            try parts.settings.save(Settings(reminderTime: try LocalTime(hour: 7, minute: 5)))
            XCTAssertEqual([["\"07:05\""]], try rows(db, "SELECT value FROM settings WHERE key = 'reminder-time'", columns: ["value"]))
            try db.execute("UPDATE settings SET value = '\"21:45:30\"' WHERE key = 'reminder-time'")
            XCTAssertEqual(try LocalTime(hour: 21, minute: 45, second: 30), try parts.settings.read().reminderTime)
            try db.execute("UPDATE settings SET value = '\"9:45\"' WHERE key = 'reminder-time'")
            XCTAssertThrowsError(try parts.settings.read())
        }

        func testATransactionThatFailsKeepsNoneOfItsWrites() throws {
            let (db, parts) = try open("store-transaction")
            defer { db.close() }
            let passage = try john316()
            XCTAssertThrowsError(
                try parts.inTransaction {
                    try parts.tags.save(Tag(id: "t1", updatedAt: 0, name: "Hope"))
                    try parts.passages.save(passage)
                    throw Stop(text: "stop")
                }
            )
            XCTAssertEqual([], try parts.tags.all())
            XCTAssertEqual([], try parts.passages.all())
        }

        func testStorageOpensTheDatabaseOnAWorkerAndAnswersOnTheMainThread() throws {
            let storage = Storage(
                file: try newDatabaseFile("storage-run"), executor: TaskExecutor.forApp(), clock: { 7_000 }, open: openSqlite)
            final class Seen: @unchecked Sendable {
                var workOnMain: Bool?
                var resultOnMain: Bool?
                var result: Result<[Tag], any Error>?
            }
            let seen = Seen()
            storage.run({ parts in
                seen.workOnMain = Thread.isMainThread
                try parts.tags.save(Tag(id: "t1", updatedAt: 0, name: "Hope"))
                return try parts.tags.all()
            }) { result in
                seen.resultOnMain = Thread.isMainThread
                seen.result = result
            }
            // The main run loop is turned by hand: it runs the main queue on Windows as on the Mac.
            let deadline = Date().addingTimeInterval(10)
            while seen.result == nil && Date() < deadline { RunLoop.main.run(until: Date().addingTimeInterval(0.01)) }
            XCTAssertEqual(false, seen.workOnMain)
            XCTAssertEqual(true, seen.resultOnMain)
            XCTAssertEqual([Tag(id: "t1", updatedAt: 7_000, name: "Hope")], try seen.result?.get())
        }

        /// The log `storage` keeps, read through it.
        private func logOf(_ storage: Storage) throws -> [LogEntry] {
            final class Box: @unchecked Sendable { var result: Result<[LogEntry], any Error>? }
            let box = Box()
            storage.run({ try $0.log.newest() }) { box.result = $0 }
            return try XCTUnwrap(box.result).get()
        }

        func testAFailedWorkIsKeptInTheLogAsAnErrorNamedByItsTypeOnly() throws {
            let storage = Storage(
                file: try newDatabaseFile("storage-log-error"), executor: inlineExecutor, clock: { 9_000 }, open: openSqlite)
            final class Box: @unchecked Sendable { var failure: (any Error)? }
            let box = Box()
            storage.run({ _ -> Int in throw Stop(text: "a passage's text") }) { result in
                if case .failure(let error) = result { box.failure = error }
            }
            let entry = try XCTUnwrap(try logOf(storage).first)
            XCTAssertEqual("a passage's text", (box.failure as? Stop)?.text)
            XCTAssertEqual(1, try logOf(storage).count)
            XCTAssertEqual(LogKind.error, entry.kind)
            XCTAssertEqual("storage", entry.tag)
            XCTAssertEqual("Stop", entry.message)
            XCTAssertEqual(9_000, entry.createdAt)
        }

        func testAFailedFeatureWorkIsKeptInTheLogUnderTheFeatureTag() throws {
            let storage = Storage(
                file: try newDatabaseFile("storage-log-feature-error"), executor: inlineExecutor, clock: { 9_500 }, open: openSqlite)
            storage.runFor(Storage.passagesTag, { _ -> Int in throw Stop(text: "a passage's text") }) { _ in }
            let logged = try logOf(storage)
            XCTAssertEqual(1, logged.count)
            XCTAssertEqual(LogKind.error, logged.first?.kind)
            XCTAssertEqual("passages", logged.first?.tag)
            XCTAssertEqual("Stop", logged.first?.message)
        }

        func testAFailedHistoryTrainingOrTranslationWorkIsKeptUnderItsOwnTag() throws {
            let storage = Storage(
                file: try newDatabaseFile("storage-log-training-error"), executor: inlineExecutor, clock: { 9_700 }, open: openSqlite)
            for tag in [Storage.historyTag, Storage.trainingTag, Storage.translationsTag] {
                storage.runFor(tag, { _ -> Int in throw Stop(text: "a passage's text") }) { _ in }
            }
            let logged = try logOf(storage)
            XCTAssertEqual(["history", "training", "translations"], logged.map(\.tag).sorted())
            XCTAssertEqual([LogKind.error], Set(logged.map(\.kind)).sorted { $0.rawValue < $1.rawValue })
            XCTAssertEqual(["Stop"], Set(logged.map(\.message)))
        }

        func testALoggedEventAndAnErrorAreKeptWithTheirTagAndKind() throws {
            let storage = Storage(
                file: try newDatabaseFile("storage-log-feature"), executor: inlineExecutor, clock: { 4_000 }, open: openSqlite)
            storage.logEvent("settings", "theme changed")
            storage.logError("passages", Stop(text: "a passage's text"))
            let logged = try logOf(storage)
            XCTAssertEqual([LogKind.error, .event], logged.map(\.kind))
            XCTAssertEqual(["passages", "settings"], logged.map(\.tag))
            XCTAssertEqual(["Stop", "theme changed"], logged.map(\.message))
            XCTAssertEqual([4_000, 4_000], logged.map(\.createdAt))
            XCTAssertEqual(2, Set(logged.map(\.id)).count)
        }

        func testPassageTextIsKeptByTranslationAndAddressAndReplacedWhenFetchedAgain() throws {
            let (db, parts) = try open("store-passage-texts")
            defer { db.close() }
            let texts = parts.passageTexts
            let verse = try Address(book: 42, startChapter: 3, startVerse: 16)
            let range = try Address(book: 42, startChapter: 3, startVerse: 16, endChapter: 3, endVerse: 17)
            XCTAssertNil(try texts.get("ukr-turk", verse))

            try texts.keep("ukr-turk", verse, "Бо так полюбив Бог світ")
            try texts.keep("ukr-turk", range, "Бо так полюбив Бог світ… Бо Бог не послав")
            try texts.keep("kjv", verse, "For God so loved the world")
            clock.now = 2_000
            try texts.keep("ukr-turk", verse, "Бо Бог так полюбив світ")

            XCTAssertEqual("Бо Бог так полюбив світ", try texts.get("ukr-turk", verse))
            XCTAssertEqual("Бо так полюбив Бог світ… Бо Бог не послав", try texts.get("ukr-turk", range))
            XCTAssertEqual("For God so loved the world", try texts.get("kjv", verse))
            XCTAssertNil(try texts.get("ukr-turk", try Address(book: 42, startChapter: 3, startVerse: 17)))
            XCTAssertEqual(
                [["kjv", "1000"], ["ukr-turk", "2000"], ["ukr-turk", "1000"]],
                try rows(
                    db, "SELECT translation_id, fetched_at FROM passage_texts ORDER BY translation_id, end_verse",
                    columns: ["translation_id", "fetched_at"]
                )
            )
            XCTAssertEqual([range, verse], try texts.kept("ukr-turk"))
            try texts.drop("ukr-turk", verse)
            XCTAssertNil(try texts.get("ukr-turk", verse))
            XCTAssertEqual([range], try texts.kept("ukr-turk"))
        }

        func testReportsWaitOldestFirstUntilRemoved() throws {
            let (db, parts) = try open("store-reports")
            defer { db.close() }
            let reports = parts.reports
            let later = Report(id: "r2", createdAt: 2_000, text: "Друге", screen: "home", appVersion: "0.3.19", systemVersion: "16")
            let first = Report(
                id: "r1", createdAt: 1_000, text: "The first\nline", screen: "onboarding.picker",
                appVersion: "0.3.19", systemVersion: "17.5.1", email: "reply@example.com"
            )
            try reports.keep(later)
            try reports.keep(first)

            XCTAssertEqual(first, try reports.oldest())
            try reports.remove("r1")
            XCTAssertEqual(later, try reports.oldest())
            try reports.remove("r1")
            XCTAssertEqual(later, try reports.oldest())
            try reports.remove("r2")
            XCTAssertNil(try reports.oldest())
        }

        func testDeviceFactsReadBackAndTheSessionCanBeRemoved() throws {
            let (db, parts) = try open("store-device")
            defer { db.close() }
            let device = parts.device
            XCTAssertNil(try device.oldAppMovedAt())
            try device.setOldAppMovedAt(12)
            try device.setOldAppMovedAt(34)
            XCTAssertEqual(34, try device.oldAppMovedAt())
            try device.setHistoryDaysZone("Europe/Kyiv")
            XCTAssertEqual("Europe/Kyiv", try device.historyDaysZone())
            try device.setAccountSession("sealed")
            XCTAssertEqual("sealed", try device.accountSession())
            try device.setAccountSession(nil)
            XCTAssertNil(try device.accountSession())
            try db.execute("UPDATE device SET value = 'soon' WHERE key = 'old-app-moved-at'")
            XCTAssertThrowsError(try device.oldAppMovedAt())
        }

        private func onlySetting(_ settings: Settings, _ key: Settings.Key) -> Settings {
            var only = Settings()
            switch key {
            case .language: only.language = settings.language
            case .appearance: only.appearance = settings.appearance
            case .haptics: only.haptics = settings.haptics
            case .scriptureSize: only.scriptureSize = settings.scriptureSize
            case .autoLevelUp: only.autoLevelUp = settings.autoLevelUp
            case .levelTarget: only.levelTarget = settings.levelTarget
            case .swipeTagId: only.swipeTagId = settings.swipeTagId
            case .defaultTranslationId: only.defaultTranslationId = settings.defaultTranslationId
            case .reminders: only.reminders = settings.reminders
            case .smartReminderTime: only.smartReminderTime = settings.smartReminderTime
            case .reminderTime: only.reminderTime = settings.reminderTime
            case .weeklyMetric: only.weeklyMetric = settings.weeklyMetric
            case .activeTrainModeId: only.activeTrainModeId = settings.activeTrainModeId
            case .developerMode: only.developerMode = settings.developerMode
            case .passageListOrder: only.passageListOrder = settings.passageListOrder
            case .passageListFilter: only.passageListFilter = settings.passageListFilter
            }
            return only
        }
    }
#endif
