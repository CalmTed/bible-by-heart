/// An open angle pointing back (left) or forward (right), for stepping to the previous or next
/// item, or back to the screen below.
public enum ChevronIcon {
    public static let size: Float = 24

    public static func of(_ lineColor: UInt32, forward: Bool) -> Artwork {
        Artwork(width: size, height: size, shapes: [Artwork.Shape(forward ? forwardLine : backLine, stroke: lineColor, strokeWidth: line)])
    }

    private static let line: Float = 2.2

    private static let backLine = "M15 5L8 12L15 19"
    private static let forwardLine = "M9 5L16 12L9 19"
}
