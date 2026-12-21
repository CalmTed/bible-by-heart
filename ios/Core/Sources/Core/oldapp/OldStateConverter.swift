/// The old app's records, turned into the app's own: every record gets a fresh random id, and
/// every reference between them (a passage's tags, a test's passage and session, a train mode's
/// translation) points to the new ids.
///
/// A translation with a text source is referred to by that source's id (`esv`, `ukr-turk`, …).
/// An old translation with none (one the person named, or the old built-in name that had none) is
/// own text: its passages and train modes refer to no translation.
///
/// An ESV passage keeps no text of its own: the old text is in `esvTexts`, by passage id, for the
/// move to hand to the text cache as far as the ESV limit allows.
public struct OldAppData: Equatable, Sendable {
    public let passages: [Passage]
    public let tags: [Tag]
    public let trainModes: [TrainMode]
    public let settings: Settings
    public let history: [HistoryEntry]
    public let esvTexts: [String: String]

    public init(
        passages: [Passage],
        tags: [Tag],
        trainModes: [TrainMode],
        settings: Settings,
        history: [HistoryEntry],
        esvTexts: [String: String] = [:]
    ) {
        self.passages = passages
        self.tags = tags
        self.trainModes = trainModes
        self.settings = settings
        self.history = history
        self.esvTexts = esvTexts
    }
}

/// An old state that cannot be converted; `message` names the record and what is wrong, for a report.
public struct OldStateException: Error, Equatable, CustomStringConvertible {
    public let message: String

    public init(_ message: String) { self.message = message }

    public var description: String { message }
}

/// Converts an old state (the `rawData` of the old app's `data` value), first bringing an older
/// shape up to `0.1.1` with `OldStateUpgrade`. Pure: it reads only `state` and makes ids with
/// `newId`, so it runs anywhere and twice gives the same records but for the ids; a test's id
/// is made from what it holds (`OldTestIds`), so it is the same every time. Any record it
/// cannot read stops it with an `OldStateException`: a record is never dropped or guessed at.
///
/// Not carried over: the unfinished training session (`testsActive`), the passage-list filters
/// and sort, the stats range, reminder times, and fields the old app never read.
public enum OldStateConverter {
    /// `now` stamps the records that hold no time of their own (tags, train modes, settings).
    public static func convert(_ state: JsonObject, now: Int64, newId: @escaping () -> String = RecordId.random) throws -> OldAppData {
        try Conversion(try OldStateUpgrade.toCurrent(state, now: now), now: now, newId: newId).run()
    }

    private final class Conversion {
        private let state: JsonObject
        private let now: Int64
        private let newId: () -> String
        private let settingsJson: JsonObject
        /// Tag names in the order they were first met, and their new ids.
        private var tagNames: [String] = []
        private var tagIdsByName: [String: String] = [:]
        private var passageIds: [Int64: String] = [:]
        private var sessionIds: [Int64: String] = [:]
        /// The text source of each old translation id; nil for one with none, which is own text.
        private var translationIds: [Int64: String?] = [:]
        private var esvTexts: [String: String] = [:]

        init(_ state: JsonObject, now: Int64, newId: @escaping () -> String) throws {
            self.state = state
            self.now = now
            self.newId = newId
            settingsJson = try state.object("settings", at: "state")
        }

