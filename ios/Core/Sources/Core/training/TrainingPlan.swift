import Foundation

/// The tests a training session asks: one test for each passage its train mode picks among those
/// that are not archived and have text (see `TrainModePassages.pick`), or a few tests of chosen
/// passages (see `these`). Each is asked at the mode's level, else at the passage's, at most
/// `highestAsked`: level 1 as one of its two kinds, left to chance; level 2 as one of its two
/// kinds, left to chance: placing the text in the address picker, or finding the passage at an
/// address by typing its first words; level 3 by putting missing words back, or, in developer
/// mode and left to chance, its phrases in order; levels 4 and 5 by typing the passage.
public enum TrainingPlan {
    /// The highest level a session asks at.
    public static let highestAsked = PassageLevel.five

    /// The fewest tests a session of chosen passages asks: one passage is asked this many times.
    public static let fewestChosenTests = 3

    /// The mode a session takes when no train mode is turned on: every passage at its own level,
    /// oldest trained first.
    public static let everyPassage = TrainMode(id: "", updatedAt: 0, name: "")

    /// A session's `id` and `tests`, and the way to ask one of them `again` at another level; in
    /// `developerMode` every level can be picked for a test.
    ///
    /// Unchecked sendable: a session is planned on a worker and handed once to the main thread,
    /// which alone uses it from then on.
    public final class Session: @unchecked Sendable {
        public let id: String
        public let tests: [AskedTest]
        public let developerMode: Bool
        private let maker: Maker

        init(_ id: String, _ tests: [AskedTest], _ maker: Maker, developerMode: Bool = false) {
            self.id = id
            self.tests = tests
            self.maker = maker
            self.developerMode = developerMode
        }

        /// This session with developer mode `on` or off, as the settings have it.
        public func inDeveloperMode(_ on: Bool) -> Session { Session(id, tests, maker, developerMode: on) }

        /// A new test for the passage `test` asks, at `level` (at most `highestAsked`); its standing stays.
        public func again(_ test: AskedTest, _ level: PassageLevel) throws(InvalidValue) -> AskedTest {
            try maker.at(test.standing.passage, level, test.standing, developerMode: developerMode)
        }

        /// A new test for `passage` just stepped back a level, at its level, its perfect run broken by the step.
        public func steppedBack(_ passage: Passage) throws(InvalidValue) -> AskedTest {
            try maker.at(passage, passage.level, LevelStanding(passage: passage, perfectRun: 0), developerMode: developerMode)
        }
    }

    /// The highest level asked in two kinds; a chosen passage up to it is asked in both.
    private static let highestOfTwoKinds = PassageLevel.two

    /// Makes a passage's test at a level from the library, text and history a session draws on:
    /// `passages` and those of them `withText`, as `textOf` gives them.
    public final class Maker {
        private let input: TestInput
        private let textOf: (Passage) -> String
        private let languageOf: (Passage) -> BookNameLanguage
        private let random: SeededRandom

        /// Level 1's and level 2's second kinds offer passages by their text: only passages with
        /// text are offered there.
        public let withText: TestInput

        public init(
            _ passages: [Passage],
            _ withText: [Passage],
            _ history: [HistoryEntry],
            textOf: @escaping (Passage) -> String,
            languageOf: @escaping (Passage) -> BookNameLanguage,
            random: SeededRandom
        ) {
            input = TestInput(passages, history, textOf: textOf, random: random)
            self.withText = TestInput(withText, history, textOf: textOf, random: random)
            self.textOf = textOf
            self.languageOf = languageOf
            self.random = random
        }

        private struct KindKey: Hashable {
            let level: PassageLevel
            let passageId: String?
        }

        /// How many more tests of the first kind than of the second were made at a level, of all
        /// passages and of each one by its id.
        private var firstKindLead: [KindKey: Int] = [:]

        /// A test for `passage` at `level`, its level `standing`. Of the two kinds of levels 1 and 2
        /// it is the one the passage was asked less so far, else the one all were, else by chance.
        /// Level 3 asks its "in order" kind, by chance, only in `developerMode`.
        public func at(_ passage: Passage, _ level: PassageLevel, _ standing: LevelStanding, developerMode: Bool = false)
            throws(InvalidValue) -> AskedTest
        {
            let asked = min(level, TrainingPlan.highestAsked)
            let planned: PlannedTest
            switch asked {
            case .five: planned = Level50Generator.create(input, passage)
            case .four: planned = Level40Generator.create(input, passage)
            case .three:
                planned =
                    developerMode && random.nextBoolean()
                    ? Level32Generator.create(input, passage) : Level30Generator.create(input, passage)
            case .two:
                planned = firstKind(passage, asked) ? Level20Generator.create(input, passage) : Level21Generator.create(withText, passage)
            case .one:
                planned = firstKind(passage, asked) ? Level10Generator.create(input, passage) : Level11Generator.create(withText, passage)
            }
            if asked <= TrainingPlan.highestOfTwoKinds {
                // Counted by the kind made: a small library gives the first kind in the second's place.
                let lead = planned.level == .l10 || planned.level == .l20 ? 1 : -1
                firstKindLead[KindKey(level: asked, passageId: nil), default: 0] += lead
                firstKindLead[KindKey(level: asked, passageId: passage.id), default: 0] += lead
            }
            return try ask(planned, passage, standing)
        }

