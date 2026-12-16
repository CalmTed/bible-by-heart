import Core

/// The one wording for days trained in a row, on home, the finish screen, the stats and the day
/// screen: "5 days in a row". The longest run ever shows only on the stats screen.
@MainActor
enum DaysInARow {
    /// "`days` days in a row".
    static func text(_ strings: Strings, _ days: Int) -> String { strings.plural("days_in_a_row", days) }

    /// The words under the number `days` where the number stands apart: "days in a row".
    static func caption(_ strings: Strings, _ days: Int) -> String { strings.plural("days_in_a_row_caption", days) }

    /// The words under the number `days` of the longest run of days in a row: "days in the longest streak".
    static func longestCaption(_ strings: Strings, _ days: Int) -> String { strings.plural("longest_streak_caption", days) }
}
