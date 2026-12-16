/// Brings an old state of any shape the old app wrote (`0.0.4` … `0.1.0`) up to `0.1.1`, one
/// version at a time, the way the old app did on its own start. Each step changes what its version
/// changed and carries the rest as it is. Only what `OldStateConverter` reads is built: fields a
/// later step drops (account, sync, filters added later) are not.
///
/// Where the old steps lost what a person had, the person's data wins:
/// - a state from before `0.0.7` gets the translations a `0.0.7` install shipped with (ESV as 1,
///   the Ukrainian name `UCVNTR` as 2), so its passages keep naming them;
/// - `autoIncreeseLevel`, the spelling up to `0.0.8`, is carried as `autoIncreaseLevel`;
/// - a `0.0.7` test with no tries list gets its start and finish as one try.
public enum OldStateUpgrade {
    public static let current = "0.1.1"

    /// `now` dates the highest level of a passage with no history that shows when it got there.
    public static func toCurrent(_ state: JsonObject, now: Int64) throws -> JsonObject {
        var state = state
        while true {
            switch state["version"] {
            case .string(current): return state
            case .string("0.0.4"), .string("0.0.5"), .string("0.0.6"): state = try to007(state)
            case .string("0.0.7"): state = try to008(state)
            case .string("0.0.8"): state = try to009(state, now: now)
            case .string("0.0.9"): state = to010(state)
            case .string("0.1.0"): state = try to011(state)
            case let version:
                throw OldStateException("state version \(version?.oldText ?? "null") is not one the old app wrote")
            }
        }
    }

    /// `0.0.7` gathered the settings, kept at the top until then, into one object.
    private static func to007(_ s: JsonObject) throws -> JsonObject {
        var settings = JsonObject()
        if let langCode = s.present("langCode"), langCode != .string("") { settings["langCode"] = langCode }
        settings["theme"] = s.present("theme").flatMap { $0 == .string("") ? nil : $0 } ?? .string("auto")
        settings["hapticsEnabled"] = .boolean(true)
        settings["autoIncreeseLevel"] = .boolean(false)
        settings["leftSwipeTag"] = .string(archived)
        settings["remindersEnabled"] = .boolean(true)
        settings["remindersSmartTime"] = .boolean(true)
        settings["remindersList"] = .array([])
        settings["trainModesList"] = .array([])
        settings["translations"] = .array([
            translation(id: 1, name: "ESV", language: "en"),
            translation(id: 2, name: "UCVNTR", language: "ua"),
        ])
        settings["homeScreenWeeklyMetric"] = .string("verses")
        var history: [JsonValue] = []
        for (i, t) in try s.list("testsHistory", at: "state").enumerated() {
            let at = "testsHistory[\(i)]"
            let test = try t.object(at: at)
            let tries = try oneTry(test, at: at)
            history.append(.object(test.with(("triesDuration", tries), ("isFinished", .boolean(true)))))
        }
        return s.with(
            ("version", .string("0.0.7")),
            ("settings", .object(settings)),
            ("testsHistory", .array(history)),
            ("testsActive", .array([])),
            ("langCode", nil),
            ("theme", nil),
            ("devMode", nil),
            ("chapterNumbering", nil),
            ("reminderTimes", nil)
        )
    }

    /// `0.0.8` kept only finished tests, without their question data, and added train modes.
    private static func to008(_ s: JsonObject) throws -> JsonObject {
        var history: [JsonValue] = []
        for (i, t) in try s.list("testsHistory", at: "state").enumerated() {
            let at = "testsHistory[\(i)]"
            let test = try t.object(at: at)
            guard try test.booleanOrNil("isFinished", at: at) == true else { continue }
            let tries = try test.present("triesDuration") ?? oneTry(test, at: at)
            history.append(.object(test.with(("testData", .object(JsonObject())), ("triesDuration", tries))))
        }
        let settings = try s.object("settings", at: "state")
        let langCode = try settings.textOrNil("langCode", at: "settings")
        return s.with(
            ("version", .string("0.0.8")),
            ("lastBackup", .integer(0)),
            ("testsHistory", .array(history)),
            ("testsActive", .array([])),
            (
                "settings",
                .object(
                    settings.with(
                        ("trainModesList", .array([defaultTrainMode(langCode)])),
                        ("activeTrainModeId", .integer(defaultTrainModeId))
                    ))
            )
        )
    }

