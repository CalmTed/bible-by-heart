/// The appearance the person picks in settings. `rawValue` is what is stored. The UIKit theme
/// built from it lives in the app.
public enum Appearance: String, CaseIterable, Sendable {
    /// Follow the phone's dark mode.
    case system
    case light
    case dark

    public var code: String { rawValue }

    public static func of(_ code: String) -> Appearance? { Appearance(rawValue: code) }

    public func isDark(systemIsDark: Bool) -> Bool {
        switch self {
        case .system: systemIsDark
        case .light: false
        case .dark: true
        }
    }

    /// The palette for this appearance when the phone is or is not in dark mode.
    public func palette(systemIsDark: Bool) -> Palette {
        isDark(systemIsDark: systemIsDark) ? .dark : .light
    }
}
