import Core
import UIKit

/// The report form the bug opens: a line on what goes with a report, a field for what went wrong
/// or what the person wishes for, an optional email for a reply, and Send. The email goes only
/// when it is given. Send hands the text, the email and the screen the form was opened `from` to
/// `keep`, which keeps it on the phone and sends it when it can; once it is kept, the form gives
/// way to a thank-you whose button `close`s the screen. A report not kept says so and the text
/// stays, to send again. `sent` builds the screen as the thank-you, as it was left.
///
/// When the person is signed in, a box to tick takes the email field's place: ticked, the report
/// goes with the account's email (`withAccount`, off until ticked). `accountEmail` hands that
/// email over, or nothing when no one is signed in; it may arrive after the form is shown.
@MainActor
final class ReportScreen: Screen {
    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    let from: String
    private let keep: (_ text: String, _ email: String?, _ from: String, _ onKept: @escaping (Bool) -> Void) -> Void
    private let close: () -> Void
    private let accountNews: AccountNews
    private let loadAccount: UserScreen.Load

    /// Hears of each change of the account while the screen is on the stack.
    private var following: AccountNews.Following?

    /// The signed-in account's email, once it is known; nil while no one is signed in.
    private var account: String?

    /// The account's email goes with the report: the box is ticked.
    private(set) var withAccount: Bool

    /// The report is kept: the thank-you is shown.
    private(set) var sent: Bool

    /// Send was pressed and the report is being kept, so it is kept once.
    private var keeping = false

    /// Holds the form's column, or the thank-you's once the report is kept.
    private let holder = UIView()
    private var input: TextArea?
    private var emailInput: Input?
    private var emailSlot: UIStackView?
    private var emailNote: Label?
    private var sendButton: Button?
    private var notKept: Label?
    private var allParts: [UIView] = []
    private let textWatch = TextWatch()

    init(
        kind: String,
        theme: @escaping () -> Theme,
        clock: FrameClock,
        strings: Strings,
        from: String,
        sent: Bool,
        withAccount: Bool,
        accountNews: AccountNews,
        loadAccount: @escaping UserScreen.Load,
        keep: @escaping (_ text: String, _ email: String?, _ from: String, _ onKept: @escaping (Bool) -> Void) -> Void,
        close: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.from = from
        self.sent = sent
        self.withAccount = withAccount
        self.accountNews = accountNews
        self.loadAccount = loadAccount
        self.keep = keep
        self.close = close
        super.init(kind: kind)
    }

    /// Sends `text` as the report, with `email` for a reply when the person gave one, unless the
    /// text holds nothing, the email is not one the API takes, or a report is already on its way.
    func send(_ text: String, email: String?) {
        let replyTo = email?.trimmingCharacters(in: .whitespacesAndNewlines)
        let given = replyTo?.isEmpty == false ? replyTo : nil
        if keeping || sent || text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { return }
        if let given, !Report.isEmail(given) { return }
        keeping = true
        notKept?.isHidden = true
        updateSend()
        keep(Self.fitted(text), given, from) { [weak self] kept in
            guard let self else { return }
            keeping = false
            if kept {
                sent = true
                showThanks()
            } else {
                notKept?.isHidden = false
                updateSend()
            }
        }
    }

    /// `text` trimmed and cut to what the API takes, never inside a character such as an emoji.
    static func fitted(_ text: String) -> String {
        var cut = ""
        var units = 0
        for character in text.trimmingCharacters(in: .whitespacesAndNewlines) {
            units += character.utf16.count
            if units > Report.textMax { break }
            cut.append(character)
        }
        return cut
    }

    override func createView() -> UIView {
        if sent { showThanks() } else { showForm() }
        return holder
    }

    override func parts() -> [UIView] { allParts }

    override func save(into state: inout JsonObject) {
        state[Self.fromKey] = .string(from)
        state[Self.sentKey] = .boolean(sent)
        state[Self.accountKey] = .boolean(withAccount)
    }

    /// The email the report goes with: the account's when its box is ticked, else what the email field holds.
    private var replyEmail: String? {
        if let account { return withAccount ? account : nil }
        return emailInput?.text
    }

    private func readAccount() {
        loadAccount { [weak self] loaded in
            if case .success(let account) = loaded { self?.showAccount(account?.email ?? "") }
        }
    }

    /// Shows the account's box in the email field's place when someone is signed in, the field when `email` is empty.
    private func showAccount(_ email: String) {
        // The tick was for the account it was given for, so it goes with that account.
        if email.isEmpty || (account != nil && email != account) { withAccount = false }
        guard let slot = emailSlot, email != account ?? "" else { return }
        if email.isEmpty {
            account = nil
            slot.arrangedSubviews.forEach { $0.removeFromSuperview() }
            slot.addArrangedSubview(makeEmailField(theme()))
            emailNote?.isHidden = false
            updateSend()
            return
        }
        account = email
        let box = CheckBox(theme: theme(), clock: clock, title: strings.format("report_account_email", email), on: withAccount) {
            [weak self] on in self?.withAccount = on
        }
        box.accessibilityIdentifier = "report_account_box"
        slot.arrangedSubviews.forEach { $0.removeFromSuperview() }
        // The typed email goes with its field: the account's email is the one that goes.
        emailInput = nil
        slot.addArrangedSubview(box)
        emailNote?.isHidden = true
        updateSend()
    }

