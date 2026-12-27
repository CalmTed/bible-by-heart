/// Where a sideways drag between the tests of a session settles once it is let go.
public enum TrainingSwipe {
    /// Whether a drag let go `moved` points from its start at `velocity` points a second settles
    /// on the test beside: past half the `width`, or flicked past it, in the way it moved.
    public static func settlesBeside(_ moved: Float, velocity: Float, width: Float) -> Bool {
        if width <= 0 || moved == 0 { return false }
        let reached = moved + velocity * Motion.flingSeconds
        return (reached > 0) == (moved > 0) && abs(reached) >= width / 2
    }
}
