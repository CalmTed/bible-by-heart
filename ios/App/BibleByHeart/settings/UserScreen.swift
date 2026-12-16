import Core
import UIKit

/// The signed-in account: its name and email, then sign out and delete account. Sign-out and
/// delete run through `logOut` and `deleteAccount`; a finished change goes on through `changed`,
/// told whether the phone's data went too.
@MainActor
final class UserScreen: Screen {
    typealias Call = (_ onResult: @escaping (AccountResult<Void>) -> Void) -> Void
    typealias Delete = (_ wipePhone: Bool, _ onResult: @escaping (AccountResult<Void>) -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let account: AccountSummary
    private let logOut: Call
    private let deleteAccount: Delete
    private let changed: (_ phoneWiped: Bool) -> Void
    private let report: () -> Void

    private var frame: SettingsFrame?
    private var allParts: [UIView] = []

    /// A sign-out or a deletion was asked for and its answer has not come yet.
    private var waiting = false

    init(
        kind: String, theme: @escaping () -> Theme, clock: FrameClock, strings: Strings, account: AccountSummary,
        logOut: @escaping Call, deleteAccount: @escaping Delete, changed: @escaping (_ phoneWiped: Bool) -> Void,
        report: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.account = account
        self.logOut = logOut
        self.deleteAccount = deleteAccount
        self.changed = changed
        self.report = report
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let frame = SettingsFrame(
            screen: self, theme: theme, clock: clock, strings: strings, title: account.shownName ?? strings("settings_account"),
            report: report, restoredScrollY: nil)
        self.frame = frame
        let column = frame.column
        if !account.email.isEmpty, account.email != frame.title.text {
            let email = Label(theme: theme, style: .body, text: account.email, color: theme.palette.textSecond)
            column.addArrangedSubview(email)
            column.setCustomSpacing(CGFloat(Metrics.spaceS), after: column.arrangedSubviews[column.arrangedSubviews.count - 2])
        }
        let accent = theme.palette.accent
        let out = RowGroup.row(theme: theme, clock: clock, icon: RowIcons.of(RowIcons.upload, accent), title: strings("settings_log_out")) {
            [weak self] in self?.logOutNow()
        }
        out.subtitle = strings("settings_log_out_line")
        let delete = RowGroup.row(
            theme: theme, clock: clock, icon: RowIcons.of(RowIcons.trash, accent), title: strings("settings_delete_account")
        ) { [weak self] in self?.confirmDelete() }
        delete.subtitle = strings("settings_delete_account_line")
        RowGroup.add(to: column, theme: theme, heading: strings("settings_account"), rows: [out, delete])
        allParts = column.arrangedSubviews
        return frame.root
    }

    override func parts() -> [UIView] { allParts }

    private func logOutNow() {
        guard !waiting else { return }
        waiting = true
        logOut { [weak self] outcome in self?.finish(outcome, phoneWiped: false) }
    }

    /// The question before the account is deleted, with the choice of the phone's data too.
    private func confirmDelete() {
        guard let root = frame?.root, !waiting else { return }
        DeleteAccountDialog(theme: theme(), clock: clock, strings: strings) { [weak self] wipePhone in
            guard let self else { return }
            waiting = true
            deleteAccount(wipePhone) { [weak self] outcome in self?.finish(outcome, phoneWiped: wipePhone) }
        }.show(in: root)
    }

    private func finish(_ outcome: AccountResult<Void>, phoneWiped: Bool) {
        waiting = false
        if outcome.isDone { return changed(phoneWiped) }
        guard let root = frame?.root else { return }
        Toast.show(strings("settings_account_failed"), in: root.window ?? root, theme: theme(), clock: clock)
    }
}
