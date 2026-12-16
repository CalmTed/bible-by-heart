import Foundation

/// Which reminder text comes at a time of day. Texts are the positions of the `reminder_titles`
/// and `reminder_bodies` lists; a text that speaks of a time of day (lunch, night) comes only
/// inside its hours, the others at any time.
public enum ReminderTexts {
    /// The hours from `startHour` up to, not including, `endHour`; a window may pass midnight.
    public struct Hours: Hashable, Sendable {
        public let startHour: Int
        public let endHour: Int

        public func contains(_ time: LocalTime) -> Bool {
            startHour <= endHour
                ? (startHour..<endHour).contains(time.hour)
                : time.hour >= startHour || time.hour < endHour
        }
    }

    private static let lunch = Hours(startHour: 12, endHour: 13)
    private static let night = Hours(startHour: 22, endHour: 3)

    /// The hours of each text that has them, by its position in the lists.
    public static let hoursByText: [Int: Hours] = [
        4: night,  // David meditated on the Word at night
        7: lunch,  // A lunch break is a great time for a review
    ]

    /// The texts of a list of `count` that may come at `time`.
    public static func allowed(_ count: Int, _ time: LocalTime) -> [Int] {
        (0..<count).filter { hoursByText[$0]?.contains(time) ?? true }
    }

    /// One text of a list of `count` picked at random among those that may come at `time`.
    public static func pick<R: RandomNumberGenerator>(_ count: Int, _ time: LocalTime, using random: inout R) -> Int {
        allowed(count, time).randomElement(using: &random) ?? 0
    }

    /// The text of a reminder that shows at `at` epoch milliseconds: picked by the time it shows
    /// in `zone`, not the time it is set, since a reminder is set ahead and shows later.
    public static func pick<R: RandomNumberGenerator>(_ count: Int, showingAt at: Int64, in zone: TimeZone, using random: inout R) -> Int {
        pick(count, ReminderTimes.time(of: at, in: zone), using: &random)
    }
}
