import Core
import UIKit

/// A text field inside the gradient outline, with an accent cursor and a quiet hint: one line of
/// plain text in `style`, `Metrics.buttonHeight` high at the least.
@MainActor
class Input: UITextField {
    private let theme: Theme
    private let style: TextStyle
    private let ring: CAGradientLayer
    private let inside: CALayer

    init(theme: Theme, style: TextStyle = .body, hint: String = "") {
        self.theme = theme
        self.style = style
        let outline = theme.gradientOutline(radius: Metrics.cornerInput)
        ring = outline.ring
        inside = outline.inside
        super.init(frame: .zero)
        layer.insertSublayer(ring, at: 0)
        font = theme.font(style)
        adjustsFontForContentSizeCategory = true
        textColor = theme.color(theme.palette.text)
        tintColor = theme.color(theme.palette.accent)
        // The style's font, spacing and color, read off a single space set in it.
        defaultTextAttributes = theme.text(" ", style).attributes(at: 0, effectiveRange: nil)
        self.hint = hint
        // An initializer does not run the property's own observer.
        showHint()
    }

    required init?(coder: NSCoder) { nil }

    /// The quiet text shown while the field is empty.
    var hint: String = "" {
        didSet { showHint() }
    }

    private func showHint() {
        attributedPlaceholder = theme.text(hint, style, color: theme.palette.textSecond)
    }

    override var isEnabled: Bool {
        didSet { alpha = isEnabled ? 1 : CGFloat(Metrics.disabledAlpha) }
    }

    override var intrinsicContentSize: CGSize {
        let text = super.intrinsicContentSize
        return CGSize(width: text.width, height: max(CGFloat(Metrics.buttonHeight), text.height + 2 * CGFloat(Metrics.spaceM)))
    }

    override func textRect(forBounds bounds: CGRect) -> CGRect { padded(bounds) }

    override func editingRect(forBounds bounds: CGRect) -> CGRect { padded(bounds) }

    override func placeholderRect(forBounds bounds: CGRect) -> CGRect { padded(bounds) }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        ring.frame = bounds
        let outline = CGFloat(Metrics.outline)
        inside.frame = bounds.insetBy(dx: outline, dy: outline)
        CATransaction.commit()
    }

    private func padded(_ bounds: CGRect) -> CGRect {
        bounds.insetBy(dx: CGFloat(Metrics.spaceL), dy: CGFloat(Metrics.spaceM))
    }
}
