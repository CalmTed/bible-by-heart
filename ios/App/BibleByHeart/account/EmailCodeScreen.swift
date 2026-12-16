import Core
import UIKit

/// The second sign-in step: the code sent to `email`. The sign-in goes as soon as six digits are
/// typed or pasted, or with Sign in; one that works calls `done`. A wrong or old code says so
/// under the form, never with a count; Send a new code asks for another (`requestCode`).
@MainActor
final class EmailCodeScreen: Screen {
    typealias LogIn = (_ email: String, _ code: String, _ onResult: @escaping (AccountResult<Void>) -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    let email: String
    private let logIn: LogIn
    private let requestCode: SignInScreen.RequestCode
    private let done: () -> Void

    private var allParts: [UIView] = []
    private var code: CheckedField?
    private var notice: Label?
    private var button: Button?
    private var again: TextLink?

    /// A sign-in or a new code was asked for and its answer has not come yet.
    private var waiting = false

    /// The code last sent for a sign-in, so the same code is not sent again on its own.
    private var tried = ""

    init(
        kind: String, theme: @escaping () -> Theme, clock: FrameClock, strings: Strings, email: String, logIn: @escaping LogIn,
        requestCode: @escaping SignInScreen.RequestCode, done: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.email = email
        self.logIn = logIn
        self.requestCode = requestCode
        self.done = done
        super.init(kind: kind)
    }

    override func save(into state: inout JsonObject) {
        state[Self.emailKey] = .string(email)
    }

    override func createView() -> UIView {
        let theme = theme()
        let column = ActionColumn(theme: theme, restorationId: "email_code")
        column.setBackdrop(AccountBackdrop.of(theme.palette), theme: theme)
        column.addContent(
            AccountTitle.row(theme: theme, clock: clock, strings: strings, title: strings("sign_in_code_title"), screen: self))
        column.addContent(
            Label(theme: theme, style: .body, text: strings.format("sign_in_code_intro", email), color: theme.palette.textSecond),
            top: Metrics.spaceS)
        // No restoration id: a code restored after a relaunch would sign in again by itself.
        let input = Input(theme: theme, hint: strings("sign_in_code_hint"))
        input.keyboardType = .numberPad
        input.textContentType = .oneTimeCode
        input.accessibilityLabel = strings("sign_in_code_hint")
        input.addAction(UIAction { [weak self] _ in self?.edited() }, for: .editingChanged)
        let code = CheckedField(theme: theme, strings: strings, input: input, trim: true, breaks: AccountForm.codeBreaks)
        self.code = code
        code.add(to: column, top: Metrics.spaceXL)
        let notice = Label(theme: theme, style: .body, color: theme.palette.attention)
        notice.isHidden = true
        self.notice = notice
        column.addContent(notice, top: Metrics.spaceM)
        let button = Button(theme: theme, clock: clock, title: strings("sign_in_button")) { [weak self] in self?.submit() }
        self.button = button
        column.addAction(button, top: ActionColumn.firstActionSpace)
        let again = TextLink(theme: theme, clock: clock, title: strings("sign_in_code_again")) { [weak self] in self?.sendAgain() }
        self.again = again
        let centered = UIStackView(arrangedSubviews: [again])
        centered.axis = .vertical
        centered.alignment = .center
        column.addActionUnderKeyboard(centered, top: Metrics.spaceM)
        update()
        allParts = column.parts()
        return column
    }

    override func parts() -> [UIView] { allParts }

    /// A whole code signs in by itself, once for each code typed.
    private func edited() {
        update()
        guard let field = code, field.holds, AccountForm.code(field.typed) != tried else { return }
        submit()
    }

    /// Sign in is possible once a whole code is typed and no answer is waited for.
    private func update() {
        code?.refresh()
        button?.isEnabled = !waiting && code?.holds == true
        again?.isEnabled = !waiting
    }

    private func submit() {
        guard let field = code, !waiting, field.holds else { return }
        let digits = AccountForm.code(field.typed)
        tried = digits
        start()
        logIn(email, digits) { [weak self] outcome in
            guard let self else { return }
            waiting = false
            switch outcome {
            case .done:
                signedIn(notice, theme: theme(), clock: clock, strings: strings, done: done)
            case .refused(let status, _): showNotice(AccountForm.codeSignInRefusal(status).notice)
            case .unavailable: showNotice("account_no_answer")
            }
            edited()
        }
    }

    private func sendAgain() {
        guard !waiting else { return }
        start()
        requestCode(email) { [weak self] outcome in
            guard let self else { return }
            waiting = false
            switch outcome {
            case .done:
                tried = ""
                code?.input.text = ""
                if let window = notice?.window { Toast.show(strings("sign_in_code_sent"), in: window, theme: theme(), clock: clock) }
            case .refused(let status, _): showNotice(AccountForm.codeRequestRefusal(status).notice)
            case .unavailable: showNotice("account_no_answer")
            }
            edited()
        }
    }

    private func start() {
        waiting = true
        notice?.isHidden = true
        update()
    }

    private func showNotice(_ key: String) {
        notice?.show(strings(key))
        notice?.isHidden = false
        UIAccessibility.post(notification: .announcement, argument: strings(key))
    }

    private static let emailKey = "email"

    /// The email a saved code screen was for; nil when the state holds none.
    static func email(_ state: JsonObject) -> String? {
        guard case .string(let email)? = state[emailKey], !email.trimmingCharacters(in: .whitespaces).isEmpty else { return nil }
        return email
    }
}