    /// `0.0.9` wrote history in short keys, dropped the tests of deleted passages, and dated each
    /// level a passage reached: level 1 by its creation, a higher one by the test before the first
    /// test at that level (by when its first try finished), the highest one by `now` if no test
    /// shows it.
    private static func to009(_ s: JsonObject, now: Int64) throws -> JsonObject {
        var history: [JsonObject] = []
        for (i, t) in try s.list("testsHistory", at: "state").enumerated() {
            history.append(try t.object(at: "testsHistory[\(i)]"))
        }
        var withFinish: [(test: JsonObject, finish: Int64, index: Int)] = []
        for (i, test) in history.enumerated() {
            if let finish = try firstFinish(test, at: "testsHistory[\(i)]") { withFinish.append((test, finish, i)) }
        }
        // Stable, as Kotlin's sortedBy: tests finished at one time keep their order.
        let byFirstFinish = withFinish.sorted { ($0.finish, $0.index) < ($1.finish, $1.index) }

        var passages: [JsonObject] = []
        for (i, p) in try s.list("passages", at: "state").enumerated() {
            let at = "passages[\(i)]"
            let passage = try p.object(at: at)
            let id = try passage.long("id", at: at)
            let created = try passage.longOrNil("dateCreated", at: at)
            var reached: [Int64: Int64] = [1: created ?? 0, 2: 0, 3: 0, 4: 0, 5: 0]
            var previousFinish: Int64?
            for (test, finish, _) in byFirstFinish where test.present("passageId") == .integer(id) {
                let level = passageLevel(test.present("level"))
                if reached[level] == 0 { reached[level] = previousFinish ?? finish }
                previousFinish = finish
            }
            if let max = try passage.longOrNil("maxLevel", at: at) {
                guard reached[max] != nil else { throw OldStateException("\(at).maxLevel: no level \(max)") }
                // Level 1 belongs to the creation date; with none, the old app left it undated.
                if reached[max] == 0 && !(max == 1 && created == nil) { reached[max] = now }
            }
            let dates = JsonObject((1...5).map { level in (String(level), JsonValue.integer(reached[Int64(level)] ?? 0)) })
            passages.append(passage.with(("upgradeDates", .object(dates))))
        }
        let passageIds = passages.map { $0["id"] }

        var kept: [JsonValue] = []
        for (i, test) in history.enumerated() {
            guard try test.booleanOrNil("isFinished", at: "testsHistory[\(i)]") == true,
                passageIds.contains(test.present("passageId"))
            else { continue }
            let errorType = test.present("errorType").flatMap { $0 == .string("") ? nil : $0 }
            kept.append(
                .object(
                    JsonObject([
                        ("i", test.orNull("id")),
                        ("si", test.orNull("sessionId")),
                        ("pi", test.orNull("passageId")),
                        ("td", test.orNull("triesDuration")),
                        ("l", test.orNull("level")),
                        ("en", test.orNull("errorNumber")),
                        ("et", .array(errorType.map { [$0] } ?? [])),
                        ("wa", test.orNull("wrongAddress")),
                        ("wp", test.orNull("wrongPassagesId")),
                        ("ww", test.orNull("wrongWords")),
                    ])))
        }

        let from = try s.object("settings", at: "state")
        var settings = JsonObject()
        for key in [
            "langCode", "theme", "hapticsEnabled", "leftSwipeTag", "remindersEnabled", "remindersSmartTime",
            "remindersList", "translations", "homeScreenWeeklyMetric", "trainModesList", "activeTrainModeId",
        ] {
            if let value = from.present(key) { settings[key] = value }
        }
        settings["devModeEnabled"] = .boolean(false)
        if let autoLevelUp = from.present("autoIncreaseLevel") ?? from.present("autoIncreeseLevel") {
            settings["autoIncreaseLevel"] = autoLevelUp
        }
        return s.with(
            ("version", .string("0.0.9")),
            ("passages", .array(passages.map(JsonValue.object))),
            ("testsHistory", .array(kept)),
            ("testsActive", .array([])),
            ("settings", .object(settings)),
            ("userId", nil)
        )
    }

