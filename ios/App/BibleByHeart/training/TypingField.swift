import Core
import UIKit

/// The field a passage is typed into, in scripture's style, its lines wrapping, inside the
/// gradient outline. The letters from `showUnfit`'s offset on are quiet over a dotted amber line:
/// they do not fit the passage. The letter `showHint` names stands in bold amber. The keyboard's
/// action key asks the owner to `onEnter`; every change the person makes goes to `onChange`.
@MainActor
final class TypingField: UITextView, UITextViewDelegate {
    private let theme: Theme
    private let onEnter: () -> Void
    private let onChange: (String) -> Void
    private let storage: NSTextStorage
    private let layout: NSLayoutManager
    private let ring: CAGradientLayer
    private let inside: CALayer
    private let dots = CAShapeLayer()
    private let hintLabel = UILabel()
    private var unfitFrom: Int?
    private var hintAt: Int?

    init(theme: Theme, hint: String, onEnter: @escaping () -> Void, onChange: @escaping (String) -> Void) {
        self.theme = theme
        self.onEnter = onEnter
        self.onChange = onChange
        let outline = theme.gradientOutline(radius: Metrics.cornerInput)
        ring = outline.ring
        inside = outline.inside
        // Its own TextKit stack, so the places of the letters that do not fit can be asked.
        let storage = NSTextStorage()
        let layout = NSLayoutManager()
        let container = NSTextContainer(size: CGSize(width: 0, height: CGFloat.greatestFiniteMagnitude))
        container.widthTracksTextView = true
        container.lineFragmentPadding = 0
        storage.addLayoutManager(layout)
        layout.addTextContainer(container)
        self.storage = storage
        self.layout = layout
        super.init(frame: .zero, textContainer: container)
        layer.insertSublayer(ring, at: 0)
        backgroundColor = .clear
        alwaysBounceVertical = false
        tintColor = theme.color(theme.palette.accent)
        typingAttributes = base
        autocapitalizationType = .none
        autocorrectionType = .no
        spellCheckingType = .no
        smartQuotesType = .no
        smartDashesType = .no
        smartInsertDeleteType = .no
        returnKeyType = .done
        let side = CGFloat(Metrics.spaceL)
        let top = CGFloat(Metrics.spaceM)
        textContainerInset = UIEdgeInsets(top: top, left: side, bottom: top, right: side)
        delegate = self
        dots.fillColor = nil
        dots.strokeColor = theme.color(theme.palette.accent).cgColor
        dots.lineWidth = CGFloat(dot)
        dots.lineCap = .round
        dots.lineDashPattern = [0, NSNumber(value: dotStep)]
        layer.addSublayer(dots)
        hintLabel.numberOfLines = 0
        hintLabel.isAccessibilityElement = false
        hintLabel.attributedText = theme.text(hint, .scripture, color: theme.palette.textSecond)
        addSubview(hintLabel)
        accessibilityLabel = hint
    }

    required init?(coder: NSCoder) { nil }

    /// Scripture's font, spacing and color, read off a single space set in it.
    private var base: [NSAttributedString.Key: Any] { theme.text(" ", .scripture).attributes(at: 0, effectiveRange: nil) }

    /// Puts `text` in the field, the cursor at its end, without telling `onChange`.
    func fill(_ text: String) {
        storage.setAttributedString(NSAttributedString(string: text, attributes: base))
        selectedRange = NSRange(location: storage.length, length: 0)
        paint()
    }

    /// Marks the text from `from` to its end as not fitting; `from` at the end or past it marks nothing.
    func showUnfit(_ from: Int) {
        unfitFrom = from < storage.length ? from : nil
        paint()
    }

    /// Sets the letter at `at` in bold amber, the passage's next letter given after a check; nil sets none.
    func showHint(_ at: Int?) {
        hintAt = at.flatMap { $0 >= 0 && $0 < storage.length ? $0 : nil }
        paint()
    }

    /// Sets the marks on the text as they stand, keeping the cursor where it is.
    private func paint() {
        // Letters still being composed by the keyboard are left alone until they are put in.
        guard markedTextRange == nil else { return }
        let whole = NSRange(location: 0, length: storage.length)
        let selection = selectedRange
        storage.beginEditing()
        storage.setAttributes(base, range: whole)
        if let unfitFrom {
            storage.addAttribute(
                .foregroundColor, value: theme.color(theme.palette.textSecond),
                range: NSRange(location: unfitFrom, length: storage.length - unfitFrom))
        }
        if let hintAt {
            let range = NSRange(location: hintAt, length: 1)
            storage.addAttribute(.foregroundColor, value: theme.color(theme.palette.accent), range: range)
            storage.addAttribute(.font, value: UIFont.boldSystemFont(ofSize: theme.font(.scripture).pointSize), range: range)
        }
        storage.endEditing()
        selectedRange = selection
        typingAttributes = base
        hintLabel.isHidden = storage.length > 0
        accessibilityValue = storage.length > 0 ? storage.string : nil
        drawDots()
    }

    /// The dotted amber line under the letters that do not fit, on every line they stand on.
    private func drawDots() {
        guard let unfitFrom, unfitFrom < storage.length else {
            dots.path = nil
            return
        }
        layout.ensureLayout(for: textContainer)
        let font = theme.font(.scripture)
        let unfit = layout.glyphRange(
            forCharacterRange: NSRange(location: unfitFrom, length: storage.length - unfitFrom), actualCharacterRange: nil)
        let path = UIBezierPath()
        let inset = textContainerInset
        let below = -font.descender * CGFloat(baselineShare)
        layout.enumerateLineFragments(forGlyphRange: unfit) { [layout] rect, used, _, lineGlyphs, _ in
            let from = max(unfit.location, lineGlyphs.location)
            let to = min(NSMaxRange(unfit), NSMaxRange(lineGlyphs))
            guard to > from else { return }
            let start = rect.minX + layout.location(forGlyphAt: from).x
            let end = to < NSMaxRange(lineGlyphs) ? rect.minX + layout.location(forGlyphAt: to).x : used.maxX
            guard end > start else { return }
            let y = rect.minY + layout.location(forGlyphAt: from).y + below + inset.top
            path.move(to: CGPoint(x: start + inset.left, y: y))
            path.addLine(to: CGPoint(x: end + inset.left, y: y))
        }
        dots.path = path.cgPath
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        // The outline stays in place while the text scrolls inside it.
        ring.frame = CGRect(origin: contentOffset, size: bounds.size)
        let outline = CGFloat(Metrics.outline)
        inside.frame = ring.bounds.insetBy(dx: outline, dy: outline)
        drawDots()
        CATransaction.commit()
        let room = CGRect(origin: .zero, size: bounds.size).inset(by: textContainerInset)
        let height = hintLabel.sizeThatFits(CGSize(width: room.width, height: .greatestFiniteMagnitude)).height
        hintLabel.frame = CGRect(x: room.minX, y: room.minY, width: room.width, height: height)
    }

    func textView(_ textView: UITextView, shouldChangeTextIn range: NSRange, replacementText text: String) -> Bool {
        guard text != "\n" else {
            onEnter()
            return false
        }
        return true
    }

    func textViewDidChange(_ textView: UITextView) {
        hintLabel.isHidden = storage.length > 0
        onChange(storage.string)
    }

    /// The dots' size and the step from one to the next, in points.
    private let dot: Float = 2
    private let dotStep: Float = 4

    /// How far between the baseline and the lowest letters the dotted line stands.
    private let baselineShare: Float = 0.6
}
