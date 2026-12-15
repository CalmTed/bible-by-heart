import Core
import UIKit

/// A piece of text set in one of the theme's styles, in the text color unless given. It wraps
/// onto as many lines as it needs.
@MainActor
final class Label: UILabel {
    private let theme: Theme
    private let style: TextStyle
    private let color: UInt32?

    init(theme: Theme, style: TextStyle, text: String = "", color: UInt32? = nil) {
        self.theme = theme
        self.style = style
        self.color = color
        super.init(frame: .zero)
        numberOfLines = 0
        show(text)
    }

    required init?(coder: NSCoder) { nil }

    /// Shows `text` in the label's style.
    func show(_ text: String) {
        theme.style(self, text, style, color: color)
    }
}
