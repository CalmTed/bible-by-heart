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

    /// An arrow up in a circle.
    public static let level = circle(12, 12, 9) + "M12 16.5V8M8.5 11.5L12 8L15.5 11.5"

    /// A phone between the lines of its buzz.
    public static let vibration = "M9 4H15V20H9ZM5 9V15M19 9V15M2 10.5V13.5M22 10.5V13.5"

    /// Four bars of a chart.
    public static let bars = "M5 20V13M10 20V6M15 20V10M20 20V15"

    /// An open book.
    public static let book = "M4 5C6 4 9 4 12 6C15 4 18 4 20 5V19C18 18 15 18 12 20C9 18 6 18 4 19ZM12 6V20"

    /// A label with its hole.
    public static let tag = "M3 4V11L13 21L21 13L11 3H4ZM7.5 7.5H7.6"

    /// A globe with its meridians.
    public static let globe = circle(12, 12, 9) + "M3 12H21M12 3C15 6 15 18 12 21M12 3C9 6 9 18 12 21"

    /// A crescent moon.
    public static let moon = "M20 14.5C18.9 18.3 15.4 21 11.3 21C6.2 21 2 16.8 2 11.7C2 7.6 4.7 4.1 8.5 3C7.6 9.6 13.9 15.9 20 14.5Z"

    /// An "i" in a circle.
    public static let info = circle(12, 12, 9) + "M12 11V16.5M12 7.5V7.6"

    /// A shield with a tick.
    public static let shield = "M12 3L20 6V12C20 16.5 16.5 20 12 21C7.5 20 4 16.5 4 12V6ZM8.5 12L11 14.5L15.5 10"

    /// A page with a folded corner and two lines.
    public static let doc = "M6 3H14L19 8V21H6ZM14 3V8H19M9 13H16M9 17H16"

    /// A bell.
    public static let bell = "M6 16V11C6 7.7 8.7 5 12 5C15.3 5 18 7.7 18 11V16L20 18H4ZM10 21H14"

    /// A large and a small A.
    public static let textSize = "M2 19L7 6L12 19M4.2 14.5H9.8M15.5 19L19 10L22.5 19M16.6 16H21.4"

    /// Angle brackets around a slash.
    public static let code = "M8 7L3 12L8 17M16 7L21 12L16 17M14 4L10 20"

    /// An arrow down onto a line.
    public static let download = "M12 4V15M7.5 10.5L12 15L16.5 10.5M5 19.5H19"

    /// An arrow up from under a line.
    public static let upload = "M12 20V9M7.5 13.5L12 9L16.5 13.5M5 4.5H19"

    /// Two arrows going round: sync.
    public static let sync =
        "M19.5 9.5C18.4 6.3 15.4 4 12 4C8.6 4 5.8 6.1 4.6 9M4.5 14.5C5.6 17.7 8.6 20 12 20C15.4 20 18.2 17.9 19.4 15M20 4.5V9.5H15M4 19.5V14.5H9"

    /// A bin with its lid and two grooves.
    public static let trash = "M5 7H19M9 7V4.5H15V7M7 7L8 20H16L17 7M10 11V16M14 11V16"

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
