import Core
import UIKit

/// A line naming the Privacy policy and the Terms of use, whose names open their pages.
@MainActor
enum LegalText {
    /// The line `template`, which holds the policy's name first and the terms' second, in `style`.
    static func view(theme: Theme, strings: Strings, template: String, style: TextStyle = .body) -> UITextView {
        let privacy = strings("settings_privacy")
        let terms = strings("settings_terms")
        let full = strings.format(template, privacy, terms)
        let text = NSMutableAttributedString(
            attributedString: theme.text(full, style, color: theme.palette.textSecond, alignment: .center))
        link(text, full, privacy, LegalLinks.privacy(strings))
        link(text, full, terms, LegalLinks.terms)
        let view = UITextView()
        view.attributedText = text
        view.linkTextAttributes = [
            .foregroundColor: theme.color(theme.palette.accent), .underlineStyle: NSUnderlineStyle.single.rawValue,
        ]
        view.isEditable = false
        view.isScrollEnabled = false
        view.backgroundColor = .clear
        view.textContainerInset = .zero
        view.textContainer.lineFragmentPadding = 0
        view.adjustsFontForContentSizeCategory = true
        return view
    }

    private static func link(_ text: NSMutableAttributedString, _ full: String, _ name: String, _ url: String) {
        guard let range = full.range(of: name), let link = URL(string: url) else { return }
        text.addAttribute(.link, value: link, range: NSRange(range, in: full))
    }
}
