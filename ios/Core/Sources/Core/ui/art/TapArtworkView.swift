/// How far a tapped picture's effect has played; the picture draws it.
public enum TapArtworkView {
    /// The share of `durationMs` that has passed from `startNanos` to `nowNanos`, from 0 to 1.
    public static func progressAt(_ startNanos: Int64, _ nowNanos: Int64, durationMs: Int) -> Float {
        let elapsedMs = Float(nowNanos - startNanos) / 1_000_000
        return min(max(elapsedMs / Float(durationMs), 0), 1)
    }
}
