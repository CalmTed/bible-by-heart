/// Corner radii, line widths, sizes and spacing, in points, equal to Android's dp.
public enum Metrics {
    // Spacing runs on a scale of four.
    public static let spaceXS: Float = 4
    public static let spaceS: Float = 8
    public static let spaceM: Float = 12
    public static let spaceL: Float = 16
    public static let spaceXL: Float = 20
    public static let spaceXXL: Float = 24
    public static let spaceXXXL: Float = 32

    /// Between the screen's edge and its content, and inside a card.
    public static let screenEdge: Float = spaceXL

    /// Cards and buttons.
    public static let corner: Float = 20

    /// Inputs, rounder than cards so the eye tells them apart.
    public static let cornerInput: Float = 22

    /// Large enough to make any short element a pill.
    public static let cornerPill: Float = 100

    /// The gradient outline of secondary buttons and inputs.
    public static let outline: Float = 2

    /// The height of a button, above the platform's minimum touch target.
    public static let buttonHeight: Float = 52

    /// The smallest height of a list row, so a one-line row is still an easy target.
    public static let rowHeight: Float = 56

    /// How see-through a control is while it cannot be used.
    public static let disabledAlpha: Float = 0.5
}
