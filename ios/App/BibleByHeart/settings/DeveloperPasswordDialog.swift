import Core
import UIKit

/// The puzzle that turns developer mode on: `number` shown, a numeric field for its answer, and
/// `onAnswer` told once with whether the answer was right. The dialog closes on the answer either way.
@MainActor
final class DeveloperPasswordDialog: Dialog {
    private let number: Int
    private let onAnswer: (Bool) -> Void
    private let field: Input
    private var fieldDelegate: InputDelegate?

    init(theme: Theme, clock: FrameClock, strings: Strings, number: Int, onAnswer: @escaping (Bool) -> Void) {
        self.number = number
        self.onAnswer = onAnswer
        field = Input(theme: theme, hint: strings("settings_developer_password_hint"))
        super.init(theme: theme, clock: clock, title: strings("settings_developer_password_title"))
        field.keyboardType = .numberPad
        field.accessibilityLabel = strings("settings_developer_password_hint")
        let delegate = InputDelegate { [weak self] in self?.submit() }
        fieldDelegate = delegate
        field.delegate = delegate
        let shown = Label(
            theme: theme, style: .body, text: strings.format("settings_developer_number", number), color: theme.palette.textSecond)
        card.addArrangedSubview(Self.edged(shown))
        card.addArrangedSubview(Self.edged(field, top: Metrics.spaceM))
        let check = Button(theme: theme, clock: clock, kind: .primary, title: strings("settings_developer_check")) { [weak self] in
            self?.submit()
        }
        card.addArrangedSubview(Self.edged(check, top: Metrics.spaceXL))
        let cancel = Button(theme: theme, clock: clock, kind: .secondary, title: strings("dialog_cancel")) { [weak self] in self?.close() }
        card.addArrangedSubview(Self.edged(cancel, top: Metrics.spaceS, bottom: Metrics.spaceM))
    }

    required init?(coder: NSCoder) { nil }

    override func show(in host: UIView) {
        super.show(in: host)
        field.becomeFirstResponder()
    }

    private func submit() {
        guard !isClosing else { return }
        let right = DeveloperPassword.isAnswer(number, field.text ?? "")
        field.resignFirstResponder()
        close()
        onAnswer(right)
    }
}
