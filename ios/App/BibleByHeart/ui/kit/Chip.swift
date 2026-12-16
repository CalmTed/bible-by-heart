import Core
import UIKit

/// One choice of a few laid out side by side, picked with a single tap: the chosen one is filled
/// with the accent gradient, the others sit on `restColor`, the card color unless given (a chip
/// on a card sits on the background color instead).
@MainActor
final class Chip: PressControl {
    private let theme: Theme
    private let restColor: UInt32
    private let label = UILabel()
    private let fill: CAGradientLayer

    init(theme: Theme, clock: FrameClock, title: String, restColor: UInt32? = nil, onPress: @escaping () -> Void) {
        self.theme = theme
        self.restColor = restColor ?? theme.palette.surface
        fill = theme.gradient(radius: Metrics.corner)
        super.init(clock: clock, description: title, onPress: onPress)
        layer.cornerRadius = CGFloat(Metrics.corner)
        layer.cornerCurve = .continuous
        layer.addSublayer(fill)
        theme.style(label, title, .bodyStrong)
        label.textAlignment = .center
        label.isAccessibilityElement = false
        addSubview(label)
        paint()
    }

    required init?(coder: NSCoder) { nil }

    /// Shows `title` on the chip, which VoiceOver reads out too unless the chip was named otherwise.
    func show(_ title: String, description: String? = nil) {
        theme.style(label, title, .bodyStrong)
        accessibilityLabel = description ?? title
        invalidateIntrinsicContentSize()
    }

    override var isSelected: Bool {
        didSet { if isSelected != oldValue { paint() } }
    }

    override var intrinsicContentSize: CGSize {
        let text = label.sizeThatFits(CGSize(width: CGFloat.greatestFiniteMagnitude, height: .greatestFiniteMagnitude))
        return CGSize(width: text.width + 2 * CGFloat(Metrics.spaceL), height: max(CGFloat(Self.height), text.height))
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        label.frame = bounds.insetBy(dx: CGFloat(Metrics.spaceL), dy: 0)
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        fill.frame = bounds
        CATransaction.commit()
    }

    override func traitCollectionDidChange(_ previous: UITraitCollection?) {
        super.traitCollectionDidChange(previous)
        if traitCollection.preferredContentSizeCategory != previous?.preferredContentSizeCategory {
            invalidateIntrinsicContentSize()
        }
    }

    private func paint() {
        fill.isHidden = !isSelected
        layer.backgroundColor = theme.color(restColor).cgColor
        accessibilityTraits = isSelected ? [.button, .selected] : .button
    }

    private static let height: Float = 40
}