        /// Whether `passage` is asked at `level` in its first kind now.
        private func firstKind(_ passage: Passage, _ level: PassageLevel) -> Bool {
            for key in [KindKey(level: level, passageId: passage.id), KindKey(level: level, passageId: nil)] {
                if let lead = firstKindLead[key], lead != 0 { return lead < 0 }
            }
            return random.nextBoolean()
        }

        /// The test `planned` for `passage` as the screen asks it, the passage's level `standing`.
        public func ask(_ planned: PlannedTest, _ passage: Passage, _ standing: LevelStanding) throws(InvalidValue) -> AskedTest {
            let language = languageOf(passage)
            switch planned.level {
            case .l40, .l50: return AskedTest.typingOf(planned, passage, textOf(passage), language, standing)
            case .l30, .l32: return AskedTest.gapsOf(planned, passage, textOf(passage), language, standing)
            case .l21: return try AskedTest.firstWordsOf(planned, passage, withText.passages, textOf: textOf, language, standing)
            case .l20: return AskedTest.placeOf(planned, passage, textOf(passage), language, standing)
            case .l11: return try AskedTest.textFor(planned, passage, withText.passages, textOf: textOf, language, standing)
            case .l10: return try AskedTest.addressOf(planned, passage, textOf(passage), language, standing)
            }
        }
    }

    /// The live ones of `passages` with text, as `textOf` gives it: the passages a session can ask.
    public static func withText(_ passages: [Passage], _ textOf: (Passage) -> String) -> [Passage] {
        passages.filter { !$0.deleted && !textOf($0).isEmpty }
    }

    /// The tests a session of `passages` learns from, oldest first, read from `history`: of each
    /// passage its newest tests down to the first that breaks its `PerfectRun`, and every test with
    /// a wrong word or address. Disk work: run it through `Storage`.
    public static func historyOf(_ history: HistoryStore, _ passages: [Passage]) throws -> [HistoryEntry] {
        var newest: [HistoryEntry] = []
        for passage in passages {
            newest += try history.newestUntil(passage.id) { !PerfectRun.counts($0, passage) }
        }
        var seen = Set<String>()
        let wrong = try history.withWrongAnswers(passages.map(\.id))
        let distinct = (newest + wrong).filter { seen.insert($0.id).inserted }
        return PassageList.stable(distinct) { $0.createdAt < $1.createdAt }
    }

    /// The session of `mode` for `passages`, whose text `textOf` gives, the archive tags
    /// `archiveTagIds` and the tests `historyOf` gives for the passages asked, with the books
    /// named as `languageOf` says; the passages as the mode orders them, by their `turns` in the
    /// daily session when it trains the oldest trained first.
    public static func session(
        _ passages: [Passage],
        archiveTagIds: Set<String>,
        historyOf: ([Passage]) throws -> [HistoryEntry],
        textOf: @escaping (Passage) -> String,
        languageOf: @escaping (Passage) -> BookNameLanguage,
        random: SeededRandom,
        mode: TrainMode,
        turns: [String: Turn] = [:],
        developerMode: Bool = false
    ) throws -> Session {
        let textual = withText(passages, textOf)
        let trainable = textual.filter { passage in !passage.tagIds.contains { archiveTagIds.contains($0) } }
        let picked = TrainModePassages.pick(mode, trainable, developerMode: developerMode, random: random, turns: turns)
        let history = try historyOf(picked)
        let maker = Maker(passages, textual, history, textOf: textOf, languageOf: languageOf, random: random)
        var tests: [AskedTest] = []
        for passage in picked {
            tests.append(
                try maker.at(passage, mode.testAsLevel ?? passage.level, LevelStanding.of(passage, history), developerMode: developerMode))
        }
        return Session(RecordId.random(), tests, maker, developerMode: developerMode)
    }

