import Core
import UIKit

/// A field of an account form that says, as it is typed, whether its text holds the field's rules:
/// a check or a cross at the field's end and, under it, the first rule `breaks` names. An empty
/// field says nothing. The rule line keeps its room while empty, so the buttons below never move
/// under the finger. `trim` drops the spaces around the text, for emails and codes.
@MainActor
final class CheckedField {
    let input: Input
    private let strings: Strings
    private let trim: Bool
    private let breaks: (String) -> AccountRule?
    private let valid: Artwork
    private let invalid: Artwork
    private let rule: Label

    init(theme: Theme, strings: Strings, input: Input, trim: Bool = false, breaks: @escaping (String) -> AccountRule?) {
        self.input = input
        self.strings = strings
        self.trim = trim
        self.breaks = breaks
        valid = CheckIcon.of(theme.palette.accent)
        invalid = CloseIcon.of(theme.palette.attention)
        rule = Label(theme: theme, style: .caption, color: theme.palette.attention)
        hideRule()
    }

    /// The text as the form sends it.
    var typed: String {
        let text = input.text ?? ""
        return trim ? text.trimmingCharacters(in: .whitespacesAndNewlines) : text
    }

    /// The text is typed and breaks no rule.
    var holds: Bool { !typed.isEmpty && breaks(typed) == nil }

    /// Adds the field `top` points below what is above it, and its rule line under it.
    func add(to column: ActionColumn, top: Float) {
        column.addContent(input, top: top)
        column.addContent(rule, top: Metrics.spaceXS)
    }

    /// Shows the check or the cross and the broken rule for the text as it is now.
    func refresh() {
        let text = typed
        if text.isEmpty {
            input.setTrailingIcon(nil)
            hideRule()
            return
        }
        let broken = breaks(text)
        input.setTrailingIcon(broken == nil ? valid : invalid)
        guard let broken else { return hideRule() }
        let line = strings(broken.key)
        if rule.text != line {
            rule.show(line)
            UIAccessibility.post(notification: .announcement, argument: line)
        }
        rule.alpha = 1
    }

    /// A space keeps the line's height while it says nothing.
    private func hideRule() {
        rule.show(" ")
        rule.alpha = 0
    }
}
