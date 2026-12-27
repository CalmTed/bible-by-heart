import Core
import UIKit

/// The `Input` for text of many lines, such as a passage typed by hand: the same gradient
/// outline, accent cursor and quiet hint, at least `minLines` lines of `style` high, growing with
/// its text; the screen's scroll scrolls it.
@MainActor
final class TextArea: UITextView {
    private let theme: Theme
    private let style: TextStyle
    private let minLines: Int
    private let ring: CAGradientLayer
    private let inside: CALayer
    private let hintLabel = UILabel()

    init(theme: Theme, style: TextStyle, minLines: Int, hint: String = "") {
        self.theme = theme
        self.style = style
        self.minLines = minLines
        let outline = theme.gradientOutline(radius: Metrics.cornerInput)
        ring = outline.ring
        inside = outline.inside
        super.init(frame: .zero, textContainer: nil)
        layer.insertSublayer(ring, at: 0)
        backgroundColor = .clear
        isScrollEnabled = false
        font = theme.font(style)
        adjustsFontForContentSizeCategory = true
        textColor = theme.color(theme.palette.text)
        tintColor = theme.color(theme.palette.accent)
        typingAttributes = theme.text(" ", style).attributes(at: 0, effectiveRange: nil)
        autocapitalizationType = .sentences
        let side = CGFloat(Metrics.spaceL)
        let top = CGFloat(Metrics.spaceM)
        textContainerInset = UIEdgeInsets(top: top, left: side, bottom: top, right: side)
        textContainer.lineFragmentPadding = 0
        hintLabel.numberOfLines = 0
        hintLabel.isAccessibilityElement = false
        addSubview(hintLabel)
        self.hint = hint
        showHint()
    }

    required init?(coder: NSCoder) { nil }

    /// The quiet text shown while the field is empty.
    var hint: String = "" {
        didSet { showHint() }
    }

    /// Puts `text` in the field in its style; the hint follows.
    func fill(_ text: String) {
        attributedText = theme.text(text, style)
        typingAttributes = theme.text(" ", style).attributes(at: 0, effectiveRange: nil)
        followText()
    }

    /// Shows the hint only while the field is empty; called by the screen after each change.
    func followText() {
        hintLabel.isHidden = !text.isEmpty
        accessibilityValue = text.isEmpty ? hint : nil
    }

    private func showHint() {
        hintLabel.attributedText = theme.text(hint, style, color: theme.palette.textSecond)
        accessibilityLabel = hint
        followText()
    }

    override var intrinsicContentSize: CGSize {
        let fitted = super.intrinsicContentSize
        let lines = (font?.lineHeight ?? 0) * CGFloat(minLines) * CGFloat(style.lineSpacing)
        return CGSize(width: fitted.width, height: max(fitted.height, lines + textContainerInset.top + textContainerInset.bottom))
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        ring.frame = bounds
        let outline = CGFloat(Metrics.outline)
        inside.frame = bounds.insetBy(dx: outline, dy: outline)
        CATransaction.commit()
        let room = bounds.inset(by: textContainerInset)
        let height = hintLabel.sizeThatFits(CGSize(width: room.width, height: .greatestFiniteMagnitude)).height
        hintLabel.frame = CGRect(x: room.minX, y: room.minY, width: room.width, height: height)
    }
}
