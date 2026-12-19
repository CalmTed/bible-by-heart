#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// The records of the backups the two apps make for each other: `fixtures/backup-ios.db`,
    /// written here, and `fixtures/backup-android.db`, written by the Android app's device tests from
    /// its twin of this sample. A backup of either restores on the other and holds exactly these records.
    enum BackupSample {
        /// The backup the Android app writes for these tests.
        static let androidFile = "backup-android.db"

        /// The backup these tests write for the Android app.
        static let iosFile = "backup-ios.db"

        /// The clock of the stores the sample is written with: every record is stored at it.
        static let now: Int64 = 1_700_000_000_000

        private static func tag() -> Tag { Tag(id: "t1", updatedAt: now, name: "Віра") }

        private static func john() throws -> Passage {
            try Passage(
                id: "p1",
                updatedAt: now,
                createdAt: now - 86_400_000,
                translationId: "ukr-turk",
                address: try Address(book: 42, startChapter: 3, startVerse: 16),
                text: "Бо так Бог полюбив світ, що й Сина Свого Єдинородного віддав",
                tagIds: ["t1"],
                level: .two,
                maxLevel: .three,
                levelUpAvailable: true,
                levelReachedAt: [.one: now - 86_400_000, .two: now - 3_600_000],
                repeatEveryDays: 7,
                repeatReminderOn: true
            )
        }

        private static func psalm() throws -> Passage {
            try Passage(
                id: "p2",
                updatedAt: now,
                createdAt: now - 7_200_000,
                translationId: nil,
                address: try Address(book: 18, startChapter: 23, startVerse: 1, endChapter: 23, endVerse: 2),
                text: "Господь - мій Пастир, я ні в чому не матиму нестачі. Він на пасовиськах зелених мене оселив",
                collapsed: true
            )
        }

        private static func removed(deleted: Bool = false, updatedAt: Int64 = now) throws -> Passage {
            try Passage(
                id: "p3",
                updatedAt: updatedAt,
                deleted: deleted,
                createdAt: now - 3_600_000,
                translationId: "kjv",
                address: try Address(book: 44, startChapter: 8, startVerse: 28),
                text: "And we know that all things work together for good to them that love God"
            )
        }

        private static func mode() -> TrainMode {
            TrainMode(
                id: "m1",
                updatedAt: now,
                name: "Ранок",
                sessionLength: 5,
                translationId: "ukr-turk",
                includeTagIds: ["t1"],
                testAsLevel: .three,
                order: .level
            )
        }

        private static func settings() -> Settings {
            Settings(
                language: .ukrainian, haptics: false, autoLevelUp: false, levelTarget: .words, swipeTagId: "t1", activeTrainModeId: "m1")
        }

        private static func history() throws -> [HistoryEntry] {
            [
                HistoryEntry(
                    id: "h1",
                    createdAt: now - 600_000,
                    sessionId: "s1",
                    passageId: "p1",
                    level: .l30,
                    tries: [
                        TestTry(startedAt: now - 660_000, finishedAt: now - 630_000),
                        TestTry(startedAt: now - 630_000, finishedAt: now - 600_000),
                    ],
                    question: TestQuestion(missingWords: [1, 4], sentences: 0...0),
                    errorCount: 1,
                    errorKinds: [.wrongWord],
                    wrongWords: [WrongWord(index: 4, given: "світу")]
                ),
                HistoryEntry(
                    id: "h2",
                    createdAt: now - 500_000,
                    sessionId: "s1",
                    passageId: "p2",
                    level: .l10,
                    tries: [TestTry(startedAt: now - 520_000, finishedAt: now - 500_000)],
                    question: TestQuestion(
                        addressOptions: [
                            try Address(book: 18, startChapter: 23, startVerse: 1, endChapter: 23, endVerse: 2),
                            try Address(book: 18, startChapter: 1, startVerse: 1),
                        ],
                        showsAddress: false
                    ),
                    errorCount: 1,
                    errorKinds: [.wrongAddressForText],
                    wrongAddresses: [try Address(book: 18, startChapter: 1, startVerse: 1)]
                ),
                HistoryEntry(
                    id: "h3",
                    createdAt: now - 400_000,
                    sessionId: "s2",
                    passageId: "p3",
                    level: .l50,
                    tries: [TestTry(startedAt: now - 460_000, finishedAt: now - 400_000)],
                    question: TestQuestion(),
                    errorCount: 0
                ),
            ]
        }

        /// Writes the sample into `parts`, whose clock must stand at `now`.
        static func write(_ parts: Storage.Parts) throws {
            try parts.inTransaction {
                _ = try parts.tags.save(tag())
                for passage in [try john(), try psalm(), try removed()] { _ = try parts.passages.save(passage) }
                _ = try parts.passages.delete("p3")
                _ = try parts.trainModes.save(mode())
                try parts.settings.save(settings())
                for entry in try history() { try parts.history.append(entry) }
            }
        }

        /// Asserts `parts` hold the sample's records, each as written.
        static func assertHeld(by parts: Storage.Parts, file: StaticString = #filePath, line: UInt = #line) throws {
            XCTAssertEqual([tag()], try parts.tags.allWithDeleted(), file: file, line: line)
            // A deletion stores the record again a millisecond after the clock's time.
            XCTAssertEqual(
                [try john(), try psalm(), try removed(deleted: true, updatedAt: now + 1)],
                try parts.passages.allWithDeleted(), file: file, line: line
            )
            XCTAssertEqual(mode(), try parts.trainModes.get("m1"), file: file, line: line)
            XCTAssertEqual(settings(), try parts.settings.read(), file: file, line: line)
            XCTAssertEqual(try history(), try parts.history.all(), file: file, line: line)
        }
    }
#endif
