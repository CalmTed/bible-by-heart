import Core
import UIKit

/// A small picture that acts as a button, such as the bug at the top of a screen: `icon`, drawn
/// `IconButton.icon` points high by its maker, in the middle of a touch target of the platform's
/// minimum, named `description` for VoiceOver. `onPress` runs on a tap.
@MainActor
class IconButton: PressControl {
    /// The touch target's side, in points.
    static let size: Float = 48

    /// The picture's height, in points.
    static let icon: Float = 24

    init(clock: FrameClock, icon: UIView, description: String, onPress: @escaping () -> Void) {
        super.init(clock: clock, description: description, onPress: onPress)
        // It keeps its size in a row: the row's text or field takes the room left.
        for axis in [NSLayoutConstraint.Axis.horizontal, .vertical] {
            setContentHuggingPriority(.required, for: axis)
            setContentCompressionResistancePriority(.required, for: axis)
        }
        icon.isUserInteractionEnabled = false
        icon.translatesAutoresizingMaskIntoConstraints = false
        addSubview(icon)
        NSLayoutConstraint.activate([
            icon.centerXAnchor.constraint(equalTo: centerXAnchor),
            icon.centerYAnchor.constraint(equalTo: centerYAnchor),
        ])
    }

    required init?(coder: NSCoder) { nil }

    override var intrinsicContentSize: CGSize {
        CGSize(width: CGFloat(Self.size), height: CGFloat(Self.size))
    }
}