        func run() throws -> OldAppData {
            try readTranslations()
            let passagesJson = try state.list("passages", at: "state")
            for (i, p) in passagesJson.enumerated() {
                let id = try p.object(at: "passages[\(i)]").long("id", at: "passages[\(i)]")
                if passageIds.updateValue(newId(), forKey: id) != nil {
                    throw OldStateException("passages[\(i)]: passage id \(id) appears twice")
                }
            }
            var passages: [Passage] = []
            for (i, p) in passagesJson.enumerated() {
                passages.append(try passage(try p.object(at: "passages[\(i)]"), at: "passages[\(i)]"))
            }
            var modes: [(oldId: Int64, mode: TrainMode)] = []
            for (i, m) in try settingsJson.list("trainModesList", at: "settings").enumerated() {
                let mode = try m.object(at: "trainModesList[\(i)]")
                modes.append((try mode.long("id", at: "trainModesList[\(i)]"), try trainMode(mode, at: "trainModesList[\(i)]")))
            }
            var seen = Set<Int64>()
            if let twice = modes.first(where: { !seen.insert($0.oldId).inserted }) {
                throw OldStateException("trainModesList: train mode id \(twice.oldId) appears twice")
            }
            let converted = try settings(Dictionary(uniqueKeysWithValues: modes.map { ($0.oldId, $0.mode.id) }), passages)
            var history: [HistoryEntry] = []
            for (i, t) in try state.list("testsHistory", at: "state").enumerated() {
                history.append(try historyEntry(try t.object(at: "testsHistory[\(i)]"), at: "testsHistory[\(i)]"))
            }
            let tags = tagNames.compactMap { name in tagIdsByName[name].map { Tag(id: $0, updatedAt: now, name: name) } }
            return OldAppData(
                passages: passages, tags: tags, trainModes: modes.map(\.mode), settings: converted, history: OldTestIds.of(history),
                esvTexts: esvTexts
            )
        }

        private func readTranslations() throws {
            for (i, t) in try settingsJson.list("translations", at: "settings").enumerated() {
                let at = "translations[\(i)]"
                let translation = try t.object(at: at)
                let oldId = try translation.long("id", at: at)
                if translationIds.keys.contains(oldId) { throw OldStateException("\(at): translation id \(oldId) appears twice") }
                translationIds[oldId] = .some(try translation.textOrNil("sourceId", at: at))
            }
        }

        /// The new id of an old translation id: its text source's; nil for none, for one with no
        /// text source, and for one no longer listed, which the old app shows as none.
        private func translationId(_ old: Int64?) -> String? {
            guard let old, let source = translationIds[old] else { return nil }
            return source
        }

        private func tagId(_ name: String) -> String {
            if let id = tagIdsByName[name] { return id }
            let id = newId()
            tagNames.append(name)
            tagIdsByName[name] = id
            return id
        }

        private func tagIds(_ names: [JsonValue], at: String) throws -> [String] {
            var distinct: [String] = []
            for (i, n) in names.enumerated() {
                let name = try n.text(at: "\(at)[\(i)]")
                if !name.isEmpty && !distinct.contains(name) { distinct.append(name) }
            }
            return distinct.map { tagId($0) }
        }

        /// A passage deleted since keeps its history: its tests point to one id made for it.
        private func passageId(_ old: Int64) -> String {
            if let id = passageIds[old] { return id }
            let id = newId()
            passageIds[old] = id
            return id
        }

        private func passage(_ p: JsonObject, at: String) throws -> Passage {
            let createdAt = try p.longOrNil("dateCreated", at: at) ?? 0
            let upgradeDates = try p.objectOrNil("upgradeDates", at: at)
            let id = passageId(try p.long("id", at: at))
            let translation = translationId(try p.longOrNil("verseTranslation", at: at))
            let text = try p.text("verseText", at: at)
            let esv = translation == TranslationText.esv
            if esv && !text.allSatisfy(\.isWhitespace) { esvTexts[id] = text }
            var levelReachedAt: [PassageLevel: Int64] = [:]
            for level in PassageLevel.allCases {
                if let time = try upgradeDates?.longOrNil(String(level.number), at: "\(at).upgradeDates"), time > 0 {
                    levelReachedAt[level] = time
                }
            }
            let address = try OldStateConverter.address(try p.object("address", at: at), at: "\(at).address")
            let tags = try tagIds(try p.listOrNil("tags", at: at) ?? [], at: "\(at).tags")
            let level = try OldStateConverter.level(try p.longOrNil("selectedLevel", at: at), at: "\(at).selectedLevel") ?? .one
            let maxLevel = try OldStateConverter.level(try p.longOrNil("maxLevel", at: at), at: "\(at).maxLevel") ?? .one
            let repeatEveryDays = try p.longOrNil("minIntervalDaysNum", at: at).map {
                try OldStateConverter.int($0, at: "\(at).minIntervalDaysNum")
            }
            do {
                return try Passage(
                    id: id,
                    updatedAt: max(createdAt, try p.longOrNil("dateEdited", at: at) ?? 0),
                    createdAt: createdAt,
                    translationId: translation,
                    address: address,
                    text: esv ? "" : text,
                    tagIds: tags,
                    level: level,
                    maxLevel: maxLevel,
                    levelUpAvailable: try p.booleanOrNil("isNewLevelAwalible", at: at) ?? false,
                    levelReachedAt: levelReachedAt,
                    repeatEveryDays: repeatEveryDays,
                    repeatReminderOn: try p.booleanOrNil("isReminderOn", at: at) ?? false,
                    collapsed: try p.booleanOrNil("isCollapsed", at: at) ?? false
                )
            } catch let invalid as InvalidValue {
                throw OldStateException("\(at): \(invalid)")
            }
        }

