import Core
import UIKit

/// Asks the day whose season the app shows, typed as 2027-03-26; an empty field is today. `onDay`
/// is told once, with nil for today. Text that is no date runs `onWrong` and leaves the dialog open.
@MainActor
final class SeasonDayDialog: Dialog {
    private let onDay: (LocalDate?) -> Void
    private let onWrong: () -> Void
    private let field: Input
    private var fieldDelegate: InputDelegate?

    init(theme: Theme, clock: FrameClock, strings: Strings, onWrong: @escaping () -> Void, onDay: @escaping (LocalDate?) -> Void) {
        self.onDay = onDay
        self.onWrong = onWrong
        field = Input(theme: theme, hint: strings("settings_try_season_hint"))
        super.init(theme: theme, clock: clock, title: strings("settings_try_season"))
        field.keyboardType = .numbersAndPunctuation
        field.accessibilityLabel = strings("settings_try_season_hint")
        field.text = SeasonDay.tried?.description
        let delegate = InputDelegate { [weak self] in self?.submit() }
        fieldDelegate = delegate
        field.delegate = delegate
        card.addArrangedSubview(Self.edged(field))
        let show = Button(theme: theme, clock: clock, kind: .primary, title: strings("settings_try_season_show")) { [weak self] in
            self?.submit()
        }
        card.addArrangedSubview(Self.edged(show, top: Metrics.spaceXL))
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
        let typed = (field.text ?? "").trimmingCharacters(in: .whitespaces)
        let day = SeasonDay.parse(typed)
        if day == nil, !typed.isEmpty { return onWrong() }
        field.resignFirstResponder()
        close()
        onDay(day)
    }
}
