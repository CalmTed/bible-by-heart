/// A filled triangle pointing right, for the button that starts training. Its outline rounds the corners.
public enum PlayIcon {
    public static let size: Float = 24

    public static func of(_ color: UInt32) -> Artwork {
        Artwork(width: size, height: size, shapes: [Artwork.Shape(triangle, fill: .solid(color), stroke: color, strokeWidth: line)])
    }

    private static let line: Float = 1.6

    private static let triangle = "M8 5L19 12L8 19Z"
}
