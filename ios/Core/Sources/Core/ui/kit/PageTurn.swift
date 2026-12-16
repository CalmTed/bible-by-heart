/// Pages lying side by side, one in sight at a time, moved by a sideways drag: where the finger
/// shows them, and which page they settle on when it lets go. Offsets are in points, the first
/// page's left edge from the screen's: zero on the first page, minus a page's width on the
/// second.
public enum PageTurn {
    /// Where pages the finger took to `offset` are seen: past the first or the last of `count`
    /// pages `width` wide they move only a part as far as the finger (`Motion.dragResistance`).
    public static func visible(_ offset: Float, width: Float, count: Int) -> Float {
        let end = -Float(max(count - 1, 0)) * width
        if offset > 0 { return offset / Motion.dragResistance }
        if offset < end { return end + (offset - end) / Motion.dragResistance }
        return offset
    }

    /// Where pages seen at `visible` are, in pages: 1.5 is halfway between the second and the
    /// third. With no width yet they are on `current`.
    public static func position(visible: Float, width: Float, current: Int) -> Float {
        width == 0 ? Float(current) : -visible / width
    }

    /// The page of `count`, each `width` wide, that pages let go at `offset` with the finger
    /// moving at `velocity` (points a second) settle on: the nearest one to where that speed
    /// would carry them within `Motion.flingSeconds`, but never further than the pages on either
    /// side of where the finger let go. Nil with no width yet.
    public static func settle(offset: Float, velocity: Float, width: Float, count: Int) -> Int? {
        guard width > 0, count > 0 else { return nil }
        let flung = -(offset + velocity * Motion.flingSeconds) / width
        let from = -offset / width
        // Halves round up, as Kotlin's roundToInt does.
        let nearest = Int((flung + 0.5).rounded(.down))
        let near = min(max(nearest, Int(from.rounded(.down))), Int(from.rounded(.up)))
        return min(max(near, 0), count - 1)
    }
}