        private func trainMode(_ m: JsonObject, at: String) throws -> TrainMode {
            let translation = try m.longOrNil("translation", at: at).flatMap { $0 == 0 ? nil : $0 }
            return TrainMode(
                id: newId(),
                updatedAt: now,
                name: try m.text("name", at: at),
                builtIn: !(try m.booleanOrNil("editable", at: at) ?? true),
                enabled: try m.booleanOrNil("enabled", at: at) ?? true,
                sessionLength: try sessionLength(m["length"], at: "\(at).length"),
                translationId: translationId(translation),
                includeTagIds: try tagIds(try m.listOrNil("includeTags", at: at) ?? [], at: "\(at).includeTags"),
                excludeTagIds: try tagIds(try m.listOrNil("excludeTags", at: at) ?? [], at: "\(at).excludeTags"),
                testAsLevel: try OldStateConverter.level(try m.longOrNil("testAsLevel", at: at), at: "\(at).testAsLevel"),
                order: try m.textOrNil("sort", at: at).map { try order($0, at: "\(at).sort") } ?? .oldestTrained
            )
        }

        /// The old length: a number until the person edits it, then a string (`"5"` … `"19"`, or
        /// `"Infinity"`). `Infinity` and any falsy value mean every passage the mode takes.
        private func sessionLength(_ value: JsonValue?, at: String) throws -> Int? {
            switch value {
            case nil, .null, .string(""), .string("Infinity"): return nil
            case .integer(let number):
                let length = try OldStateConverter.int(number, at: at)
                return length > 0 ? length : nil
            case .string(let text):
                guard let length = Int(text), length > 0 else { throw OldStateException("\(at): not a length: \(text)") }
                return length
            case let other?: throw OldStateException("\(at): not a length: \(other.oldText)")
            }
        }

        private func order(_ code: String, at: String) throws -> PassageOrder {
            switch code {
            case "address": return .address
            case "resentlyCreated": return .recentlyCreated
            case "oldestToTrain": return .oldestTrained
            case "selectedLevel": return .level
            case "maxLevel": return .maxLevel
            default: throw OldStateException("\(at): unknown order \(code)")
            }
        }

        private func settings(_ trainModeIds: [Int64: String], _ passages: [Passage]) throws -> Settings {
            let s = settingsJson
            let at = "settings"
            let defaults = Settings()
            let langCode = try s.textOrNil("langCode", at: at)
            let theme = try s.textOrNil("theme", at: at)
            let language: AppLanguage? =
                switch langCode {
                case "en": .english
                case "ua": .ukrainian
                default: nil
                }
            let appearance: Appearance =
                switch theme {
                case "dark": .dark
                case "light": .light
                default: .system
                }
            let swipeTag = try s.textOrNil("leftSwipeTag", at: at).flatMap { $0.isEmpty ? nil : $0 }
            return Settings(
                language: language,
                appearance: appearance,
                haptics: try s.booleanOrNil("hapticsEnabled", at: at) ?? defaults.haptics,
                autoLevelUp: try s.booleanOrNil("autoIncreaseLevel", at: at) ?? defaults.autoLevelUp,
                levelTarget: passages.map(\.maxLevel).max().flatMap(LevelTarget.reaching),
                swipeTagId: swipeTag.map { tagId($0) },
                reminders: try s.booleanOrNil("remindersEnabled", at: at) ?? defaults.reminders,
                smartReminderTime: try s.booleanOrNil("remindersSmartTime", at: at) ?? defaults.smartReminderTime,
                weeklyMetric: try s.textOrNil("homeScreenWeeklyMetric", at: at).flatMap(WeeklyMetric.of) ?? defaults.weeklyMetric,
                activeTrainModeId: try s.longOrNil("activeTrainModeId", at: at).flatMap { trainModeIds[$0] },
                developerMode: try s.booleanOrNil("devModeEnabled", at: at) ?? defaults.developerMode
            )
        }

