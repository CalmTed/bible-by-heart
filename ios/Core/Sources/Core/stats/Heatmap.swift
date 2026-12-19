/// The recent days trained as a grid, for the stats screen: a column per week, today's week at the
/// right edge, Monday on top. A day's tone grows with its verses against the most of any day shown;
/// as many weeks as fit the width are shown. Sizes are in points. The screen draws it.
public enum Heatmap {
    /// How many tones a trained day can take, from the fewest verses to the most.
    public static let tones = 4

    /// Seven days a week, one row each.
    public static let days: Float = 7

    /// A cell's share of its row's height; the rest is the gap to the next.
    public static let cellShare: Float = 0.8

    /// A cell's corners, as a share of half its side.
    public static let cellRound: Float = 0.5

    /// The room at the left for the weekday names.
    public static let labelWidth: Float = 26

    /// The room on top for the month names.
    public static let monthsHeight: Float = 18

    /// The tone of a day with `verses`, or another total, against the `most` of any day shown: 0 for a day not
    /// trained, then 1 to `tones` by the share of the most, so the person's own biggest days are
    /// the deepest.
    public static func tone(_ verses: Int, most: Int) -> Int {
        if verses <= 0 || most <= 0 { return 0 }
        return (verses * tones + most - 1) / most
    }

    /// The color of a day of `tone` (see `tone`) in palette `p`; every heatmap of days is drawn in these.
    public static func color(_ p: Palette, _ tone: Int) -> UInt32 {
        switch tone {
        case 0: p.emptyMark
        case 1: blend(p.emptyMark, p.gradientTop, pale)
        case 2: p.gradientTop
        case 3: p.gradientBottom
        default: blend(p.gradientBottom, p.accent, deep)
        }
    }

    private static let pale: Float = 0.55
    private static let deep: Float = 0.45

    /// How many weeks fit a heatmap `width` by `height`, at most the weeks loaded.
    public static func weeksShown(width: Float, height: Float) -> Int {
        let step = (height - monthsHeight) / days
        if step <= 0 { return 0 }
        return max(0, min(Int((width - labelWidth) / step), StatsSummary.heatmapWeeks))
    }

    /// The Mondays of the `weeks` shown up to the week of `today`, the oldest first.
    public static func mondays(_ today: LocalDate, weeks: Int) -> [LocalDate] {
        let first = WeekTotals.firstDay(today, weeks: weeks)
        return (0..<max(0, weeks)).map { first.plusDays(Int64(7 * $0)) }
    }

    /// The most verses of any of `days` in the `weeks` shown up to the week of `today`.
    public static func most(_ days: [DayTotal], today: LocalDate, weeks: Int) -> Int {
        guard let first = mondays(today, weeks: weeks).first else { return 0 }
        return days.filter { $0.date >= first }.map(\.total).max() ?? 0
    }

    /// Whether a month's name stands above the week of `monday`: the first week that starts in it.
    public static func startsMonth(_ monday: LocalDate) -> Bool { monday.day <= Int(days) }

    /// How far the cell of `week` and `row`, of `weeks`, is in its pop when the whole heatmap is
    /// `played` of the way (0 to 1): 0 hidden, 1 settled. The cells sweep in from the oldest week to
    /// today, each row a little after the one above.
    public static func pop(_ played: Float, week: Int, row: Int, weeks: Int) -> Float {
        let start = Motion.popInSpread * (Float(week) + Float(row) * Motion.popRowLag) / (Float(weeks) + days * Motion.popRowLag)
        return min(max((played - start) / (1 - Motion.popInSpread), 0), 1)
    }

    /// A popping cell's size against its settled one at `pop`: a back-out curve that grows a little
    /// past the size, then settles on it.
    public static func popScale(_ pop: Float) -> Float {
        let k = pop - 1
        return 1 + k * k * ((Motion.popOvershoot + 1) * k + Motion.popOvershoot)
    }

    /// A popping cell's opacity at `pop`.
    public static func popAlpha(_ pop: Float) -> Float { min(1, pop * Motion.popFadeIn) }
}
