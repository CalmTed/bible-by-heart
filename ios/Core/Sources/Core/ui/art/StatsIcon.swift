/// Three bars of different heights, for the way to the stats.
public enum StatsIcon {
    public static let size: Float = 24

    public static func of(_ lineColor: UInt32) -> Artwork {
        Artwork(width: size, height: size, shapes: [Artwork.Shape(bars, stroke: lineColor, strokeWidth: line)])
    }

    private static let line: Float = 2.2

    private static let bars = "M5 20V13M12 20V5M19 20V10"
}
