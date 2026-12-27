/// A cross for leaving something: two crossing lines in one color.
public enum CloseIcon {
    public static let size: Float = 24

    public static func of(_ lineColor: UInt32) -> Artwork {
        Artwork(width: size, height: size, shapes: [Artwork.Shape(lines, stroke: lineColor, strokeWidth: line)])
    }

    private static let line: Float = 2.2

    private static let lines = "M6 6L18 18M18 6L6 18"
}
