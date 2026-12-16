import Core
import UIKit

/// A question in a `Dialog` before something that cannot be undone: `text` under the title, then
/// a `confirm` button of `kind` above a button that only closes the dialog. The confirm button
/// closes it and runs `onConfirm`.
@MainActor
final class ConfirmDialog: Dialog {
    private let onConfirm: () -> Void

    init(
        theme: Theme,
        clock: FrameClock,
        strings: Strings,
        title: String,
        text: String,
        confirm: String,
        kind: ButtonKind,
        onConfirm: @escaping () -> Void
    ) {
        self.onConfirm = onConfirm
        super.init(theme: theme, clock: clock, title: title)
        card.addArrangedSubview(Self.edged(Label(theme: theme, style: .body, text: text, color: theme.palette.textSecond)))
        let yes = Button(theme: theme, clock: clock, kind: kind, title: confirm) { [weak self] in self?.confirm() }
        card.addArrangedSubview(Self.edged(yes, top: Metrics.spaceXL))
        let no = Button(theme: theme, clock: clock, kind: .secondary, title: strings("dialog_cancel")) { [weak self] in self?.close() }
        card.addArrangedSubview(Self.edged(no, top: Metrics.spaceS, bottom: Metrics.spaceM))
    }

    required init?(coder: NSCoder) { nil }

    private func confirm() {
        guard !isClosing else { return }
        close()
        onConfirm()
    }
}
