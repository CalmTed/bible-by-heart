import Core
import UIKit

/// A text field inside the gradient outline, with an accent cursor and a quiet hint: one line of
/// plain text in `style`, `Metrics.buttonHeight` high at the least. A `leadingIcon` names the kind of
/// input at its start; a trailing icon, set as it is typed, can say whether the text holds.
@MainActor
class Input: UITextField {
    private let theme: Theme
    private let style: TextStyle
    private let ring: CAGradientLayer
    private let inside: CALayer

    init(theme: Theme, style: TextStyle = .body, hint: String = "", leadingIcon: Artwork? = nil) {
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
        if let leadingIcon {
            leftView = Self.iconView(leadingIcon, theme)
            leftViewMode = .always
        }
    }

    /// Shows `icon` at the field's end, or nothing when nil.
    func setTrailingIcon(_ icon: Artwork?) {
        rightView = icon.map { Self.iconView($0, theme) }
        rightViewMode = icon == nil ? .never : .always
    }

    private static func iconView(_ icon: Artwork, _ theme: Theme) -> UIView {
        let view = ArtworkView(icon, theme: theme, height: Self.iconSize)
        view.isUserInteractionEnabled = false
        return view
    }

    private static let iconSize: Float = 24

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

    override func leftViewRect(forBounds bounds: CGRect) -> CGRect { iconRect(bounds, x: CGFloat(Metrics.spaceL)) }

    override func rightViewRect(forBounds bounds: CGRect) -> CGRect {
        iconRect(bounds, x: bounds.width - CGFloat(Metrics.spaceL) - CGFloat(Self.iconSize))
    }

    private func iconRect(_ bounds: CGRect, x: CGFloat) -> CGRect {
        let size = CGFloat(Self.iconSize)
        return CGRect(x: x, y: (bounds.height - size) / 2, width: size, height: size)
    }

    /// The room an icon and its gap take beside the text.
    private static var iconRoom: CGFloat { CGFloat(iconSize) + CGFloat(Metrics.spaceS) }

    private func padded(_ bounds: CGRect) -> CGRect {
        let edge = CGFloat(Metrics.spaceL)
        let leading = edge + (leftViewMode == .always ? Self.iconRoom : 0)
        let trailing = edge + (rightViewMode == .always ? Self.iconRoom : 0)
        let vertical = CGFloat(Metrics.spaceM)
        return CGRect(
            x: bounds.minX + leading, y: bounds.minY + vertical,
            width: max(bounds.width - leading - trailing, 0), height: max(bounds.height - 2 * vertical, 0))
    }
}
