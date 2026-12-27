import Core
import UIKit

/// One choice of a few laid out side by side, picked with a single tap: the chosen one is filled
/// with the accent gradient, the others sit on `restColor`, the card color unless given (a chip
/// on a card sits on the background color instead). Its title is set in `style`; a word to
/// take in training is set as scripture is.
@MainActor
final class Chip: PressControl {
    private let theme: Theme
    private let restColor: UInt32
    private let style: TextStyle
    private let label = UILabel()
    private var title: String
    private var crossed = false
    private let fill: CAGradientLayer

    init(
        theme: Theme, clock: FrameClock, title: String, style: TextStyle = .bodyStrong, restColor: UInt32? = nil,
        onPress: @escaping () -> Void
    ) {
        self.theme = theme
        self.style = style
        self.title = title
        self.restColor = restColor ?? theme.palette.surface
        fill = theme.gradient(radius: Metrics.corner)
        super.init(clock: clock, description: title, onPress: onPress)
        layer.cornerRadius = CGFloat(Metrics.corner)
        layer.cornerCurve = .continuous
        layer.addSublayer(fill)
        label.textAlignment = .center
        // A chip given less width than its title, such as one of a row of equal chips, sets it smaller.
        label.adjustsFontSizeToFitWidth = true
        label.minimumScaleFactor = Self.smallestScale
        label.isAccessibilityElement = false
        addSubview(label)
        paintTitle()
        paint()
    }

    required init?(coder: NSCoder) { nil }

    /// Shows `title` on the chip, which VoiceOver reads out too unless the chip was named otherwise.
    func show(_ title: String, description: String? = nil) {
        self.title = title
        paintTitle()
        accessibilityLabel = description ?? title
        invalidateIntrinsicContentSize()
    }

    /// Crosses the title out in the quiet color, as a word picked wrong; false shows it plainly.
    func crossOut(_ crossed: Bool) {
        guard crossed != self.crossed else { return }
        self.crossed = crossed
        paintTitle()
    }

    private func paintTitle() {
        let text = NSMutableAttributedString(
            attributedString: theme.text(
                title, style, color: crossed ? theme.palette.textSecond : isSelected ? theme.palette.onAccent : nil, alignment: .center))
        if crossed {
            text.addAttribute(
                .strikethroughStyle, value: NSUnderlineStyle.single.rawValue, range: NSRange(location: 0, length: text.length))
        }
        label.adjustsFontForContentSizeCategory = true
        label.attributedText = text
    }

    override var isSelected: Bool {
        didSet {
            guard isSelected != oldValue else { return }
            paint()
            paintTitle()
        }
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
            paintTitle()
            invalidateIntrinsicContentSize()
        }
    }

    private func paint() {
        fill.isHidden = !isSelected
        layer.backgroundColor = theme.color(restColor).cgColor
        accessibilityTraits = isSelected ? [.button, .selected] : .button
    }

    private static let height: Float = 40
    private static let smallestScale: CGFloat = 0.75
}
