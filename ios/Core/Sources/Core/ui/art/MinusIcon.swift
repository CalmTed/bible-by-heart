/// A minus for a remove button: one line in one color.
public enum MinusIcon {
    public static let size: Float = 24

    public static func of(_ lineColor: UInt32) -> Artwork {
        Artwork(width: size, height: size, shapes: [Artwork.Shape(line, stroke: lineColor, strokeWidth: lineWidth)])
    }

    private static let lineWidth: Float = 2.2

    private static let line = "M4.5 12H19.5"
}
