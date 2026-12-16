/// How a row's content moves when a finger drags it sideways to uncover an action behind it
/// (the app's `SwipeRow`): one to one up to the action's width, resisting past it, and where it
/// settles when let go.
public enum SwipeReveal {
    /// How much harder the content moves past an action's width than under the finger.
    public static let overshootResistance: Float = 4

    /// How far ahead, in seconds, the finger's speed carries the content when it decides open or closed.
    public static let projectionSeconds: Float = 0.15

    /// The widest an action's button grows, in points; a longer label is cut short.
    public static let maxActionWidth: Float = 180

    /// How far the content is moved for the finger's `raw` offset: one to one up to the width of
    /// the action it uncovers, `leftWidth` when moved right or `rightWidth` when moved left,
    /// resisting past it.
    public static func visible(_ raw: Float, leftWidth: Float, rightWidth: Float) -> Float {
        let width = raw > 0 ? leftWidth : rightWidth
        let past = abs(raw) - width
        if past <= 0 { return raw }
        return (raw > 0 ? 1 : -1) * (width + past / overshootResistance)
    }

    /// Where a row whose content was let go `at` points moving `velocity` points per second
    /// settles: open on the side it is moved to, when it would pass half that action's width,
    /// `leftWidth` or `rightWidth`, soon; otherwise closed.
    public static func settle(_ at: Float, velocity: Float, leftWidth: Float, rightWidth: Float) -> Float {
        let ahead = at + velocity * projectionSeconds
        if at > 0 && ahead > leftWidth / 2 { return leftWidth }
        if at < 0 && ahead < -rightWidth / 2 { return -rightWidth }
        return 0
    }
}
