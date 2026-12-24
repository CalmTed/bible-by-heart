import Foundation

/// What the settings page shows: the stored `settings`, the `swipeTags` a swipe on a passage
/// can put, in the order they were made, the signed-in `account`, nil when signed out, and the
/// `usualTime` reminders come at while the time is found automatically, and whether anonymous
/// `statistics` are on.
public struct SettingsPage: Hashable, Sendable {
    public var settings: Settings
    public let swipeTags: [Tag]
    public var account: AccountSummary?
    public var usualTime: LocalTime
    public var statistics: Bool

    public init(
        settings: Settings, swipeTags: [Tag], account: AccountSummary? = nil, usualTime: LocalTime = ReminderTimes.fallback,
        statistics: Bool = false
    ) {
        self.settings = settings
        self.swipeTags = swipeTags
        self.account = account
        self.usualTime = usualTime
        self.statistics = statistics
    }

    /// The time reminders come at now.
    public var reminderTime: LocalTime { settings.smartReminderTime ? usualTime : settings.reminderTime }

    /// The tag a swipe puts now; nil for none, also when the stored one is gone.
    public var swipeTag: Tag? { PassageList.swipeTag(swipeTags, settings.swipeTagId) }

    /// The page of `settings`, offering of `tags` those a swipe can put.
    public static func of(_ settings: Settings, _ tags: [Tag]) -> SettingsPage {
        SettingsPage(settings: settings, swipeTags: tags.filter { PassageList.swipeTag(tags, $0.id) != nil })
    }

    /// Reads the page, the built-in tag named `selectedName`. Disk work: run it through `Storage`.
    public static func load(_ parts: Storage.Parts, selectedName: String, now: Int64, zone: TimeZone) throws -> SettingsPage {
        var page = of(try parts.settings.read(), try LiveTags.of(parts, selectedName: selectedName))
        page.usualTime = try ReminderPlan.usualTime(parts, now: now, zone: zone)
        page.statistics = try AnonymousStatistics.isOn(parts)
        return page
    }

    /// Stores `change` made to the stored settings, read again in the same transaction, so a
    /// setting changed meanwhile elsewhere is kept; returns the settings stored. Levels that may rise
    /// by themselves now, and waited until then, rise with it. Disk work: run it through `Storage`.
    @discardableResult
    public static func change(_ parts: Storage.Parts, _ change: (Settings) -> Settings) throws -> Settings {
        try parts.inTransaction {
            let before = try parts.settings.read()
            let next = change(before)
            try parts.settings.save(next)
            let rise = LevelRise.of(next)
            if rise != LevelRise.of(before) { try LevelRise.raiseWaiting(parts, rise) }
            return next
        }
    }
}
