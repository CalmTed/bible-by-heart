/// The settings, one row per setting: its `Settings.Key` code, its value as JSON text and its own
/// `updatedAt`. Disk work: run it on the task executor, through `Storage`.
///
/// A row whose key this app version does not know (a setting from a newer version, synced in) is
/// kept and skipped.
public final class SettingsStore {
    private let db: SqlDatabase
    private let clock: @Sendable () -> Int64
    private let writes: LocalWrites

    init(_ db: SqlDatabase, clock: @escaping @Sendable () -> Int64, writes: LocalWrites = LocalWrites()) {
        self.db = db
        self.clock = clock
        self.writes = writes
    }

    /// The stored settings; a setting never stored has its default.
    public func read() throws -> Settings {
        var settings = Settings()
        for (code, row) in try storedRows() {
            guard let key = Settings.Key.of(code) else { continue }
            let value: JsonValue
            do {
                value = try Json.decode(row.value)
            } catch {
                throw StoredDataError("setting \(code) is not JSON: \(error)")
            }
            try Self.decode(key, into: &settings, value)
        }
        return settings
    }

    /// Whether this app reads `value` for the setting `code`. A value only a newer app knows, such
    /// as a new appearance, is not; a setting this app does not know is kept and skipped, so it is.
    public static func readable(_ code: String, _ value: JsonValue) -> Bool {
        guard let key = Settings.Key.of(code) else { return true }
        var settings = Settings()
        return (try? decode(key, into: &settings, value)) != nil
    }

    /// Stores `settings`. Only the settings whose value changed are written, each with a new
    /// `updatedAt`, so a change to one setting on another phone is not overwritten by this one.
    public func save(_ settings: Settings) throws {
        try db.inTransaction {
            let stored = try storedRows()
            let defaults = Settings()
            let now = clock()
            for key in Settings.Key.allCases {
                let value = try Json.encode(encode(key, settings))
                let row = stored[key.code]
                let current = try row?.value ?? Json.encode(encode(key, defaults))
                if value == current { continue }
                let updatedAt = if let row, row.updatedAt >= now { row.updatedAt + 1 } else { now }
                try db.execute(
                    "INSERT OR REPLACE INTO settings (key, value, updated_at) VALUES (?, ?, ?)",
                    [.text(key.code), .text(value), .integer(updatedAt)]
                )
                writes.add()
            }
        }
    }

    /// Each stored setting by its code: its value as JSON text and its `updatedAt`, a newer app's too.
    public func rows() throws -> [String: Row] { try storedRows() }

    /// Stores the setting `code` as it came from the account, with its own `updatedAt`.
    public func putSynced(_ code: String, value: String, updatedAt: Int64) throws {
        try db.execute(
            "INSERT OR REPLACE INTO settings (key, value, updated_at) VALUES (?, ?, ?)",
            [.text(code), .text(value), .integer(updatedAt)]
        )
    }

    public struct Row: Sendable {
        public let value: String
        public let updatedAt: Int64
    }

    private func storedRows() throws -> [String: Row] {
        var rows: [String: Row] = [:]
        for row in try db.query("SELECT key, value, updated_at FROM settings") {
            rows[try row.string("key")] = Row(value: try row.string("value"), updatedAt: try row.int64("updated_at"))
        }
        return rows
    }

    private func encode(_ key: Settings.Key, _ settings: Settings) -> JsonValue {
        switch key {
        case .language: .of(settings.language?.code)
        case .appearance: .string(settings.appearance.code)
        case .haptics: .boolean(settings.haptics)
        case .scriptureSize: .string(settings.scriptureSize.code)
        case .autoLevelUp: .boolean(settings.autoLevelUp)
        case .levelTarget: .of(settings.levelTarget?.code)
        case .swipeTagId: .of(settings.swipeTagId)
        case .defaultTranslationId: .of(settings.defaultTranslationId)
        case .reminders: .boolean(settings.reminders)
        case .smartReminderTime: .boolean(settings.smartReminderTime)
        case .reminderTime: .string(settings.reminderTime.description)
        case .weeklyMetric: .string(settings.weeklyMetric.code)
        case .activeTrainModeId: .of(settings.activeTrainModeId)
        case .developerMode: .boolean(settings.developerMode)
        case .passageListOrder: .string(settings.passageListOrder.code)
        case .passageListFilter: encodeFilter(settings.passageListFilter)
        }
    }

