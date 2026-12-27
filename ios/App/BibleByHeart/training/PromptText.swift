import Core
import UIKit

/// A test's text in one of the theme's styles, wrapping onto as many lines as it needs, that
/// tells where each of its characters stands: a word flies to its gap there, and the text
/// scrolls to the next gap. It holds plain text, or text with drawn pieces (gaps, a ringed
/// word), which VoiceOver reads as `spoken`.
@MainActor
final class PromptText: UITextView {
    private let theme: Theme
    let style: TextStyle
    private let storage: NSTextStorage
    private let layout: NSLayoutManager

    init(theme: Theme, style: TextStyle) {
        self.theme = theme
        self.style = style
        // Its own TextKit stack, so the places of its characters can be asked.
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
        isEditable = false
        isSelectable = false
        isScrollEnabled = false
        backgroundColor = .clear
        textContainerInset = .zero
        isAccessibilityElement = true
        accessibilityTraits = .staticText
    }

    required init?(coder: NSCoder) { nil }

    /// VoiceOver reads the spoken label only, never the drawn pieces' placeholder characters.
    override var accessibilityValue: String? {
        get { nil }
        set {}
    }

    /// The style's font, spacing and color, read off a single space set in it.
    var attributes: [NSAttributedString.Key: Any] { theme.text(" ", style).attributes(at: 0, effectiveRange: nil) }

    /// Shows `text` in the style.
    func show(_ text: String) {
        show(theme.text(text, style), spoken: text)
    }

    /// Shows `text`, set by its maker, read out as `spoken`.
    func show(_ text: NSAttributedString, spoken: String) {
        if attributedText != text { attributedText = text }
        accessibilityLabel = spoken
        invalidateIntrinsicContentSize()
    }

    /// Where the character at `offset` starts on its baseline, in the view; nil past the text.
    func baselinePoint(at offset: Int) -> CGPoint? {
        guard offset >= 0, offset < storage.length else { return nil }
        layout.ensureLayout(for: textContainer)
        let glyph = layout.glyphIndexForCharacter(at: offset)
        let line = layout.lineFragmentRect(forGlyphAt: glyph, effectiveRange: nil)
        let at = layout.location(forGlyphAt: glyph)
        return CGPoint(x: line.minX + at.x + textContainerInset.left, y: line.minY + at.y + textContainerInset.top)
    }

    /// The line the character at `offset` stands on, in the view; nil past the text.
    func lineRect(at offset: Int) -> CGRect? {
        guard offset >= 0, offset < storage.length else { return nil }
        layout.ensureLayout(for: textContainer)
        let line = layout.lineFragmentRect(forGlyphAt: layout.glyphIndexForCharacter(at: offset), effectiveRange: nil)
        return line.offsetBy(dx: textContainerInset.left, dy: textContainerInset.top)
    }
}
