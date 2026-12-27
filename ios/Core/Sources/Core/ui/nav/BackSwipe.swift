/// The back swipe from the display's left edge: how far it holds the top screen, and whether
/// letting go goes back. iOS leaves the decision to the app, where Android's system makes it.
public enum BackSwipe {
    /// The share of the display's width the finger has travelled right of where it started;
    /// zero when it went left.
    public static func share(translation: Float, width: Float) -> Float {
        width > 0 ? max(translation, 0) / width : 0
    }

    /// Whether letting go at `share` with the finger moving at `velocity` (shares of the width
    /// per second, rightwards positive) goes back: where the finger's speed would carry the
    /// screen within `Motion.flingSeconds` is past the middle. A quick flick goes back from
    /// near the edge; pulling back toward the edge before letting go stays.
    public static func goesBack(share: Float, velocity: Float) -> Bool {
        share + velocity * Motion.flingSeconds > 0.5
    }
}