        private func historyEntry(_ t: JsonObject, at: String) throws -> HistoryEntry {
            var tries: [TestTry] = []
            for (i, pair) in try t.list("td", at: at).enumerated() {
                let times = try pair.list(at: "\(at).td[\(i)]")
                guard times.count == 2 else { throw OldStateException("\(at).td[\(i)]: a try is a start and a finish") }
                tries.append(
                    TestTry(startedAt: try times[0].long(at: "\(at).td[\(i)]"), finishedAt: try times[1].long(at: "\(at).td[\(i)]")))
            }
            guard let last = tries.last else { throw OldStateException("\(at): a test with no tries") }
            // Made from what the test holds once the whole list is read: OldTestIds.
            let id = ""
            let levelCode = try t.long("l", at: at)
            guard let level = TestLevel.allCases.first(where: { Int64($0.code) == levelCode }) else {
                throw OldStateException("\(at): unknown test level \(levelCode)")
            }
            let sessionId = try sessionIdOf(try t.long("si", at: at))
            let passage = passageId(try t.long("pi", at: at))
            let asked = try question(try t.objectOrNil("d", at: at) ?? JsonObject(), at: "\(at).d")
            let errorCount = try t.longOrNil("en", at: at).map { try OldStateConverter.int($0, at: "\(at).en") } ?? 0
            var errorKinds: [TestErrorKind] = []
            for (i, kind) in (try t.listOrNil("et", at: at) ?? []).enumerated() {
                errorKinds.append(try errorKind(try kind.text(at: "\(at).et[\(i)]"), at: "\(at).et[\(i)]"))
            }
            var wrongAddresses: [Address] = []
            for (i, a) in (try t.listOrNil("wa", at: at) ?? []).enumerated() {
                wrongAddresses.append(try OldStateConverter.address(try a.object(at: "\(at).wa[\(i)]"), at: "\(at).wa[\(i)]"))
            }
            var wrongPassageIds: [String] = []
            for (i, p) in (try t.listOrNil("wp", at: at) ?? []).enumerated() {
                wrongPassageIds.append(passageId(try p.long(at: "\(at).wp[\(i)]")))
            }
            var wrongWords: [WrongWord] = []
            for (i, w) in (try t.listOrNil("ww", at: at) ?? []).enumerated() {
                let pair = try w.list(at: "\(at).ww[\(i)]")
                guard pair.count == 2 else { throw OldStateException("\(at).ww[\(i)]: a wrong word is an index and a text") }
                let index = try OldStateConverter.int(try pair[0].long(at: "\(at).ww[\(i)]"), at: "\(at).ww[\(i)]")
                wrongWords.append(WrongWord(index: index, given: try pair[1].text(at: "\(at).ww[\(i)]")))
            }
            return HistoryEntry(
                id: id,
                createdAt: last.finishedAt,
                sessionId: sessionId,
                passageId: passage,
                level: level,
                tries: tries,
                question: asked,
                errorCount: errorCount,
                errorKinds: errorKinds,
                wrongAddresses: wrongAddresses,
                wrongPassageIds: wrongPassageIds,
                wrongWords: wrongWords
            )
        }

        private func sessionIdOf(_ old: Int64) throws -> String {
            if let id = sessionIds[old] { return id }
            let id = newId()
            sessionIds[old] = id
            return id
        }

