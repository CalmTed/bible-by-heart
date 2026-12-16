import Core
import UIKit

/// The question before an account is deleted, with two ways to go on: the account only, which
/// keeps the phone's passages, history and settings, or the account and the phone's data too.
/// `onChoose` runs with whether the phone's data goes, after the dialog has closed.
@MainActor
final class DeleteAccountDialog: Dialog {
    private let onChoose: (_ wipePhone: Bool) -> Void

    init(theme: Theme, clock: FrameClock, strings: Strings, onChoose: @escaping (_ wipePhone: Bool) -> Void) {
        self.onChoose = onChoose
        super.init(theme: theme, clock: clock, title: strings("delete_account_title"))
        card.addArrangedSubview(
            Self.edged(Label(theme: theme, style: .body, text: strings("delete_account_text"), color: theme.palette.textSecond)))
        let only = Button(theme: theme, clock: clock, kind: .danger, title: strings("delete_account_only")) { [weak self] in
            self?.choose(wipePhone: false)
        }
        card.addArrangedSubview(Self.edged(only, top: Metrics.spaceXL))
        let all = Button(theme: theme, clock: clock, kind: .danger, title: strings("delete_account_and_phone")) { [weak self] in
            self?.choose(wipePhone: true)
        }
        card.addArrangedSubview(Self.edged(all, top: Metrics.spaceS))
        let no = Button(theme: theme, clock: clock, kind: .secondary, title: strings("dialog_cancel")) { [weak self] in self?.close() }
        card.addArrangedSubview(Self.edged(no, top: Metrics.spaceS, bottom: Metrics.spaceM))
    }

    required init?(coder: NSCoder) { nil }

    private func choose(wipePhone: Bool) {
        guard !isClosing else { return }
        close()
        onChoose(wipePhone)
    }
}
