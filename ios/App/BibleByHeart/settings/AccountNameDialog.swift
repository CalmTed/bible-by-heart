import Core
import UIKit

/// Asks for the account's name, starting from `current`. Save waits for a name the server takes
/// (`AccountName.clean`), the rule standing under the field; `onName` is then told it once, unless
/// it is the one the account has.
@MainActor
final class AccountNameDialog: Dialog {
    private let current: String
    private let onName: (String) -> Void
    private let field: Input
    private var fieldDelegate: InputDelegate?

    init(theme: Theme, clock: FrameClock, strings: Strings, current: String, onName: @escaping (String) -> Void) {
        self.current = current
        self.onName = onName
        field = Input(theme: theme, hint: strings("account_name_title"))
        super.init(theme: theme, clock: clock, title: strings("account_name_title"))
        field.text = current
        field.returnKeyType = .done
        field.textContentType = .name
        field.autocapitalizationType = .words
        field.autocorrectionType = .no
        field.accessibilityLabel = strings("account_name_title")
        let delegate = InputDelegate(maxUnits: AccountName.max) { [weak self] in self?.save() }
        fieldDelegate = delegate
        field.delegate = delegate
        card.addArrangedSubview(Self.edged(field))
        let rule = Label(
            theme: theme, style: .caption, text: strings.format("account_name_rule", AccountName.min, AccountName.max),
            color: theme.palette.textSecond)
        card.addArrangedSubview(Self.edged(rule, top: Metrics.spaceS))
        let save = Button(theme: theme, clock: clock, kind: .primary, title: strings("passage_editor_save")) { [weak self] in self?.save() }
        let check = { [weak save, weak field] in save?.isEnabled = AccountName.clean(field?.text ?? "") != nil }
        check()
        field.addAction(UIAction { _ in check() }, for: .editingChanged)
        card.addArrangedSubview(Self.edged(save, top: Metrics.spaceXL))
        let cancel = Button(theme: theme, clock: clock, kind: .secondary, title: strings("dialog_cancel")) { [weak self] in self?.close() }
        card.addArrangedSubview(Self.edged(cancel, top: Metrics.spaceS, bottom: Metrics.spaceM))
    }

    required init?(coder: NSCoder) { nil }

    override func show(in host: UIView) {
        super.show(in: host)
        field.becomeFirstResponder()
    }

    private func save() {
        guard !isClosing, let name = AccountName.clean(field.text ?? "") else { return }
        field.resignFirstResponder()
        close()
        if name != current { onName(name) }
    }
}
