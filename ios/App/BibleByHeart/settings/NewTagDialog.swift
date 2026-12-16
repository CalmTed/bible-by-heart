import Core
import UIKit

/// The name of a new tag, typed as in the passage editor; `onName` is told the typed name once
/// when it is added. A blank name keeps the dialog open.
@MainActor
final class NewTagDialog: Dialog {
    private let onName: (String) -> Void
    private let field: Input
    private var fieldDelegate: InputDelegate?

    init(theme: Theme, clock: FrameClock, strings: Strings, onName: @escaping (String) -> Void) {
        self.onName = onName
        field = Input(theme: theme, hint: strings("passage_editor_new_tag_hint"))
        super.init(theme: theme, clock: clock, title: strings("settings_swipe_tag_new_title"))
        field.returnKeyType = .done
        field.accessibilityLabel = strings("passage_editor_new_tag_hint")
        let delegate = InputDelegate(maxUnits: TagChoice.maxName) { [weak self] in self?.add() }
        fieldDelegate = delegate
        field.delegate = delegate
        card.addArrangedSubview(Self.edged(field))
        let add = Button(theme: theme, clock: clock, kind: .primary, title: strings("settings_swipe_tag_add")) { [weak self] in self?.add()
        }
        card.addArrangedSubview(Self.edged(add, top: Metrics.spaceXL))
        let cancel = Button(theme: theme, clock: clock, kind: .secondary, title: strings("dialog_cancel")) { [weak self] in self?.close() }
        card.addArrangedSubview(Self.edged(cancel, top: Metrics.spaceS, bottom: Metrics.spaceM))
    }

    required init?(coder: NSCoder) { nil }

    override func show(in host: UIView) {
        super.show(in: host)
        field.becomeFirstResponder()
    }

    private func add() {
        guard !isClosing, let name = TagChoice.cleanName(field.text ?? "") else { return }
        field.resignFirstResponder()
        close()
        onName(name)
    }
}