    /// `0.1.0` changed only the account data, which is not carried over.
    private static func to010(_ s: JsonObject) -> JsonObject {
        s.with(("version", .string("0.1.0")), ("testsActive", .array([])))
    }

    /// `0.1.1` named each translation's text source: before it, only the built-in ESV, always id 1, had one.
    private static func to011(_ s: JsonObject) throws -> JsonObject {
        let settings = try s.object("settings", at: "state")
        var translations: [JsonValue] = []
        for (i, t) in try settings.list("translations", at: "settings").enumerated() {
            let at = "translations[\(i)]"
            let translation = try t.object(at: at)
            let editable = try translation.booleanOrNil("editable", at: at)
            let esv = translation.present("id") == .integer(1) && editable != true
            translations.append(.object(translation.with(("sourceId", esv ? .string("esv") : .null))))
        }
        return s.with(
            ("version", .string(current)),
            ("settings", .object(settings.with(("translations", .array(translations)))))
        )
    }

    private static let archived = "Archived"
    private static let defaultTrainModeId: Int64 = 3

    private static func translation(id: Int64, name: String, language: String) -> JsonValue {
        .object(
            JsonObject([
                ("id", .integer(id)),
                ("editable", .boolean(false)),
                ("name", .string(name)),
                ("addressLanguage", .string(language)),
            ]))
    }

    /// The built-in train mode the old app added in `0.0.8`, named as it named it in the person's language.
    private static func defaultTrainMode(_ langCode: String?) -> JsonValue {
        .object(
            JsonObject([
                ("id", .integer(defaultTrainModeId)),
                ("editable", .boolean(false)),
                ("name", .string(langCode == "ua" ? "Звичайний режим" : "Default training mode")),
                ("enabled", .boolean(true)),
                ("length", .integer(10)),
                ("translation", .integer(0)),
                ("includeTags", .array([])),
                ("excludeTags", .array([.string(archived)])),
                ("testAsLevel", .null),
                ("sort", .string("oldestToTrain")),
            ]))
    }

    /// A test from before tries were kept: its start and finish as the one try.
    private static func oneTry(_ test: JsonObject, at: String) throws -> JsonValue {
        .array([.array([.integer(try test.long("dateStarted", at: at)), .integer(try test.long("dateFinished", at: at))])])
    }

    /// When the test's first try finished; nil for a test with no tries, which dates no level.
    private static func firstFinish(_ test: JsonObject, at: String) throws -> Int64? {
        guard let first = try test.listOrNil("triesDuration", at: at)?.first else { return nil }
        let times = try first.list(at: "\(at).triesDuration[0]")
        guard times.count == 2 else { throw OldStateException("\(at).triesDuration[0]: a try is a start and a finish") }
        return try times[1].long(at: "\(at).triesDuration[0]")
    }

    /// The passage level a test level trains; the old app took an unknown one as level 1.
    private static func passageLevel(_ testLevel: JsonValue?) -> Int64 {
        guard case .integer(let level) = testLevel else { return 1 }
        switch level {
        case 20, 21: return 2
        case 30: return 3
        case 40: return 4
        case 50: return 5
        default: return 1
        }
    }
}
