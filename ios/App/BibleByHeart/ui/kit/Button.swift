import Core
import UIKit

/// A button with a label, of a `ButtonKind`: the primary one filled with the accent gradient,
/// the secondary one with the gradient outline, the danger one filled red. A disabled button of
/// any kind is a flat, quiet plate.
@MainActor
final class Button: PressControl {
    let kind: ButtonKind
    private let theme: Theme
    private let label = UILabel()
    private let fill: CAGradientLayer
    private let inside: CALayer

    /// The words on the button.
    var title: String {
        didSet { paint() }
    }

    init(theme: Theme, clock: FrameClock, kind: ButtonKind = .primary, title: String, onPress: @escaping () -> Void) {
        self.theme = theme
        self.kind = kind
        self.title = title
        let outline = theme.gradientOutline(radius: Metrics.corner)
        fill = outline.ring
        inside = outline.inside
        super.init(clock: clock, onPress: onPress)
        layer.addSublayer(fill)
        label.textAlignment = .center
        label.numberOfLines = 0
        label.isAccessibilityElement = false
        addSubview(label)
        paint()
    }

    required init?(coder: NSCoder) { nil }

    /// A picture at the button's start, `side` points square, such as a provider's mark; the words
    /// keep to the middle.
    func setMark(_ view: UIView, side: Float) {
        mark?.removeFromSuperview()
        mark = view
        markSide = CGFloat(side)
        view.isUserInteractionEnabled = false
        addSubview(view)
        invalidateIntrinsicContentSize()
        setNeedsLayout()
    }

    private var mark: UIView?
    private var markSide: CGFloat = 0

    /// How far the words keep from each side: past the mark, when there is one, on both sides alike.
    private var textInset: CGFloat {
        mark == nil ? CGFloat(Metrics.spaceXXL) : CGFloat(Metrics.spaceL) + markSide + CGFloat(Metrics.spaceS)
    }

    /// Keeps the words on one line, cut short at the end when the button is narrower than they are.
    func oneLine() {
        oneLined = true
        paint()
    }

    private var oneLined = false

    override var isEnabled: Bool {
        didSet { if isEnabled != oldValue { paint() } }
    }

    override var intrinsicContentSize: CGSize {
        let side = textInset
        let text = label.sizeThatFits(CGSize(width: CGFloat.greatestFiniteMagnitude, height: .greatestFiniteMagnitude))
        return CGSize(width: text.width + 2 * side, height: max(CGFloat(Metrics.buttonHeight), text.height + 2 * CGFloat(Metrics.spaceM)))
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        label.frame = bounds.insetBy(dx: textInset, dy: 0)
        let markX =
            effectiveUserInterfaceLayoutDirection == .rightToLeft
            ? bounds.width - CGFloat(Metrics.spaceL) - markSide : CGFloat(Metrics.spaceL)
        mark?.frame = CGRect(x: markX, y: (bounds.height - markSide) / 2, width: markSide, height: markSide)
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        fill.frame = bounds
        let outline = CGFloat(Metrics.outline)
        inside.frame = bounds.insetBy(dx: outline, dy: outline)
        CATransaction.commit()
    }

    override func traitCollectionDidChange(_ previous: UITraitCollection?) {
        super.traitCollectionDidChange(previous)
        if traitCollection.preferredContentSizeCategory != previous?.preferredContentSizeCategory {
            invalidateIntrinsicContentSize()
        }
    }

    private func paint() {
        let colors = ButtonColors.of(kind, enabled: isEnabled, palette: theme.palette)
        theme.style(label, title, .button, color: colors.text)
        if oneLined {
            // Set after the text, whose own paragraph style would wrap it.
            label.numberOfLines = 1
            label.lineBreakMode = .byTruncatingTail
        }
        accessibilityLabel = title
        fill.colors = [theme.color(colors.top).cgColor, theme.color(colors.bottom).cgColor]
        inside.isHidden = !colors.outlined
        invalidateIntrinsicContentSize()
    }
}
