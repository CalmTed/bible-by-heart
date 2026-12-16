/// Where the plate of a run of side-by-side names lies (the app's `RangeSwitch`): `count` names
/// share `width` points equally, and the plate's ends, dragged by a finger, stay inside and at
/// least one name apart, then settle on whole names.
public enum RangeRun {
    /// The width of one name.
    public static func cell(width: Float, count: Int) -> Float { width / Float(max(count, 1)) }

    /// The plate's edges as drawn from its `start` and `end` values: inside the pill, one name
    /// wide at least, the end not being dragged giving way to the one that is (`movingStart`
    /// when the start is dragged).
    public static func edges(start: Float, end: Float, movingStart: Bool, width: Float, count: Int) -> (left: Float, right: Float) {
        let cell = cell(width: width, count: count)
        if movingStart {
            let right = clamp(end, cell, width)
            return (clamp(start, 0, right - cell), right)
        }
        let left = clamp(start, 0, width - cell)
        return (left, clamp(end, left + cell, width))
    }

    /// The run of names, first and last index, nearest to a plate from `left` to `right`.
    public static func settled(left: Float, right: Float, width: Float, count: Int) -> (from: Int, to: Int) {
        let cell = cell(width: width, count: count)
        let last = count - 1
        let from = min(max(Int((left / cell).rounded()), 0), last)
        let to = min(max(Int((right / cell).rounded()) - 1, from), last)
        return (from, to)
    }

    /// The index of the name at `x` points from the leading edge.
    public static func index(at x: Float, width: Float, count: Int) -> Int {
        min(max(Int(x / cell(width: width, count: count)), 0), count - 1)
    }

    /// How much of the name at `index` a plate from `left` to `right` covers, from 0 to 1.
    public static func covered(_ index: Int, left: Float, right: Float, width: Float, count: Int) -> Float {
        let cell = cell(width: width, count: count)
        let start = Float(index) * cell
        return clamp((min(right, start + cell) - max(left, start)) / cell, 0, 1)
    }

    private static func clamp(_ value: Float, _ low: Float, _ high: Float) -> Float { min(max(value, low), high) }
}
