/// The person's settings. Each one is stored as its own record under its `Key`, with its own
/// `updatedAt`, so changing one setting on two phones never overwrites the other settings. A
/// setting never stored has the default given here.
public struct Settings: Hashable, Sendable {
    /// The interface language; nil follows the phone's language.
    public var language: AppLanguage?
    public var appearance: Appearance
    public var haptics: Bool
    /// The text size of the whole interface, scripture included.
    public var scriptureSize: ScriptureSize
    /// A passage moves up a level as soon as it is earned, without asking, up to `levelTarget`.
    public var autoLevelUp: Bool
    /// How far levels rise by themselves; nil until the person chooses, `LevelTarget.unchosen` meanwhile.
    public var levelTarget: LevelTarget?
    /// The tag a swipe on a passage in the list puts on it; nil for none.
    public var swipeTagId: String?
    /// The translation a new passage starts in; nil follows the phone's language.
    public var defaultTranslationId: String?
    public var reminders: Bool
    /// Reminders come at the time of day the person usually trains.
    public var smartReminderTime: Bool
    /// The time of day a reminder comes at when `smartReminderTime` is off.
    public var reminderTime: LocalTime
    public var weeklyMetric: WeeklyMetric
    /// The train mode a session starts with; nil for the built-in one.
    public var activeTrainModeId: String?
    public var developerMode: Bool
    /// The order of the passage list.
    public var passageListOrder: PassageOrder
    /// What the passage list hides.
    public var passageListFilter: PassageFilter

    public init(
        language: AppLanguage? = nil,
        appearance: Appearance = .system,
        haptics: Bool = true,
        scriptureSize: ScriptureSize = .medium,
        autoLevelUp: Bool = true,
        levelTarget: LevelTarget? = nil,
        swipeTagId: String? = nil,
        defaultTranslationId: String? = nil,
        reminders: Bool = true,
        smartReminderTime: Bool = true,
        reminderTime: LocalTime = ReminderTimes.fallback,
        weeklyMetric: WeeklyMetric = .verses,
        activeTrainModeId: String? = nil,
        developerMode: Bool = false,
        passageListOrder: PassageOrder = .address,
        passageListFilter: PassageFilter = PassageFilter()
    ) {
        self.language = language
        self.appearance = appearance
        self.haptics = haptics
        self.scriptureSize = scriptureSize
        self.autoLevelUp = autoLevelUp
        self.levelTarget = levelTarget
        self.swipeTagId = swipeTagId
        self.defaultTranslationId = defaultTranslationId
        self.reminders = reminders
        self.smartReminderTime = smartReminderTime
        self.reminderTime = reminderTime
        self.weeklyMetric = weeklyMetric
        self.activeTrainModeId = activeTrainModeId
        self.developerMode = developerMode
        self.passageListOrder = passageListOrder
        self.passageListFilter = passageListFilter
    }

    /// The name each setting is stored under. Never renamed: stored records and syncs use it.
    public enum Key: String, CaseIterable, Sendable {
        case language = "language"
        case appearance = "appearance"
        case haptics = "haptics"
        case scriptureSize = "scripture-size"
        case autoLevelUp = "auto-level-up"
        case levelTarget = "level-target"
        case swipeTagId = "swipe-tag-id"
        case defaultTranslationId = "default-translation-id"
        case reminders = "reminders"
        case smartReminderTime = "smart-reminder-time"
        case reminderTime = "reminder-time"
        case weeklyMetric = "weekly-metric"
        case activeTrainModeId = "active-train-mode-id"
        case developerMode = "developer-mode"
        case passageListOrder = "passage-list-order"
        case passageListFilter = "passage-list-filter"

        public var code: String { rawValue }

        public static func of(_ code: String) -> Key? { Key(rawValue: code) }
    }
}

/// The text size of the whole interface, scripture included. `rawValue` is what is stored;
/// `size` is the scripture text size at this setting, in points.
public enum ScriptureSize: String, CaseIterable, Sendable {
    case small
    case medium
    case large

    public var size: Float {
        switch self {
        case .small: 16
        case .medium: 19
        case .large: 23
        }
    }

    public var code: String { rawValue }

    public static func of(_ code: String) -> ScriptureSize? { ScriptureSize(rawValue: code) }
}

/// What the home screen's week graph counts per day. `rawValue` is what is stored.
public enum WeeklyMetric: String, CaseIterable, Sendable {
    case minutes
    case sessions
    case verses

    public var code: String { rawValue }

    public static func of(_ code: String) -> WeeklyMetric? { WeeklyMetric(rawValue: code) }
}