    private func titleRow(_ theme: Theme, _ title: String) -> UIView {
        let back = makeBackButton(theme: theme, clock: clock, strings: strings)
        let row = UIStackView(arrangedSubviews: [back, Label(theme: theme, style: .title, text: title)])
        row.axis = .horizontal
        row.alignment = .center
        return row
    }

    /// A fresh column in the holder, in place of the one before.
    private func newColumn(_ theme: Theme) -> ActionColumn {
        holder.subviews.forEach { $0.removeFromSuperview() }
        let column = ActionColumn(theme: theme, restorationId: "report")
        column.frame = holder.bounds
        column.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        holder.addSubview(column)
        return column
    }

    private func showForm() {
        let theme = theme()
        let p = theme.palette
        let column = newColumn(theme)
        column.addContent(titleRow(theme, strings("report_title")))
        column.addContent(Label(theme: theme, style: .body, text: strings("report_intro_iphone"), color: p.textSecond), top: Metrics.spaceS)
        column.addContent(Label(theme: theme, style: .caption, text: AppVersion.line(strings), color: p.textSecond), top: Metrics.spaceS)
        let input = TextArea(theme: theme, style: .body, minLines: Self.inputLines, hint: strings("report_hint"))
        input.delegate = textWatch
        textWatch.onChange = { [weak self] in self?.updateSend() }
        self.input = input
        column.addContent(input, top: Metrics.spaceXL)
        // The slot holds the email field, or the account's box once the account is known.
        account = nil
        let emailSlot = UIStackView(arrangedSubviews: [makeEmailField(theme)])
        emailSlot.axis = .vertical
        self.emailSlot = emailSlot
        column.addContent(emailSlot, top: Metrics.spaceM)
        let emailNote = Label(theme: theme, style: .caption, text: strings("report_email_note"), color: p.textSecond)
        self.emailNote = emailNote
        column.addContent(emailNote, top: Metrics.spaceS)
        let notKept = Label(theme: theme, style: .body, text: strings("report_not_kept"), color: p.attention)
        notKept.isHidden = true
        self.notKept = notKept
        column.addContent(notKept, top: Metrics.spaceM)
        let sendButton = Button(theme: theme, clock: clock, title: strings("report_send")) { [weak self] in
            guard let self else { return }
            send(self.input?.text ?? "", email: self.replyEmail)
        }
        self.sendButton = sendButton
        column.addAction(sendButton, top: ActionColumn.firstActionSpace)
        updateSend()
        allParts = column.parts()
        following = accountNews.follow { [weak self] in MainActor.assumeIsolated { self?.readAccount() } }
        readAccount()
    }

    private func makeEmailField(_ theme: Theme) -> Input {
        let field = Input(theme: theme, hint: strings("report_email_hint"))
        field.keyboardType = .emailAddress
        field.textContentType = .emailAddress
        field.autocapitalizationType = .none
        field.autocorrectionType = .no
        field.addAction(UIAction { [weak self] _ in self?.updateSend() }, for: .editingChanged)
        emailInput = field
        return field
    }

    private func showThanks() {
        let theme = theme()
        input = nil
        emailInput = nil
        emailSlot = nil
        emailNote = nil
        sendButton = nil
        notKept = nil
        let column = newColumn(theme)
        column.addContent(titleRow(theme, strings("report_thanks_title")))
        column.addContent(
            Label(theme: theme, style: .body, text: strings("report_thanks"), color: theme.palette.textSecond), top: Metrics.spaceS)
        let back = Button(theme: theme, clock: clock, title: strings("report_back"), onPress: close)
        column.addAction(back, top: ActionColumn.firstActionSpace)
        allParts = column.parts()
    }

    /// Send waits for a text, and for an email when one is typed that the API does not take.
    private func updateSend() {
        guard let input else { return }
        input.followText()
        let typed = (emailInput?.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        let emailReady = typed.isEmpty || Report.isEmail(typed)
        sendButton?.isEnabled = !keeping && !input.text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && emailReady
    }

    /// The field's height in lines before the person types, room for a few sentences.
    private static let inputLines = 5

    private static let fromKey = "from"
    private static let sentKey = "sent"
    private static let accountKey = "account"

    /// The screen the form was opened from, as `save` wrote it.
    static func from(_ state: JsonObject) -> String {
        guard case .string(let from)? = state[fromKey] else { return "unknown" }
        return from
    }

    /// Whether the account's box was ticked when `state` was saved.
    static func withAccount(_ state: JsonObject) -> Bool {
        guard case .boolean(let on)? = state[accountKey] else { return false }
        return on
    }

    static func sent(_ state: JsonObject) -> Bool {
        guard case .boolean(let sent)? = state[sentKey] else { return false }
        return sent
    }
}

/// Tells the screen each change of the report's text.
@MainActor
private final class TextWatch: NSObject, UITextViewDelegate {
    var onChange: () -> Void = {}

    func textViewDidChange(_ textView: UITextView) { onChange() }
}
