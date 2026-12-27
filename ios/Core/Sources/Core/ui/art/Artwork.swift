/// A picture made of paths on a canvas of `width` by `height` units, drawn in order, the way the
/// artwork was drawn in its SVG. Plain data, so pictures are checked in tests without UIKit.
public struct Artwork: Equatable, Sendable {
    public let width: Float
    public let height: Float
    public let shapes: [Shape]

    public init(width: Float, height: Float, shapes: [Shape]) {
        self.width = width
        self.height = height
        self.shapes = shapes
    }

    /// One path: filled, outlined, or both. Outlines have round ends and corners. With `evenOdd` a
    /// path inside another one cuts a hole in its fill, as SVG's fill-rule="evenodd".
    public struct Shape: Equatable, Sendable {
        public let d: String
        public let fill: Fill?
        public let stroke: UInt32?
        public let strokeWidth: Float
        public let evenOdd: Bool

        public init(_ d: String, fill: Fill? = nil, stroke: UInt32? = nil, strokeWidth: Float = 0, evenOdd: Bool = false) {
            self.d = d
            self.fill = fill
            self.stroke = stroke
            self.strokeWidth = strokeWidth
            self.evenOdd = evenOdd
        }
    }

    public enum Fill: Equatable, Sendable {
        case solid(UInt32)
        /// A gradient along the line from (x1, y1) to (x2, y2), in canvas units, with a color at each offset.
        case linear(x1: Float, y1: Float, x2: Float, y2: Float, colors: [UInt32], offsets: [Float])
    }
}
