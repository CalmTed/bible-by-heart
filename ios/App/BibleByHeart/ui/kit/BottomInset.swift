import Core

/// The bottom of every screen: its last content or bottom button ends `gap` above the home
/// indicator (the safe area's bottom), and above the keyboard while it is open.
enum BottomInset {
    /// Between a screen's last content or bottom button and the home indicator, in points.
    static let gap: Float = Metrics.spaceXXL
}
