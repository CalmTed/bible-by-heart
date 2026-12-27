/// A check mark for something chosen: one bent line in one color.
public enum CheckIcon {
    public static let size: Float = 24

    public static func of(_ lineColor: UInt32) -> Artwork {
        Artwork(width: size, height: size, shapes: [Artwork.Shape(linePath, stroke: lineColor, strokeWidth: line)])
    }

    private static let line: Float = 2.4

    private static let linePath = "M5.5 12.5L10 17L18.5 7.5"
}
