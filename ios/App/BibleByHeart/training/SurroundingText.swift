import Core
import UIKit

/// The sentences around an asked part, quiet, so the part is typed knowing where it stands. At
/// most `Core.SurroundingText.lines` lines show, so the field keeps its room on a small phone:
/// the text `before` the part keeps its last words, the nearest to it, led by "…" where it is
/// cut; the text after keeps its first words and ends in "…".
@MainActor
final class SurroundingText: UILabel {
    private let theme: Theme
    private let full: String
    private let before: Bool
    private var fittedWidth: CGFloat = 0

    init(theme: Theme, text: String, before: Bool) {
        self.theme = theme
        full = text
        self.before = before
        super.init(frame: .zero)
        numberOfLines = Core.SurroundingText.lines
        lineBreakMode = .byTruncatingTail
        show(text)
    }

    required init?(coder: NSCoder) { nil }

    private func show(_ text: String) {
        theme.style(self, text, .scriptureCard, color: theme.palette.textSecond)
        // The paragraph style set by the theme wraps by words; the last line is cut at its end.
        lineBreakMode = .byTruncatingTail
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        guard before, bounds.width > 0, bounds.width != fittedWidth else { return }
        fittedWidth = bounds.width
        let width = bounds.width
        let most = height(Array(repeating: "A", count: Core.SurroundingText.lines).joined(separator: "\n"), width) + 1
        let shown = Core.SurroundingText.tail(full) { height($0, width) <= most }
        if shown != attributedText?.string { show(shown) }
    }

    /// How tall `text` stands at `width`, all its lines shown.
    private func height(_ text: String, _ width: CGFloat) -> CGFloat {
        theme.text(text, .scriptureCard).boundingRect(
            with: CGSize(width: width, height: .greatestFiniteMagnitude), options: [.usesLineFragmentOrigin, .usesFontLeading], context: nil
        ).height
    }
}
