/// What a button is for. `primary` is the likely next action, filled with the accent gradient;
/// `secondary` has the gradient outline; `danger` is filled red, for actions that remove
/// something. A disabled button of any kind is a flat, quiet plate.
public enum ButtonKind: CaseIterable, Sendable {
    case primary
    case secondary
    case danger
}

/// The colors a button is drawn in: a fill from top to bottom, or an outline, and its label.
public struct ButtonColors: Equatable, Sendable {
    public let top: UInt32
    public let bottom: UInt32
    public let outlined: Bool
    public let text: UInt32

    public init(top: UInt32, bottom: UInt32, outlined: Bool, text: UInt32) {
        self.top = top
        self.bottom = bottom
        self.outlined = outlined
        self.text = text
    }

    public static func of(_ kind: ButtonKind, enabled: Bool, palette: Palette) -> ButtonColors {
        if !enabled {
            return ButtonColors(top: palette.emptyMark, bottom: palette.emptyMark, outlined: false, text: palette.textSecond)
        }
        return switch kind {
        case .primary: ButtonColors(top: palette.gradientTop, bottom: palette.gradientBottom, outlined: false, text: palette.onAccent)
        case .secondary: ButtonColors(top: palette.gradientTop, bottom: palette.gradientBottom, outlined: true, text: palette.text)
        case .danger: ButtonColors(top: palette.dangerTop, bottom: palette.dangerBottom, outlined: false, text: palette.text)
        }
    }
}
