import Foundation

/// Whether the passage `passageId` has a test of a session other than `sessionId` from `from` to
/// `until`, both included.
public typealias TestedElsewhere = (_ passageId: String, _ sessionId: String, _ from: Int64, _ until: Int64) throws -> Bool

/// What the finish screen shows of one training session: how long its tests took, the days
/// trained in a row as of the session's day, and each passage trained in it, in the order first trained. A slip only marks
/// its passage worth repeating; how many there were is never part of it. `milestone` is what the
/// session reached on its day, nil for none or when it could not be read; `haptics` when the person
/// lets the app vibrate.
public struct FinishSummary: Hashable, Sendable {
    public var timeMs: Int64
    public var streak: Streak
    public var passages: [FinishedPassage]
    public var milestone: Milestone?
    public var haptics: Bool
    /// Whether the screen asks to allow notifications: reminders are on and the person was not asked yet.
    public var askNotifications: Bool
    /// Whether the screen asks how far levels rise by themselves: a level rose and the person was not asked yet.
    public var askLevelTarget: Bool

    public init(
        timeMs: Int64,
        streak: Streak,
        passages: [FinishedPassage],
        milestone: Milestone? = nil,
        haptics: Bool = true,
        askNotifications: Bool = false,
        askLevelTarget: Bool = false
    ) {
        self.timeMs = timeMs
        self.streak = streak
        self.passages = passages
        self.milestone = milestone
        self.haptics = haptics
        self.askNotifications = askNotifications
        self.askLevelTarget = askLevelTarget
    }

    /// The passages that earned a level in the session and have it offered, not yet taken.
    public var offered: [FinishedPassage] { passages.filter { $0.newLevel == .offered } }

    /// The passages that earned a level in the session and are trained at it now.
    public var risen: [FinishedPassage] { passages.filter { $0.newLevel == .taken } }

    /// The passages worth repeating, in the order trained.
    public var toRepeat: [FinishedPassage] { passages.filter(\.worthRepeating) }

    /// The most slipped words shown for one passage.
    public static let slippedWordsShown = 5

    /// The summary of the session `sessionId` as of `now` in `zone`, addresses named as
    /// `interfaceLanguage` says for own text. Disk work: run it through `Storage`.
    public static func load(
        _ parts: Storage.Parts,
        _ sessionId: String,
        _ interfaceLanguage: BookNameLanguage,
        now: Int64,
        zone: TimeZone
    ) throws -> FinishSummary {
        let session = try parts.history.session(sessionId)
        // The tests from the session's first on, which its milestone is told apart by.
        let later = try session.first.map { try parts.history.since($0.createdAt) } ?? []
        let days = try parts.history.days(zone, testsFrom: later.map(TestDays(zone, parts.history.session).of).min())
        let copiedAt = try parts.device.oldAppCopiedAt()
        let movedAt = try parts.device.oldAppMovedAt()
        let streakOn = { (tested: HistoryDays, day: LocalDate) in
            HomeSummary.streak(tested, copiedAt: copiedAt, movedAt: movedAt, today: day, zone: zone)
        }
        let outcomes = try parts.history.outcomes(session.map(\.passageId), zone: zone)
        let start = session.map(\.createdAt).min() ?? 0
        let end = session.map(\.createdAt).max() ?? 0
        let settings = try parts.settings.read()
        let passages = try parts.passages.all().map(LevelRise.of(settings).shown)
        let trainedIds = Set(session.map(\.passageId))
        var summary = try of(
            session, passages, streakOn(days, shownDay(session, now: now, zone: zone)), parts.history.testedInOtherSession,
            textOf: try textsToLearn(parts, passages.filter { trainedIds.contains($0.id) }),
            nameOf: nameOf(interfaceLanguage),
            restGrewTo: { passage in restGrewTo(passage, outcomes[passage.id] ?? [], start, end) }
        )
        // Deleted passages count toward milestones too; when a stored passage cannot be read, the
        // milestone is left out rather than the summary.
        let withDeleted: [Passage]?
        do {
            withDeleted = try parts.passages.allWithDeleted()
        } catch is StoredDataError {
            withDeleted = nil
        }
        if let withDeleted {
            summary.milestone = try milestoneOf(days, session, later, parts.history.session, withDeleted, streakOn, now: now, zone: zone)
        }
        summary.haptics = settings.haptics
        summary.askNotifications = try settings.reminders && parts.device.notificationsAskedAt() == nil
        summary.askLevelTarget = asksLevelTarget(
            settings, summary.passages, sessionId: sessionId, askedIn: try parts.device.levelTargetAskedIn())
        if summary.askLevelTarget { try parts.device.setLevelTargetAskedIn(sessionId) }
        return summary
    }

