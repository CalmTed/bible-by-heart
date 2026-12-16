/// The line icons at the start of the rows of a group, on a 24-unit canvas, outlined in one color.
public enum RowIcons {
    public static let size: Float = 24

    public static func of(_ d: String, _ lineColor: UInt32) -> Artwork {
        Artwork(width: size, height: size, shapes: [Artwork.Shape(d, stroke: lineColor, strokeWidth: line)])
    }

    /// A clock face at a few minutes past noon.
    public static let clock = circle(12, 12, 9) + "M12 7V12L15.5 14"

    /// An hourglass.
    public static let hourglass = "M6 3H18M6 21H18M7 3C7 8 12 10 12 12C12 14 7 16 7 21M17 3C17 8 12 10 12 12C12 14 17 16 17 21"

    /// A calendar page with its two rings.
    public static let sessions = "M4 5H20V19H4ZM4 9H20M8 3V7M16 3V7"

    private static let line: Float = 1.9

    /// A circle around (`cx`, `cy`) of radius `r`, in four curves, written as Kotlin writes its numbers.
    private static func circle(_ cx: Float, _ cy: Float, _ r: Float) -> String {
        let k = r * 0.5523
        func n(_ value: Float) -> String { "\(value)" }
        return "M\(n(cx - r)) \(n(cy))C\(n(cx - r)) \(n(cy - k)) \(n(cx - k)) \(n(cy - r)) \(n(cx)) \(n(cy - r))"
            + "C\(n(cx + k)) \(n(cy - r)) \(n(cx + r)) \(n(cy - k)) \(n(cx + r)) \(n(cy))"
            + "C\(n(cx + r)) \(n(cy + k)) \(n(cx + k)) \(n(cy + r)) \(n(cx)) \(n(cy + r))"
            + "C\(n(cx - k)) \(n(cy + r)) \(n(cx - r)) \(n(cy + k)) \(n(cx - r)) \(n(cy))Z"
    }
}
