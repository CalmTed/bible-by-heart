import Foundation

/// What the calendar shows of one `day`: the `score` as it stood at the day's end, the time its
/// tests took, its sessions and the verses tested (a verse tested twice counts twice), and its
/// tests by session. `dayBefore` and `dayAfter` are the nearest days trained around it. `inARow`
/// is the run of days trained in a row that ends on `day` (0 when it was not trained), and
/// `trainedWeek` the days trained in the Monday-to-Sunday week that holds `day`. `milestones` are
/// the milestones reached on `day`, in `Milestone.allOf`'s order. `toRepeat` are the passages with
/// a slipped test on `day`, each once. A test counts for its day; a slip only marks its test, how
/// many there were is never part of it.
public struct DaySummary: Hashable, Sendable {
    public let day: LocalDate
    public let score: Int
    public let timeMs: Int64
    public let verses: Int
    public let sessions: [DaySession]
    public let dayBefore: LocalDate?
    public let dayAfter: LocalDate?
    public let inARow: Int
    public let trainedWeek: Set<LocalDate>
    public let milestones: [Milestone]
    public let toRepeat: [DayRepeat]

    public init(
        day: LocalDate,
        score: Int,
        timeMs: Int64,
        verses: Int,
        sessions: [DaySession],
        dayBefore: LocalDate?,
        dayAfter: LocalDate?,
        inARow: Int,
        trainedWeek: Set<LocalDate>,
        milestones: [Milestone],
        toRepeat: [DayRepeat]
    ) {
        self.day = day
        self.score = score
        self.timeMs = timeMs
        self.verses = verses
        self.sessions = sessions
        self.dayBefore = dayBefore
        self.dayAfter = dayAfter
        self.inARow = inARow
        self.trainedWeek = trainedWeek
        self.milestones = milestones
        self.toRepeat = toRepeat
    }

    /// The passages that rose a level on the day, each once by the test that took it highest, in the
    /// order they first rose.
    public var risen: [DayTest] {
        var tests: [DayTest] = []
        for test in sessions.flatMap(\.tests) where test.newLevel != nil {
            guard let at = tests.firstIndex(where: { $0.passageId == test.passageId }) else {
                tests.append(test)
                continue
            }
            if (test.newLevel ?? 0) > (tests[at].newLevel ?? 0) { tests[at] = test }
        }
        return tests
    }

    /// The summary of `day` in `zone` as of `now`, addresses named as `interfaceLanguage` says
    /// for own text. Disk work: run it through `Storage`.
    public static func load(
        _ parts: Storage.Parts,
        _ day: LocalDate,
        _ interfaceLanguage: BookNameLanguage,
        now: Int64,
        zone: TimeZone
    ) throws -> DaySummary {
        // A training begun just before midnight has tests of the day past it.
        let history = try parts.history.between(day.start(in: zone), day.plusDays(1).start(in: zone) + lateTrainingMs)
        let passages = try parts.passages.allWithDeleted()
        let testedIds = Set(history.map(\.passageId))
        return try of(
            try parts.history.days(zone, testsFrom: nil), history,
            sessionOf: parts.history.session, testedElsewhere: parts.history.testedInOtherSession,
            passages, day, zone: zone, now: now,
            textOf: try textsToLearn(parts, passages.filter { testedIds.contains($0.id) }),
            nameOf: FinishSummary.nameOf(interfaceLanguage)
        )
    }

