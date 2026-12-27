/// How the app's `ChipFlow` lays out its items: in rows from the leading edge, a new row where
/// the next item does not fit in `width`, with `gap` between them both ways; an item wider than
/// a row has one of its own. Every choice stays in sight, one tap away.
public enum FlowRows {
    public struct Size: Equatable, Sendable {
        public let width: Float
        public let height: Float

        public init(width: Float, height: Float) {
            self.width = width
            self.height = height
        }
    }

    public struct Place: Equatable, Sendable {
        /// From the leading edge.
        public let x: Float
        /// From the top.
        public let y: Float

        public init(x: Float, y: Float) {
            self.x = x
            self.y = y
        }
    }

    /// Where each item of `sizes` goes, in order, and the height of all the rows.
    public static func place(_ sizes: [Size], width: Float, gap: Float) -> (places: [Place], height: Float) {
        var places: [Place] = []
        var x: Float = 0
        var top: Float = 0
        var rowHeight: Float = 0
        var empty = true
        for size in sizes {
            if !empty && x + gap + size.width > width {
                top += rowHeight + gap
                x = 0
                rowHeight = 0
                empty = true
            }
            if !empty { x += gap }
            places.append(Place(x: x, y: top))
            x += size.width
            rowHeight = max(rowHeight, size.height)
            empty = false
        }
        return (places, top + rowHeight)
    }
}
