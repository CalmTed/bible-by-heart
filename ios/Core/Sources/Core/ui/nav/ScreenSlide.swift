/// Where the screens of a transition are, for a progress from 0 (the top screen is just off the
/// right edge) to 1 (it covers the display). The progress rides a spring, so it can pass 1 for
/// a moment: the screens stop at the edge, while the parts carry the overshoot as a small bounce
/// of the content.
public enum ScreenSlide {
    /// How far the screen below moves left while the top one comes in, as a share of the width.
    public static let underShift: Float = 0.25

    /// How dark the screen below gets once fully covered.
    public static let maxScrimAlpha: Float = 0.2

    /// How far behind its predecessor each part trails, as a share of the progress.
    public static let partLag: Float = 0.05

    /// Parts after this many trail no further, so a long column is not slow to arrive.
    public static let maxLaggingParts = 5

    /// The top screen's offset from its place, in points.
    public static func overOffset(_ progress: Float, width: Float) -> Float {
        (1 - screen(progress)) * width
    }

    /// The offset of the screen below, in points.
    public static func underOffset(_ progress: Float, width: Float) -> Float {
        -underShift * screen(progress) * width
    }

    /// The opacity of the shade over the screen below.
    public static func scrimAlpha(_ progress: Float) -> Float {
        maxScrimAlpha * screen(progress)
    }

    /// The offset of part `index` of the top screen in points, relative to the screen: how far
    /// it trails behind the screen's edge.
    public static func partOffset(_ progress: Float, index: Int, width: Float) -> Float {
        let lag = partLag * Float(min(index, maxLaggingParts))
        let part = max((progress - lag) / (1 - lag), 0)
        return (screen(progress) - part) * width
    }

    private static func screen(_ progress: Float) -> Float {
        min(max(progress, 0), 1)
    }
}
