/// What this week's bars on home say and where a press on them lands; the bars draw it.
public enum WeekBars {
    /// The column of `count` equal ones across `width` from `left` that `x` falls in; nil outside
    /// them or when nothing is laid out.
    public static func column(_ x: Float, left: Float, width: Float, count: Int) -> Int? {
        if count <= 0 || width <= 0 || x.isNaN || x < left || x >= left + width { return nil }
        return min(Int((x - left) / (width / Float(count))), count - 1)
    }

    /// A day's number as its bar shows it: thousands rounded to a "k", so it fits the bar.
    public static func number(_ total: Int) -> String {
        total < 1000 ? String(total) : "\(Int((Float(total) / 1000).rounded()))k"
    }
}
