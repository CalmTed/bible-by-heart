import Core

/// The top of every screen: its first content starts `gap` below the status bar, and content
/// that scrolls goes out of sight at the status bar's lower edge (the safe area's top), never
/// under it.
enum TopInset {
    /// Between the status bar and a screen's first content, in points.
    static let gap: Float = Metrics.spaceXXL
}
