import Core
import UIKit

/// The signed-in account: its picture, name and email, then change the name, sign out and delete
/// account. It shows what `loadAccount` reads, again each time `accountNews` tells of a change. The
/// rows run through `rename`, `logOut` and `deleteAccount`; once signed out it goes on through
/// `left`, told whether the phone's data went too.
@MainActor
final class UserScreen: Screen {
    typealias Load = (_ onLoaded: @escaping (Result<AccountSummary?, any Error>) -> Void) -> Void
    typealias Call = (_ onResult: @escaping (AccountResult<Void>) -> Void) -> Void
    typealias Rename = (_ name: String, _ onResult: @escaping (AccountResult<Void>) -> Void) -> Void
    typealias Delete = (_ wipePhone: Bool, _ onResult: @escaping (AccountResult<Void>) -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let accountNews: AccountNews
    private let loadAccount: Load
    private let rename: Rename
    private let logOut: Call
    private let deleteAccount: Delete
    private let left: (_ phoneWiped: Bool) -> Void
    private let report: () -> Void

    private var frame: SettingsFrame?

    /// Holds the account's picture, name and email.
    private let hero = UIStackView()

    /// The account as shown; nil until it is read.
    private var account: AccountSummary?

    /// Hears of each change of the account while the screen is on the stack.
    private var following: AccountNews.Following?

    /// A call was made and its answer has not come yet, so no other starts.
    private var waiting = false

    init(
        kind: String, theme: @escaping () -> Theme, clock: FrameClock, strings: Strings,
        accountNews: AccountNews, loadAccount: @escaping Load,
        rename: @escaping Rename, logOut: @escaping Call, deleteAccount: @escaping Delete,
        left: @escaping (_ phoneWiped: Bool) -> Void, report: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.accountNews = accountNews
        self.loadAccount = loadAccount
        self.rename = rename
        self.logOut = logOut
        self.deleteAccount = deleteAccount
        self.left = left
        self.report = report
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        // The account's name heads the page, so the title row holds only the arrow and the bug.
        let frame = SettingsFrame(
            screen: self, theme: theme, clock: clock, strings: strings, title: "", report: report, restoredScrollY: nil)
        self.frame = frame
        let column = frame.column
        hero.axis = .vertical
        column.addArrangedSubview(hero)
        let accent = theme.palette.accent
        let rows = [
            row(FieldIcons.person(accent), "account_name_change", "account_name_change_line") { [weak self] in self?.askName() },
            row(RowIcons.of(RowIcons.upload, accent), "settings_log_out", "settings_log_out_line") { [weak self] in
                guard let self else { return }
                call("settings_account_failed", logOut) { [weak self] in self?.left(false) }
            },
            row(RowIcons.of(RowIcons.trash, accent), "settings_delete_account", "settings_delete_account_line") {
                [weak self] in self?.confirmDelete()
            },
        ]
        RowGroup.add(to: column, theme: theme, heading: strings("settings_account"), rows: rows)
        following = accountNews.follow { [weak self] in MainActor.assumeIsolated { self?.reload() } }
        reload()
        return frame.root
    }

    override func parts() -> [UIView] { frame?.column.arrangedSubviews ?? [] }

    private func reload() {
        loadAccount { [weak self] loaded in
            // A failure is in the device log already.
            guard let self, case .success(let read) = loaded else { return }
            guard let next = read else {
                // Signed out by something else than a row here, as when the screen was built again
                // before the answer came. A row's own answer leaves by itself.
                if !waiting { left(false) }
                return
            }
            guard next != account else { return }
            account = next
            hero.arrangedSubviews.forEach { $0.removeFromSuperview() }
            hero.addArrangedSubview(AccountHero(theme: theme(), clock: clock, strings: strings, account: next, email: next.email))
        }
    }

    private func row(_ icon: Artwork, _ title: String, _ line: String, _ onPress: @escaping () -> Void) -> UIView {
        let row = RowGroup.row(theme: theme(), clock: clock, icon: icon, title: strings(title), onPress: onPress)
        row.subtitle = strings(line)
        return row
    }

    /// Opens the question for a new name; the old one stays shown until the server has taken the new one.
    private func askName() {
        guard !waiting, let root = frame?.root, let account else { return }
        AccountNameDialog(theme: theme(), clock: clock, strings: strings, current: account.userName) { [weak self] name in
            guard let self else { return }
            let rename = rename
            call("account_name_failed", { rename(name, $0) }) {}
        }.show(in: root)
    }

    /// The question before the account is deleted, with the choice of the phone's data too.
    private func confirmDelete() {
        guard !waiting, let root = frame?.root else { return }
        DeleteAccountDialog(theme: theme(), clock: clock, strings: strings) { [weak self] wipePhone in
            guard let self else { return }
            let delete = deleteAccount
            call("settings_account_failed", { delete(wipePhone, $0) }) { [weak self] in self?.left(wipePhone) }
        }.show(in: root)
    }

    /// Runs `start` unless another call waits for its answer, then `done`; one that did not work says `failed`.
    private func call(_ failed: String, _ start: Call, _ done: @escaping () -> Void) {
        guard !waiting else { return }
        waiting = true
        start { [weak self] outcome in
            guard let self else { return }
            waiting = false
            if outcome.isDone { return done() }
            // The server may have ended the session with its answer.
            reload()
            guard let root = frame?.root else { return }
            Toast.show(strings(failed), in: root.window ?? root, theme: theme(), clock: clock)
        }
    }
}
