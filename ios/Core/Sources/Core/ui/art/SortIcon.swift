/// Three lines, each shorter than the one above, for a button that orders a list.
public enum SortIcon {
    public static let size: Float = 24

    public static func of(_ lineColor: UInt32) -> Artwork {
        Artwork(width: size, height: size, shapes: [Artwork.Shape(lines, stroke: lineColor, strokeWidth: line)])
    }

    private static let line: Float = 2.2

    private static let lines = "M4 7H20M4 12H15M4 17H10"
}
