/// A funnel, for a button that chooses what a list hides.
public enum FilterIcon {
    public static let size: Float = 24

    public static func of(_ lineColor: UInt32) -> Artwork {
        Artwork(width: size, height: size, shapes: [Artwork.Shape(funnel, stroke: lineColor, strokeWidth: line)])
    }

    private static let line: Float = 2.2

    private static let funnel = "M4 5H20L14 12.5V19L10 17V12.5Z"
}
