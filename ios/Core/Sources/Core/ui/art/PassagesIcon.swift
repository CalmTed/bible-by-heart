/// A list: three lines, each with a dot before it, for the way to the saved passages.
public enum PassagesIcon {
    public static let size: Float = 24

    public static func of(_ lineColor: UInt32) -> Artwork {
        Artwork(
            width: size, height: size,
            shapes: [
                Artwork.Shape(lines, stroke: lineColor, strokeWidth: line),
                Artwork.Shape(dots, stroke: lineColor, strokeWidth: dot),
            ]
        )
    }

    private static let line: Float = 2

    /// A dot is a line too short to see, drawn with a round end as wide as the dot.
    private static let dot: Float = 2.8

    private static let lines = "M9 6H20M9 12H20M9 18H20"

    private static let dots = "M4.5 6H4.51M4.5 12H4.51M4.5 18H4.51"
}