    /// The session of the passages `passageIds` alone, archived or not, each at its level: asked
    /// in rounds in the order given, one test each a round, until at least `fewestChosenTests` are
    /// asked and each passage of a level with two kinds had both. A passage gone or without text is left out; none left, no tests. `historyOf` gives
    /// the tests the passages asked learn from.
    public static func these(
        _ passageIds: [String],
        _ passages: [Passage],
        historyOf: ([Passage]) throws -> [HistoryEntry],
        textOf: @escaping (Passage) -> String,
        languageOf: @escaping (Passage) -> BookNameLanguage,
        random: SeededRandom,
        developerMode: Bool = false
    ) throws -> Session {
        let textual = withText(passages, textOf)
        let byId = byIdOf(textual)
        var seen = Set<String>()
        let picked = passageIds.filter { seen.insert($0).inserted }.compactMap { byId[$0] }
        let history = try historyOf(picked)
        let maker = Maker(passages, textual, history, textOf: textOf, languageOf: languageOf, random: random)
        let chosen = picked.map { ($0, LevelStanding.of($0, history)) }
        let rounds = chosen.isEmpty ? 0 : (fewestChosenTests + chosen.count - 1) / chosen.count
        var tests: [AskedTest] = []
        for round in 0..<max(rounds, 2) {
            for (passage, standing) in chosen where round < rounds || passage.level <= highestOfTwoKinds {
                tests.append(try maker.at(passage, passage.level, standing, developerMode: developerMode))
            }
        }
        return Session(RecordId.random(), tests, maker, developerMode: developerMode)
    }

    /// The session `saved` again, each test asked as it was planned, for the passages as they are
    /// now. A test whose passage is gone or has no text fails it with an `InvalidValue`.
    /// `historyOf` gives the tests the passages asked learn from.
    public static func restored(
        _ saved: SavedTraining,
        _ passages: [Passage],
        historyOf: ([Passage]) throws -> [HistoryEntry],
        textOf: @escaping (Passage) -> String,
        languageOf: @escaping (Passage) -> BookNameLanguage,
        random: SeededRandom
    ) throws -> Session {
        let textual = withText(passages, textOf)
        let byId = byIdOf(textual)
        var asked: [(SavedTraining.Test, Passage)] = []
        for test in saved.tests {
            guard let passage = byId[test.planned.passageId] else { throw InvalidValue("a saved test's passage is gone or has no text") }
            asked.append((test, passage))
        }
        var seen = Set<String>()
        let askedPassages = asked.map { $0.1 }.filter { seen.insert($0.id).inserted }
        let askedHistory = try historyOf(askedPassages)
        let maker = Maker(passages, textual, askedHistory, textOf: textOf, languageOf: languageOf, random: random)
        var tests: [AskedTest] = []
        for (test, passage) in asked {
            tests.append(try maker.ask(test.planned, passage, LevelStanding(passage: passage, perfectRun: test.perfectRun)))
        }
        return Session(saved.sessionId, tests, maker)
    }

    /// The session for the passages saved in `parts`: the `saved` one again when it can be built
    /// again, else of the passages `passageIds` alone when any are given, else of the train mode
    /// chosen last, the first one turned on when that one is not, or `everyPassage` when none is.
    /// Passages are due as of `now` in `zone`. Disk work: run it through `Storage`.
    public static func load(
        _ parts: Storage.Parts,
        interfaceLanguage: BookNameLanguage,
        now: Int64,
        zone: TimeZone,
        passageIds: [String] = [],
        saved: SavedTraining? = nil,
        random: SeededRandom = SeededRandom()
    ) throws -> Session {
        let settings = try parts.settings.read()
        let passages = try parts.passages.all().map(LevelRise.of(settings).shown)
        let textOf = try textsToLearn(parts, passages)
        let languageOf = { (passage: Passage) in TranslationNames.language(passage.translationId, interfaceLanguage) }
        let history = { (asked: [Passage]) throws -> [HistoryEntry] in try historyOf(parts.history, asked) }
        if let saved {
            // A session whose passages changed under it is planned anew; the screen sees the new id.
            do {
                return try restored(saved, passages, historyOf: history, textOf: textOf, languageOf: languageOf, random: random)
                    .inDeveloperMode(settings.developerMode)
            } catch is InvalidValue {}
        }
        if !passageIds.isEmpty {
            return try these(
                passageIds, passages, historyOf: history, textOf: textOf, languageOf: languageOf, random: random,
                developerMode: settings.developerMode
            )
        }
        let modes = try parts.trainModes.all().filter { $0.enabled }
        let mode = modes.first { $0.id == settings.activeTrainModeId } ?? modes.first ?? everyPassage
        let tags = try parts.tags.all()
        let archiveTagIds = Set(tags.filter { $0.name == Tag.archivedName }.map(\.id))
        var turns: [String: Turn] = [:]
        if mode.order == .oldestTrained {
            let outcomes = try parts.history.outcomes(passages.map(\.id), zone: zone)
            let slips = try parts.history.recentSlips(DailyMix.recentTests)
            turns = DailyMix.turns(passages, outcomes: outcomes, slips: slips, today: LocalDate.of(now, in: zone))
        }
        return try session(
            passages, archiveTagIds: archiveTagIds, historyOf: history, textOf: textOf, languageOf: languageOf, random: random,
            mode: mode, turns: turns, developerMode: settings.developerMode
        )
    }

    /// `passages` by id; of two with one id, the later.
    private static func byIdOf(_ passages: [Passage]) -> [String: Passage] {
        var byId: [String: Passage] = [:]
        for passage in passages { byId[passage.id] = passage }
        return byId
    }
}
