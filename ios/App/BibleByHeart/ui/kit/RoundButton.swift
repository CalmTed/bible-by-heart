import Core
import UIKit

/// A round button filled with the accent gradient, `RoundButton.size` points across, with `icon`
/// drawn `RoundButton.icon` points high by its maker in its middle; named `description` for
/// VoiceOver. `onPress` runs on a tap.
@MainActor
final class RoundButton: PressControl {
    /// The button's width and height, in points.
    static let size: Float = 64

    /// The picture's height, in points.
    static let icon: Float = 28

    private let fill: CAGradientLayer

    init(theme: Theme, clock: FrameClock, icon: UIView, description: String, onPress: @escaping () -> Void) {
        fill = theme.gradient(radius: Self.size / 2)
        super.init(clock: clock, description: description, onPress: onPress)
        layer.addSublayer(fill)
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

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        fill.frame = bounds
        CATransaction.commit()
    }
}