    /// Whether the finish screen of the session `sessionId`, which trained `trained`, asks how far
    /// levels rise by themselves: they do, the person has not chosen, a passage trained is past the
    /// first level, and no other session, `askedIn`, asked before.
    static func asksLevelTarget(_ settings: Settings, _ trained: [FinishedPassage], sessionId: String, askedIn: String?) -> Bool {
        settings.autoLevelUp && settings.levelTarget == nil && (askedIn == nil || askedIn == sessionId)
            && trained.contains { $0.maxLevel > PassageLevel.one.number }
    }

    /// The day the finish screen of the tests `session` shows at `now` in `zone`: the day the last of
    /// them counts for while the training has just ended, though midnight came since; else today.
    static func shownDay(_ session: [HistoryEntry], now: Int64, zone: TimeZone) -> LocalDate {
        guard let last = session.max(by: { $0.createdAt < $1.createdAt }), now - last.finishedAt < lateTrainingMs else {
            return LocalDate.of(now, in: zone)
        }
        return testDay(last.finishedAt, zone: zone) { sessionStart(session, otherwise: last.startedAt) }
    }

    /// The milestone the tests `session` reached, as of `now` in `zone`: the first of those of its
    /// `shownDay`, in `Milestone.allOf`'s order, that was not reached yet before its first test. Tests
    /// after its last one are left out, so a later session's milestone is not this one's. `days`
    /// are the days of every test, `later` holds every test from the session's first on and
    /// `sessionOf` gives a session's tests; `streakOn` gives the days in a row of some days as of
    /// a day. Nil when the session reached none.
    static func milestoneOf(
        _ days: HistoryDays,
        _ session: [HistoryEntry],
        _ later: [HistoryEntry],
        _ sessionOf: @escaping (String) throws -> [HistoryEntry],
        _ passages: [Passage],
        _ streakOn: (HistoryDays, LocalDate) -> Streak,
        now: Int64,
        zone: TimeZone
    ) throws -> Milestone? {
        guard let start = session.map(\.createdAt).min(), let end = session.map(\.createdAt).max() else { return nil }
        let earlier = try days.without(later.filter { $0.createdAt >= start }, zone: zone, sessionOf: sessionOf)
        let until = try days.without(later.filter { $0.createdAt > end }, zone: zone, sessionOf: sessionOf)
        let day = shownDay(session, now: now, zone: zone)
        let before = Milestone.allOf(earlier, passages, streakOn(earlier, day), now: start - 1, zone: zone, today: day)
        return Milestone.allOf(until, passages, streakOn(until, day), now: now, zone: zone, today: day).first { !before.contains($0) }
    }

    /// The rest in days `passage` lengthened to in the session from `start` to `end`, by its tests
    /// `outcomes`; nil when it did not, or when the person set its own days.
    static func restGrewTo(_ passage: Passage, _ outcomes: [TestOutcome], _ start: Int64, _ end: Int64) -> Int? {
        RepeatEvery.days(passage) != nil ? nil : SpacedGap.grewTo(outcomes, start, end)
    }

    /// A passage's address as shown, named as `interfaceLanguage` says for own text.
    static func nameOf(_ interfaceLanguage: BookNameLanguage) -> (Passage) -> String {
        { passage in TranslationNames.title(passage.address, passage.translationId, interfaceLanguage) }
    }

