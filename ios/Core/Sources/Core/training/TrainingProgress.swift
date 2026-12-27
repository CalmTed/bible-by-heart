import Foundation

/// How far a session has come, in the middle of the training screen's row. Up to `mostDots` tests
/// it is one dot per test: the done ones filled, the current one a wide pill; while a done test is
/// looked back at, it alone is wide. Past `mostDots` tests it is a thin bar that fills a little
/// faster at the start and slower later. It marks no wrong answers and shows no numbers. The row
/// draws the dots; this holds the sums it draws them by.
public enum TrainingProgress {
    /// The most tests shown as dots; past it the row is a bar.
    public static let mostDots = 13

    /// How steeply the bar slows toward its end: above 1 it fills faster at the start.
    private static let barCurve = 1.6

    /// How much of the bar is filled with `done` of `total` tests done: faster at the start,
    /// slower later.
    public static func barFill(_ done: Int, _ total: Int) -> Double {
        guard total > 0 else { return 0 }
        let share = Double(min(max(done, 0), total)) / Double(total)
        return 1 - pow(1 - share, barCurve)
    }

    /// A size `share` of the way from `from` to `to`, in whole points, halves rounded up.
    public static func between(_ from: Int, _ to: Int, _ share: Double) -> Int {
        from + Int((Double(to - from) * share + 0.5).rounded(.down))
    }

    /// The one wide dot: the done test `looking` back at, else the current one, the `done` count.
    public static func wideDot(done: Int, looking: Int?) -> Int { looking ?? done }

    /// The dot nearest to `x` among those starting at `lefts` with `widths`, if its middle is
    /// within `reach`.
    public static func dotAt(_ x: Double, _ lefts: [Double], _ widths: [Double], reach: Double) -> Int? {
        func distance(_ dot: Int) -> Double { abs(lefts[dot] + widths[dot] / 2 - x) }
        guard let nearest = lefts.indices.min(by: { distance($0) < distance($1) }) else { return nil }
        return distance(nearest) <= reach ? nearest : nil
    }
}