    /// The summary of `day` in `zone` from the `days` of every test, `history` holding at least
    /// the day's tests, and `passages`, deleted ones too: their tests still happened, and the
    /// records are as of `now`. `sessionOf` gives a session's tests and `testedElsewhere` tells a
    /// passage's tests in other sessions, for the levels risen. `textOf` gives a passage's text for
    /// the words that slipped, `nameOf` its address as shown. A test whose passage is not there at
    /// all still counts for the time and the sessions, but has no card.
    public static func of(
        _ days: HistoryDays,
        _ history: [HistoryEntry],
        sessionOf: @escaping (String) throws -> [HistoryEntry],
        testedElsewhere: TestedElsewhere,
        _ passages: [Passage],
        _ day: LocalDate,
        zone: TimeZone,
        now: Int64,
        textOf: (Passage) -> String,
        nameOf: (Passage) -> String
    ) throws -> DaySummary {
        let trained = TrainedTime.of(days)
        let byId = Dictionary(passages.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let testDays = TestDays(zone, sessionOf)
        let tests = try history.enumerated()
            .filter { try testDays.of($0.element) == day }
            .sorted { ($0.element.startedAt, $0.offset) < ($1.element.startedAt, $1.offset) }
            .map(\.element)
        var words: [String: [String]] = [:]
        var sessions: [DaySession] = []
        for (sessionId, sessionTests) in inOrder(tests, by: \.sessionId) {
            let risen = try levelUps(sessionTests, try sessionOf(sessionId), testedElsewhere, byId)
            let started = sessionTests.map(\.startedAt).min() ?? 0
            let dayTests = sessionTests.compactMap { test -> DayTest? in
                guard let passage = byId[test.passageId] else { return nil }
                let passageWords = words[passage.id] ?? PassageText.words(textOf(passage))
                words[passage.id] = passageWords
                return DayTest(
                    id: test.id,
                    passageId: passage.id,
                    address: nameOf(passage),
                    level: test.level.passageLevel.number,
                    newLevel: risen[test.id]?.number,
                    slipped: test.errorCount > 0,
                    slippedWords: FinishSummary.slippedWords([test], passageWords),
                    timeMs: test.timeMs()
                )
            }
            sessions.append(
                DaySession(
                    startedAt: started,
                    finishedAt: sessionTests.map(\.finishedAt).max() ?? 0,
                    part: DayPart.of(started, zone: zone),
                    tests: dayTests
                ))
        }
        let tested = sessions.flatMap(\.tests)
        let monday = WeekTotals.monday(day)
        let inARow = inARow(day, trained)
        let endOfDay = days.endOf(day, zone: zone)
        var repeatIds = Set<String>()
        return DaySummary(
            day: day,
            score: AppTotals.score(passages, at: endOfDay),
            timeMs: tests.reduce(0) { $0 + $1.timeMs() },
            verses: tests.reduce(0) { sum, test in sum + (byId[test.passageId].map(verses) ?? 0) },
            sessions: sessions,
            dayBefore: trained.dayBefore(day),
            dayAfter: trained.dayAfter(day),
            inARow: inARow,
            trainedWeek: Set((0..<7).map { monday.plusDays(Int64($0)) }.filter(trained.trained)),
            milestones: Milestone.allOf(
                days, passages, Streak(inARow, today: inARow > 0), now: min(now, endOfDay - 1), zone: zone, today: day),
            toRepeat:
                tested
                .filter { $0.slipped && byId[$0.passageId]?.deleted == false }
                .filter { repeatIds.insert($0.passageId).inserted }
                .map { DayRepeat(passageId: $0.passageId, address: $0.address) }
        )
    }

    /// The days trained in a row that end on `day`, `day` itself included; 0 when it was not trained.
    private static func inARow(_ day: LocalDate, _ trained: TrainedTime) -> Int {
        var count = 0
        var run = day
        while trained.trained(run) {
            count += 1
            run = run.plusDays(-1)
        }
        return count
    }

    /// The level each passage rose to in a session, by the id of the test that raised it: of
    /// `dayTests`, the session's tests on the day, the last one at a level whose next level the
    /// passage reached in the session. `sessionTests` are all the session's tests.
    private static func levelUps(
        _ dayTests: [HistoryEntry],
        _ sessionTests: [HistoryEntry],
        _ testedElsewhere: TestedElsewhere,
        _ byId: [String: Passage]
    ) throws -> [String: PassageLevel] {
        var risen: [String: PassageLevel] = [:]
        for (_, atLevel) in inOrder(dayTests, by: { "\($0.passageId) \($0.level.passageLevel.number)" }) {
            guard let last = atLevel.last, let passage = byId[last.passageId],
                let next = PassageLevel.of(last.level.passageLevel.number + 1),
                let first = sessionTests.filter({ $0.passageId == last.passageId }).min(by: { $0.createdAt < $1.createdAt })
            else { continue }
            if try FinishSummary.reachedIn(passage, next, first, testedElsewhere) { risen[last.id] = next }
        }
        return risen
    }

    /// `items` grouped by `key`, the groups in the order their first item comes, each group in order.
    private static func inOrder(_ items: [HistoryEntry], by key: (HistoryEntry) -> String) -> [(String, [HistoryEntry])] {
        var keys: [String] = []
        var groups: [String: [HistoryEntry]] = [:]
        for item in items {
            let k = key(item)
            if groups[k] == nil { keys.append(k) }
            groups[k, default: []].append(item)
        }
        return keys.map { ($0, groups[$0] ?? []) }
    }

    private static func verses(_ passage: Passage) -> Int { passage.address.verseCount(Numbering.of(passage.translationId)) }
}

/// One training session on a day: from its first try's start to its last try's finish, the
/// `part` of the day it started in, and its tests in the order taken.
public struct DaySession: Hashable, Sendable {
    public let startedAt: Int64
    public let finishedAt: Int64
    public let part: DayPart
    public let tests: [DayTest]

    public init(startedAt: Int64, finishedAt: Int64, part: DayPart, tests: [DayTest]) {
        self.startedAt = startedAt
        self.finishedAt = finishedAt
        self.part = part
        self.tests = tests
    }
}

/// One test of a day: its passage's `passageId` and `address` as shown, the passage `level` it was
/// taken at, and `newLevel`, the level the passage reached in the session, on the session's last
/// test at `level`; nil for none. `slipped` when anything in it slipped, `slippedWords` the
/// passage's words that slipped in it, `timeMs` the time the test took.
public struct DayTest: Hashable, Sendable {
    public let id: String
    public let passageId: String
    public let address: String
    public let level: Int
    public let newLevel: Int?
    public let slipped: Bool
    public let slippedWords: [String]
    public let timeMs: Int64

    public init(
        id: String,
        passageId: String,
        address: String,
        level: Int,
        newLevel: Int?,
        slipped: Bool,
        slippedWords: [String],
        timeMs: Int64
    ) {
        self.id = id
        self.passageId = passageId
        self.address = address
        self.level = level
        self.newLevel = newLevel
        self.slipped = slipped
        self.slippedWords = slippedWords
        self.timeMs = timeMs
    }
}

/// A passage that slipped on the day, to repeat: its `passageId` and `address` as shown.
public struct DayRepeat: Hashable, Sendable {
    public let passageId: String
    public let address: String

    public init(passageId: String, address: String) {
        self.passageId = passageId
        self.address = address
    }
}