    private static func decode(_ key: Settings.Key, into settings: inout Settings, _ value: JsonValue) throws {
        switch key {
        case .language:
            settings.language = try value.asStringOrNil().map { code throws in try stored(AppLanguage.of(code), "language \(code)") }
        case .appearance:
            settings.appearance = try stored(Appearance.of(try value.asString()), "appearance \(value)")
        case .haptics:
            settings.haptics = try value.asBoolean()
        case .scriptureSize:
            settings.scriptureSize = try stored(ScriptureSize.of(try value.asString()), "scripture size \(value)")
        case .autoLevelUp:
            settings.autoLevelUp = try value.asBoolean()
        case .levelTarget:
            settings.levelTarget = try value.asStringOrNil().map { code throws in
                try stored(LevelTarget.of(code), "level target \(code)")
            }
        case .swipeTagId:
            settings.swipeTagId = try value.asStringOrNil()
        case .defaultTranslationId:
            settings.defaultTranslationId = try value.asStringOrNil()
        case .reminders:
            settings.reminders = try value.asBoolean()
        case .smartReminderTime:
            settings.smartReminderTime = try value.asBoolean()
        case .reminderTime:
            settings.reminderTime = try stored(LocalTime.parse(try value.asString()), "reminder time \(value)")
        case .weeklyMetric:
            settings.weeklyMetric = try stored(WeeklyMetric.of(try value.asString()), "weekly metric \(value)")
        case .activeTrainModeId:
            settings.activeTrainModeId = try value.asStringOrNil()
        case .developerMode:
            settings.developerMode = try value.asBoolean()
        case .passageListOrder:
            settings.passageListOrder = try stored(PassageOrder.of(try value.asString()), "passage list order \(value)")
        case .passageListFilter:
            settings.passageListFilter = try decodeFilter(try value.asObject())
        }
    }

    /// Sorted, so an unchanged filter encodes to the same text and is not written again.
    private func encodeFilter(_ filter: PassageFilter) -> JsonValue {
        .object(
            JsonObject([
                (Self.levelRange, .array([filter.levels.from, filter.levels.to].map { .integer(Int64($0.number)) })),
                (Self.tags, .array(filter.hiddenTagIds.sorted().map(JsonValue.string))),
                (Self.archived, .boolean(filter.hideArchived)),
                (Self.untagged, .boolean(filter.hideUntagged)),
                (Self.translations, .array(filter.hiddenTranslationIds.sorted().map(JsonValue.string))),
            ]))
    }

    private static func decodeFilter(_ value: JsonObject) throws -> PassageFilter {
        PassageFilter(
            levels: try rangeOf(value),
            hiddenTagIds: Set(try value.required(Self.tags).asArray().map { item throws in try item.asString() }),
            hideArchived: try value.required(Self.archived).asBoolean(),
            hideUntagged: try value.required(Self.untagged).asBoolean(),
            hiddenTranslationIds: Set(try value.required(Self.translations).asArray().map { item throws in try item.asString() })
        )
    }

    /// The level range stored in `filter`; for a filter that keeps levels hidden one by one
    /// instead, the range around the levels it shows.
    private static func rangeOf(_ filter: JsonObject) throws -> LevelRange {
        guard let range = filter[Self.levelRange] else {
            return LevelRange.around(Set(try levelsOf(try filter.required(Self.hiddenLevels))))
        }
        let ends = try levelsOf(range)
        guard ends.count == 2, let levels = try? LevelRange(ends[0], ends[1]) else { throw StoredDataError("level range \(range)") }
        return levels
    }

    private static func levelsOf(_ value: JsonValue) throws -> [PassageLevel] {
        try value.asArray().map { item throws in try stored(PassageLevel.of(try item.asInt()), "level \(item)") }
    }

    // The member names of the stored filter. Never renamed: stored records and syncs use them.
    private static let levelRange = "level-range"
    /// Levels hidden one by one: a filter stored in this shape is still read, never written. Its
    /// highest levels hidden one by one, under "max-levels", are left out: the list does not
    /// filter by highest level.
    private static let hiddenLevels = "levels"
    private static let tags = "tags"
    private static let archived = "archived"
    private static let untagged = "untagged"
    private static let translations = "translations"
}
