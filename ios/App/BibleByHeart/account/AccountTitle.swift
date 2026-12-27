import Core
import UIKit

/// The title row of the account forms: back, then the title.
@MainActor
enum AccountTitle {
    static func row(theme: Theme, clock: FrameClock, strings: Strings, title: String, screen: Screen) -> UIView {
        let label = Label(theme: theme, style: .title, text: title)
        label.accessibilityTraits = .header
        let row = UIStackView(arrangedSubviews: [screen.makeBackButton(theme: theme, clock: clock, strings: strings), label])
        row.axis = .horizontal
        row.alignment = .center
        return row
    }
}
