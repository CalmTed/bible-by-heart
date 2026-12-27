#if canImport(SQLite3) || canImport(WinSQLite3)
    import Core
    import Foundation
    import XCTest

    /// Writes a database of sample use, so the screens that show history can be looked at with
    /// data on the simulator: a few passages added one after another and climbing levels, and
    /// training on most days, or `SEED_PERCENT` of them, of the last months up to now, some tests with slipped words. Runs
    /// only when `SEED_OUT` names the file to write (`scripts/mac.ps1 seed <months> [en|uk] [percent]`, with
    /// `SEED_MONTHS` and `SEED_LANGUAGE`, the language of the passages); the script puts the file in
    /// the simulator's app. With `SEED_MESSAGES=1` home also has three messages from Fedir: news and a
    /// problem written only in Ukrainian from now for a day, and maintenance from two minutes on for two.
    final class SampleSeed: XCTestCase {
        // Books are counted from 1 here, as people count them; a fourth number is the last verse.
        private static let english: [([Int], String)] = [
            (
                [43, 3, 16],
                "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life."
            ),
            (
                [19, 23, 1, 3],
                "The LORD is my shepherd; I shall not want. He maketh me to lie down in green pastures: he leadeth me beside the still waters. He restoreth my soul: he leadeth me in the paths of righteousness for his name's sake."
            ),
            (
                [45, 8, 28],
                "And we know that all things work together for good to them that love God, to them who are the called according to his purpose."
            ),
            ([50, 4, 13], "I can do all things through Christ which strengtheneth me."),
            ([20, 3, 5], "Trust in the LORD with all thine heart; and lean not unto thine own understanding."),
            (
                [23, 40, 31],
                "But they that wait upon the LORD shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary; and they shall walk, and not faint."
            ),
            ([40, 11, 28], "Come unto me, all ye that labour and are heavy laden, and I will give you rest."),
            (
                [24, 29, 11],
                "For I know the thoughts that I think toward you, saith the LORD, thoughts of peace, and not of evil, to give you an expected end."
            ),
        ]

        private static let ukrainian: [([Int], String)] = [
            (
                [43, 3, 16],
                "Бо так Бог полюбив світ, що дав Свого Єдинородного Сина, щоб кожен, хто вірить у Нього, не загинув, але мав життя вічне."
            ),
            ([19, 118, 105], "Твоє слово є світильником для моїх ніг, світлом на моїй стежці!"),
            ([45, 8, 28], "Знаємо, що тим, які люблять Бога, котрі покликані за Його постановою, все сприяє до добра."),
            ([50, 4, 13], "Усе можу в Тому, Хто мене зміцнює, - в Ісусі Христі."),
            ([20, 3, 5], "Усім своїм серцем довірся Господеві, - і не покладайся на власний розум."),
            (
                [23, 40, 31],
                "але хто покладається на Господа, відновлятимуться силами! Вони розправлять крила, як орли, - побіжать і не втомляться, підуть і не знесиляться."
            ),
            ([40, 11, 28], "Прийдіть до Мене всі втомлені та обтяжені, - і Я заспокою вас!"),
            (
                [6, 1, 9],
                "Тому Я тобі наказую: будь хоробрим і мужнім! Не жахайся і не бійся, адже Господь, твій Бог, буде з тобою скрізь, куди б ти не пішов!"
            ),
        ]

        private static let speaksUkrainian = ProcessInfo.processInfo.environment["SEED_LANGUAGE"] == "uk"
        private static let translation = speaksUkrainian ? "ukr-turk" : "eng-kjv"
        private static let texts: [(Address, String)] = (speaksUkrainian ? ukrainian : english).compactMap { numbers, text in
            let last = numbers.count > 3 ? numbers[3] : nil
            let address = try? Address(
                book: numbers[0] - 1, startChapter: numbers[1], startVerse: numbers[2],
                endChapter: last.map { _ in numbers[1] }, endVerse: last)
            return address.map { ($0, text) }
        }

        func testSeed() throws {
            guard let out = ProcessInfo.processInfo.environment["SEED_OUT"] else { throw XCTSkip("no SEED_OUT: nothing to write") }
            let months = Int(ProcessInfo.processInfo.environment["SEED_MONTHS"] ?? "") ?? 3
            let trainChance = (Double(ProcessInfo.processInfo.environment["SEED_PERCENT"] ?? "") ?? 80) / 100
            let file = URL(fileURLWithPath: out)
            try? FileManager.default.removeItem(at: file)
            Database.deleteSidecars(file)
            let now = Storage.systemClock()
            let zone = TimeZone.current
            let today = LocalDate.of(now, in: zone)
            let first = today.plusMonths(-months)
            let clock = SeedClock(now)
            let db = try Database.open(file, schema: AppSchema.schema)
            defer { db.close() }
            let parts = Storage.Parts(db, clock: { clock.now })
            // No old app's data is moved over the sample.
            try parts.device.setOldAppMovedAt(now)
            if ProcessInfo.processInfo.environment["SEED_MESSAGES"] == "1" { try parts.device.setHomeMessages(Self.sampleMessages(now)) }
            let random = SeededRandom(seed: Int64(now))
            let days = Int(today.epochDay - first.epochDay)
            var passages: [Passage] = []
            var tests = 0
            for day in 0...days {
                let date = first.plusDays(Int64(day))
                let dayStart = date.start(in: zone)
                // A new passage every few days, until the samples run out.
                if day % Self.newPassageEveryDays == 0, passages.count < Self.texts.count {
                    let (address, text) = Self.texts[passages.count]
                    clock.now = dayStart + 8 * Self.hour
                    passages.append(
                        try parts.passages.save(
                            try Passage(
                                id: "sample\(passages.count)", updatedAt: clock.now, createdAt: clock.now, translationId: Self.translation,
                                address: address,
                                text: text, levelReachedAt: [.one: clock.now]
                            )))
                }
                if passages.isEmpty || random.nextDouble() > trainChance { continue }
                for session in 0..<random.nextInt(from: 1, until: 3) {
                    var at = dayStart + Int64(9 + session * 9) * Self.hour + Int64(random.nextInt(until: 60)) * Self.minute
                    if at > now { break }
                    let sessionId = "s\(day)-\(session)"
                    for _ in 0..<random.nextInt(from: 3, until: 7) {
                        let index = random.nextInt(until: passages.count)
                        var passage = passages[index]
                        let words = PassageText.words(passage.text)
                        let slips = random.nextDouble() < 0.3 ? [random.nextInt(until: words.count)] : []
                        let took = Int64(random.nextInt(from: 20, until: 90)) * 1000
                        at += took
                        if at > now { break }
                        try parts.history.append(
                            HistoryEntry(
                                id: "h\(tests)", createdAt: at, sessionId: sessionId, passageId: passage.id,
                                level: Self.testLevel(passage.level), tries: [TestTry(startedAt: at - took, finishedAt: at)],
                                question: TestQuestion(), errorCount: slips.count,
                                wrongWords: slips.map { WrongWord(index: $0, given: "x") }
                            ))
                        tests += 1
                        // A passage tested clean now and then climbs a level, each up to a level of
                        // its own, so the stats show passages at several.
                        let highest = PassageLevel.five.number - index % 4
                        if slips.isEmpty, random.nextDouble() < 0.12, passage.level.number < highest,
                            let next = PassageLevel.of(passage.level.number + 1)
                        {
                            passage.level = next
                            passage.maxLevel = next
                            passage.levelReachedAt[next] = at + 1
                            passage.updatedAt = at + 1
                            clock.now = at + 1
                            passages[index] = try parts.passages.save(passage)
                        }
                    }
                }
            }
            XCTAssertGreaterThan(tests, 0, "no training was written")
        }

        /// The test a passage at `level` takes most.
        /// bbh-api's answer with three messages for home around `now`.
        private static func sampleMessages(_ now: Int64) -> String {
            let day: Int64 = 24 * 60 * 60 * 1000
            let minute: Int64 = 60 * 1000
            return """
                {"messages":[\
                {"id":"news","kind":"news","start":\(now - minute),"end":\(now + day),\
                "en":"Sync is coming soon: your passages on every phone.","uk":"Скоро синхронізація: твої уривки на кожному телефоні."},\
                {"id":"problem","kind":"problem","start":\(now - minute),"end":\(now + day),"en":"",\
                "uk":"Сервер повільний, зачекай, будь ласка."},\
                {"id":"maintenance","kind":"maintenance","start":\(now + 2 * minute),"end":\(now + 4 * minute),\
                "en":"Short maintenance now.","uk":"Зараз короткі технічні роботи."}]}
                """
        }

        private static func testLevel(_ level: PassageLevel) -> TestLevel {
            switch level {
            case .one: .l10
            case .two: .l20
            case .three: .l30
            case .four: .l40
            case .five: .l50
            }
        }

        /// The moment the stores write as now while the days are written.
        private final class SeedClock: @unchecked Sendable {
            var now: Int64
            init(_ now: Int64) { self.now = now }
        }

        private static let newPassageEveryDays = 6
        private static let minute: Int64 = 60_000
        private static let hour: Int64 = 3_600_000
    }
#endif
