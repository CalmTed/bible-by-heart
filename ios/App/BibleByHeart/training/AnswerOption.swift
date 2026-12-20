import Core
import UIKit

/// One answer to choose in a test, its text set in `style`, centered or from the start as
/// `alignment` says: outlined to tap; filled with the gradient and a check once picked right.
/// After a wrong pick there is no red: the right one keeps its outline with a check, the picked
/// one is quiet and crossed out, the others are quiet (`Core.AnswerOption.Mark`). `onPress` runs
/// on a tap while it is enabled.
@MainActor
final class AnswerOption: PressControl {
    typealias Mark = Core.AnswerOption.Mark

    private let theme: Theme
    private let style: TextStyle
    private let alignment: NSTextAlignment
    private let label = UILabel()
    private let check: ArtworkView
    /// The check on the filled answer.
    private let filledCheck: ArtworkView
    private let ring: CAGradientLayer
    private let inside: CALayer

    /// The text, and the part from its start set in bold accent, as the words typed so far.
    private var shownText = ""
    private var marked = 0

    private(set) var mark: Mark = .plain

    init(
        theme: Theme, clock: FrameClock, text: String, style: TextStyle, alignment: NSTextAlignment = .center,
        onPress: @escaping () -> Void = {}
    ) {
        self.theme = theme
        self.style = style
        self.alignment = alignment
        check = ArtworkView(CheckIcon.of(theme.palette.text), theme: theme, height: Self.checkHeight)
        filledCheck = ArtworkView(CheckIcon.of(theme.palette.onAccent), theme: theme, height: Self.checkHeight)
        let outline = theme.gradientOutline(radius: Metrics.corner)
        ring = outline.ring
        inside = outline.inside
        super.init(clock: clock, onPress: onPress)
        layer.addSublayer(ring)
        layer.cornerRadius = CGFloat(Metrics.corner)
        layer.cornerCurve = .continuous
        label.numberOfLines = 0
        label.isAccessibilityElement = false
        label.isUserInteractionEnabled = false
        check.isUserInteractionEnabled = false
        filledCheck.isUserInteractionEnabled = false
        addSubview(label)
        addSubview(check)
        addSubview(filledCheck)
        show(text)
        show(.plain)
    }

    required init?(coder: NSCoder) { nil }

    /// The text the answer shows.
    var text: String { shownText }

    /// Shows `text`, its first `marked` characters in bold accent.
    func show(_ text: String, marked: Int = 0) {
        shownText = text
        self.marked = min(max(marked, 0), (text as NSString).length)
        paintText()
    }

    func show(_ mark: Mark) {
        self.mark = mark
        let palette = theme.palette
        let filled = mark == .pickedRight
        let outlined = mark == .plain || mark == .shownRight
        ring.isHidden = !(filled || outlined)
        inside.isHidden = !outlined
        layer.backgroundColor = theme.color(palette.surface).cgColor
        check.isHidden = mark != .shownRight
        filledCheck.isHidden = !filled
        paintText()
        accessibilityTraits = isEnabled ? .button : [.button, .notEnabled]
        if mark == .pickedRight || mark == .shownRight { accessibilityTraits.insert(.selected) }
    }

    override var isEnabled: Bool {
        didSet { show(mark) }
    }

    private func paintText() {
        let quiet = mark == .pickedWrong || mark == .quiet
        let filled = mark == .pickedRight
        let plain = filled ? theme.palette.onAccent : theme.palette.text
        let text = NSMutableAttributedString(
            attributedString: theme.text(shownText, style, color: quiet ? theme.palette.textSecond : plain))
        let whole = NSRange(location: 0, length: text.length)
        let paragraph = NSMutableParagraphStyle()
        paragraph.lineHeightMultiple = CGFloat(style.lineSpacing)
        paragraph.alignment = alignment
        text.addAttribute(.paragraphStyle, value: paragraph, range: whole)
        if mark == .pickedWrong { text.addAttribute(.strikethroughStyle, value: NSUnderlineStyle.single.rawValue, range: whole) }
        if marked > 0 {
            let part = NSRange(location: 0, length: min(marked, text.length))
            text.addAttribute(.foregroundColor, value: theme.color(filled ? theme.palette.onAccent : theme.palette.accent), range: part)
            text.addAttribute(.font, value: UIFont.boldSystemFont(ofSize: theme.font(style).pointSize), range: part)
        }
        label.adjustsFontForContentSizeCategory = true
        label.attributedText = text
        accessibilityLabel = shownText
        invalidateIntrinsicContentSize()
        setNeedsLayout()
    }

    /// Centered text keeps the same room on both sides; text from the start needs room only for the check.
    private var startRoom: CGFloat { CGFloat(alignment == .center ? Metrics.spaceXXXL : Metrics.spaceL) }

    private var endRoom: CGFloat { CGFloat(Metrics.spaceXXXL) }

    override var intrinsicContentSize: CGSize {
        CGSize(width: UIView.noIntrinsicMetric, height: height(for: bounds.width))
    }

    override func sizeThatFits(_ size: CGSize) -> CGSize {
        CGSize(width: size.width, height: height(for: size.width))
    }

    /// The answer's height at `width`: its text with room above and below, a button's at least.
    private func height(for width: CGFloat) -> CGFloat {
        let room = width > 0 ? width - startRoom - endRoom : CGFloat.greatestFiniteMagnitude
        let text = label.sizeThatFits(CGSize(width: max(room, 1), height: .greatestFiniteMagnitude))
        return max(CGFloat(Metrics.buttonHeight), ceil(text.height) + 2 * CGFloat(Metrics.spaceM))
    }

    private var laidOutWidth: CGFloat = 0

    override func layoutSubviews() {
        super.layoutSubviews()
        // The height follows the width, known only once laid out.
        if bounds.width != laidOutWidth {
            laidOutWidth = bounds.width
            invalidateIntrinsicContentSize()
        }
        let text = label.sizeThatFits(CGSize(width: max(bounds.width - startRoom - endRoom, 1), height: .greatestFiniteMagnitude))
        label.frame = CGRect(
            x: startRoom, y: (bounds.height - ceil(text.height)) / 2, width: bounds.width - startRoom - endRoom, height: ceil(text.height))
        let side = check.intrinsicContentSize
        check.frame = CGRect(
            x: bounds.width - CGFloat(Metrics.spaceL) - side.width, y: (bounds.height - side.height) / 2, width: side.width,
            height: side.height
        )
        filledCheck.frame = check.frame
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        ring.frame = bounds
        let outline = CGFloat(Metrics.outline)
        inside.frame = bounds.insetBy(dx: outline, dy: outline)
        CATransaction.commit()
    }

    override func traitCollectionDidChange(_ previous: UITraitCollection?) {
        super.traitCollectionDidChange(previous)
        if traitCollection.preferredContentSizeCategory != previous?.preferredContentSizeCategory {
            paintText()
        }
    }

    /// The check's height, in points.
    private static let checkHeight: Float = 20
}
