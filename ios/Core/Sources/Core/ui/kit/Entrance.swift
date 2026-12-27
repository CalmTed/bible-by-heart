/// How bars that grow in when a screen first shows them share the growth; the screen draws them.
public enum Entrance {
    /// The share bar `index` of `count` growing one after another has grown when the whole growth
    /// is `shown` of the way: each grows over 1 / `Motion.growSpan` of it, the starts spread so the
    /// last one ends with the whole.
    public static func grown(_ shown: Float, index: Int, count: Int) -> Float {
        let span = 1 / Motion.growSpan
        let step = count > 1 ? (1 - span) / Float(count - 1) : 0
        return min(max((shown - Float(index) * step) / span, 0), 1)
    }
}
