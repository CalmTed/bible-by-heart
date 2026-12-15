/// The text size of the whole interface, scripture included. `rawValue` is what is stored;
/// `size` is the scripture text size at this setting, in points.
public enum ScriptureSize: String, CaseIterable, Sendable {
    case small
    case medium
    case large

    public var size: Float {
        switch self {
        case .small: 16
        case .medium: 19
        case .large: 23
        }
    }
}