    /// The summary of the tests of one `session`, its passages among `passages`, with `streak`;
    /// `testedElsewhere` tells a passage's tests in other sessions, `textOf` gives a passage's text
    /// for the words that slipped, `nameOf` its address as shown, `restGrewTo` the rest it
    /// lengthened to in the session, nil for none. A passage no longer there is left out, its time
    /// with it.
    public static func of(
        _ session: [HistoryEntry],
        _ passages: [Passage],
        _ streak: Streak,
        _ testedElsewhere: TestedElsewhere,
        textOf: (Passage) -> String,
        nameOf: (Passage) -> String,
        restGrewTo: (Passage) -> Int? = { _ in nil }
    ) throws -> FinishSummary {
        let byId = Dictionary(passages.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        var order: [String] = []
        var trained: [String: [HistoryEntry]] = [:]
        for test in session.enumerated().sorted(by: { ($0.element.createdAt, $0.offset) < ($1.element.createdAt, $1.offset) }).map(
            \.element)
        {
            if trained[test.passageId] == nil { order.append(test.passageId) }
            trained[test.passageId, default: []].append(test)
        }
        let finished = try order.compactMap { id -> FinishedPassage? in
            guard let passage = byId[id], let tests = trained[id], let first = tests.first else { return nil }
            let words = PassageText.words(textOf(passage))
            return FinishedPassage(
                id: passage.id,
                address: nameOf(passage),
                level: passage.level.number,
                maxLevel: passage.maxLevel.number,
                newLevel: try newLevel(passage, first, testedElsewhere),
                timeMs: tests.reduce(0) { $0 + $1.timeMs() },
                worthRepeating: tests.contains { $0.errorCount > 0 },
                slippedWords: slippedWords(tests, words),
                againInDays: restGrewTo(passage)
            )
        }
        return FinishSummary(timeMs: finished.reduce(0) { $0 + $1.timeMs }, streak: streak, passages: finished)
    }

    /// Whether `passage` earned its highest level in the session of `firstTest`, its first test
    /// there, and whether it took it, as `reachedIn` tells. Nil when the session earned no level.
    private static func newLevel(_ passage: Passage, _ firstTest: HistoryEntry, _ testedElsewhere: TestedElsewhere) throws -> NewLevel? {
        if passage.maxLevel == .one { return nil }
        if try !reachedIn(passage, passage.maxLevel, firstTest, testedElsewhere) { return nil }
        if passage.level == passage.maxLevel { return .taken }
        return passage.levelUpAvailable ? .offered : nil
    }

    /// Whether `passage` reached `level` in the session of `firstTest`, its first test there:
    /// after that test, with no test of it in another session, as `testedElsewhere` tells, in
    /// between.
    static func reachedIn(_ passage: Passage, _ level: PassageLevel, _ firstTest: HistoryEntry, _ testedElsewhere: TestedElsewhere) throws
        -> Bool
    {
        guard let reachedAt = passage.levelReachedAt[level] else { return false }
        let from = firstTest.createdAt
        return try reachedAt >= from && !testedElsewhere(passage.id, firstTest.sessionId, from, reachedAt)
    }

    /// The words of a passage, `words`, that slipped in `tests`, in the passage's order, each once
    /// and bare of the marks around it; at most `slippedWordsShown`.
    static func slippedWords(_ tests: [HistoryEntry], _ words: [String]) -> [String] {
        var shown: [String] = []
        for index in slippedIndexes(tests) where words.indices.contains(index) {
            let word = bare(words[index])
            if !word.isEmpty, !shown.contains(word) { shown.append(word) }
            if shown.count == slippedWordsShown { break }
        }
        return shown
    }

    /// The positions, in the passage's order, of the words that slipped in `tests`, each once.
    static func slippedIndexes(_ tests: [HistoryEntry]) -> [Int] {
        Set(tests.flatMap { $0.wrongWords.map(\.index) }).sorted()
    }

    /// Trains each of the passages `ids` at the level it has earned and not yet taken; a passage
    /// that is gone is left gone. Disk work: run it through `Storage`.
    public static func takeLevels(_ parts: Storage.Parts, _ ids: [String]) throws {
        try parts.inTransaction {
            for id in ids {
                guard let saved = try parts.passages.get(id) else { continue }
                let taken = SessionLevels.take(saved)
                if taken != saved { try parts.passages.save(taken) }
            }
        }
    }

    /// `word` without the marks around it, as it is read in a list: no letter or digit is cut.
    private static func bare(_ word: String) -> String {
        let kept = { (character: Character) in character.isLetter || character.isNumber }
        guard let first = word.firstIndex(where: kept), let last = word.lastIndex(where: kept) else { return "" }
        return String(word[first...last])
    }
}

/// A level a passage earned in a session: offered to take, or taken, by itself or by the person.
public enum NewLevel: Hashable, Sendable {
    case offered
    case taken
}

/// One passage trained in a session: its `address` as shown, its `level` and the highest one
/// earned, `maxLevel`, after the session, the level it earned in the session as `newLevel`, nil
/// for none, and how long its tests took. `worthRepeating` when any test of it slipped;
/// `slippedWords` the passage's words that slipped, in the passage's order. `againInDays` when
/// the session lengthened its rest: the days until it comes again.
public struct FinishedPassage: Hashable, Sendable {
    public let id: String
    public let address: String
    public let level: Int
    public let maxLevel: Int
    public let newLevel: NewLevel?
    public let timeMs: Int64
    public let worthRepeating: Bool
    public let slippedWords: [String]
    public let againInDays: Int?

    public init(
        id: String,
        address: String,
        level: Int,
        maxLevel: Int,
        newLevel: NewLevel?,
        timeMs: Int64,
        worthRepeating: Bool,
        slippedWords: [String],
        againInDays: Int? = nil
    ) {
        self.id = id
        self.address = address
        self.level = level
        self.maxLevel = maxLevel
        self.newLevel = newLevel
        self.timeMs = timeMs
        self.worthRepeating = worthRepeating
        self.slippedWords = slippedWords
        self.againInDays = againInDays
    }
}
