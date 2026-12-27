/// A plus for an add button: two crossing lines in one color.
public enum PlusIcon {
    public static let size: Float = 24

    public static func of(_ lineColor: UInt32) -> Artwork {
        Artwork(width: size, height: size, shapes: [Artwork.Shape(lines, stroke: lineColor, strokeWidth: line)])
    }

    private static let line: Float = 2.2

    private static let lines = "M12 4.5V19.5M4.5 12H19.5"
}
