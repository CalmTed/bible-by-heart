import Core
import UIKit

/// A list of choices in a `Dialog`: one row per option, the `chosen` one marked; nil marks none.
/// A tap on a row closes the dialog and runs `onChoose` with the row's index. A list taller than
/// part of the screen scrolls inside the dialog.
@MainActor
final class ChoiceDialog: Dialog {
    private let onChoose: (Int) -> Void

    init(theme: Theme, clock: FrameClock, title: String, options: [String], chosen: Int?, onChoose: @escaping (Int) -> Void) {
        self.onChoose = onChoose
        super.init(theme: theme, clock: clock, title: title)
        let rows = UIStackView()
        rows.axis = .vertical
        for (index, option) in options.enumerated() {
            let row = ListRow(theme: theme, clock: clock, title: option) { [weak self] in self?.choose(index) }
            if index == chosen {
                row.isSelected = true
                row.accessibilityTraits.insert(.selected)
                row.setTrailing(Label(theme: theme, style: .bodyStrong, text: Self.check, color: theme.palette.accent))
            }
            rows.addArrangedSubview(row)
        }
        card.addArrangedSubview(CappedScrollView(content: rows))
    }

    required init?(coder: NSCoder) { nil }

    private func choose(_ index: Int) {
        guard !isClosing else { return }
        close()
        onChoose(index)
    }

    private static let check = "✓"
}