        private func question(_ d: JsonObject, at: String) throws -> TestQuestion {
            var addressOptions: [Address] = []
            for (i, a) in (try d.listOrNil("addressOptions", at: at) ?? []).enumerated() {
                addressOptions.append(
                    try OldStateConverter.address(try a.object(at: "\(at).addressOptions[\(i)]"), at: "\(at).addressOptions[\(i)]"))
            }
            var passageOptionIds: [String] = []
            for (i, p) in (try d.listOrNil("passagesOptions", at: at) ?? []).enumerated() {
                passageOptionIds.append(
                    passageId(try p.object(at: "\(at).passagesOptions[\(i)]").long("id", at: "\(at).passagesOptions[\(i)]")))
            }
            var missingWords: [Int] = []
            for (i, w) in (try d.listOrNil("missingWords", at: at) ?? []).enumerated() {
                missingWords.append(try OldStateConverter.int(try w.long(at: "\(at).missingWords[\(i)]"), at: "\(at).missingWords[\(i)]"))
            }
            return TestQuestion(
                addressOptions: addressOptions,
                passageOptionIds: passageOptionIds,
                missingWords: missingWords,
                showsAddress: try d.booleanOrNil("showAddressOrFirstWords", at: at),
                sentences: try sentences(try d.listOrNil("sentenceRange", at: at), at: at)
            )
        }

        /// The old range is [from, to) over the sentences, and an empty list means the whole
        /// passage. A range that holds no sentence asks none apart, so it is the whole passage too.
        private func sentences(_ range: [JsonValue]?, at: String) throws -> ClosedRange<Int>? {
            guard let range, !range.isEmpty else { return nil }
            guard range.count == 2 else { throw OldStateException("\(at).sentenceRange: not a range") }
            let from = try OldStateConverter.int(try range[0].long(at: at), at: at)
            let to = try OldStateConverter.int(try range[1].long(at: at), at: at)
            return to > from ? from...(to - 1) : nil
        }

        private func errorKind(_ code: String, at: String) throws -> TestErrorKind {
            switch code {
            case "wrongAddressToVerse": return .wrongAddressForText
            case "wrongVerseToAddress": return .wrongTextForAddress
            case "wrongWord": return .wrongWord
            case "wrongFirstWord": return .wrongFirstWord
            case "moreThenOneCharacter": return .moreThanOneCharacter
            case "downgrading": return .levelDown
            case "other": return .other
            default: throw OldStateException("\(at): unknown error type \(code)")
            }
        }
    }

    /// An old address: 0-based chapters and verses. A missing end means one verse, and so does an
    /// end equal to the start, which older passages store.
    static func address(_ a: JsonObject, at: String) throws -> Address {
        let book = try int(try a.long("bookIndex", at: at), at: at)
        let startChapter = try int(try a.long("startChapterNum", at: at), at: at) + 1
        let startVerse = try int(try a.long("startVerseNum", at: at), at: at) + 1
        let endChapter = try a.longOrNil("endChapterNum", at: at).map { try int($0, at: at) + 1 }
        let endVerse = try a.longOrNil("endVerseNum", at: at).map { try int($0, at: at) + 1 }
        let single = endChapter == startChapter && endVerse == startVerse
        do {
            return single
                ? try Address(book: book, startChapter: startChapter, startVerse: startVerse)
                : try Address(book: book, startChapter: startChapter, startVerse: startVerse, endChapter: endChapter, endVerse: endVerse)
        } catch {
            throw OldStateException("\(at): \(error)")
        }
    }

    private static func level(_ number: Int64?, at: String) throws -> PassageLevel? {
        guard let number else { return nil }
        guard let level = PassageLevel.allCases.first(where: { Int64($0.number) == number }) else {
            throw OldStateException("\(at): no level \(number)")
        }
        return level
    }

    private static func int(_ value: Int64, at: String) throws -> Int {
        guard let number = Int32(exactly: value) else { throw OldStateException("\(at): too large: \(value)") }
        return Int(number)
    }
}
