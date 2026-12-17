import Core
import UIKit

/// The first sign-in step: an email and Send the code. The field shows as it is typed whether it
/// is an email. A code that went out opens the form for it (`openCode`); a request that did not
/// says why under the form. Sign in with Apple and with Google sign in through the provider's own
/// sheet and go back to where the form was opened from (`done`); Google only when the app has a
/// client at Google. The first sign-in makes the account, which the line under the buttons says,
/// with the Privacy policy and the Terms of use.
@MainActor
final class SignInScreen: Screen {
    typealias RequestCode = (_ email: String, _ onResult: @escaping (AccountResult<Void>) -> Void) -> Void
    typealias ProviderLogIn = (_ onEnded: @escaping (ProviderOutcome) -> Void) -> Void

    private let theme: () -> Theme
    private let clock: FrameClock
    private let strings: Strings
    private let requestCode: RequestCode
    private let openCode: (String) -> Void
    private let logInWithApple: ProviderLogIn
    private let logInWithGoogle: ProviderLogIn?
    private let done: () -> Void

    private var allParts: [UIView] = []
    private var email: CheckedField?
    private var notice: Label?
    private var button: Button?
    private var apple: UIControl?
    private var google: Button?

    /// A request was sent and its answer has not come yet.
    private var waiting = false

    init(
        kind: String, theme: @escaping () -> Theme, clock: FrameClock, strings: Strings, requestCode: @escaping RequestCode,
        openCode: @escaping (String) -> Void, logInWithApple: @escaping ProviderLogIn, logInWithGoogle: ProviderLogIn?,
        done: @escaping () -> Void
    ) {
        self.theme = theme
        self.clock = clock
        self.strings = strings
        self.requestCode = requestCode
        self.openCode = openCode
        self.logInWithApple = logInWithApple
        self.logInWithGoogle = logInWithGoogle
        self.done = done
        super.init(kind: kind)
    }

    override func createView() -> UIView {
        let theme = theme()
        let column = ActionColumn(theme: theme, restorationId: "sign_in")
        column.setBackdrop(AccountBackdrop.of(theme.palette), theme: theme)
        column.addContent(AccountTitle.row(theme: theme, clock: clock, strings: strings, title: strings("sign_in_title"), screen: self))
        column.addContent(
            Label(theme: theme, style: .body, text: strings("sign_in_intro"), color: theme.palette.textSecond), top: Metrics.spaceS)
        let input = Input(theme: theme, hint: strings("sign_in_email_hint"), leadingIcon: FieldIcons.envelope(theme.palette.textSecond))
        input.restorationIdentifier = "email"
        input.keyboardType = .emailAddress
        input.textContentType = .emailAddress
        input.autocapitalizationType = .none
        input.autocorrectionType = .no
        input.returnKeyType = .send
        input.accessibilityLabel = strings("sign_in_email_hint")
        input.addAction(UIAction { [weak self] _ in self?.update() }, for: .editingChanged)
        input.addAction(UIAction { [weak self] _ in self?.submit() }, for: .editingDidEndOnExit)
        let email = CheckedField(theme: theme, strings: strings, input: input, trim: true, breaks: AccountForm.emailBreaks)
        self.email = email
        email.add(to: column, top: Metrics.spaceXL)
        let notice = Label(theme: theme, style: .body, color: theme.palette.attention)
        notice.isHidden = true
        self.notice = notice
        column.addContent(notice, top: Metrics.spaceM)
        let button = Button(theme: theme, clock: clock, title: strings("sign_in_send_code")) { [weak self] in self?.submit() }
        self.button = button
        column.addAction(button, top: ActionColumn.firstActionSpace)
        let apple = appleButton(theme: theme) { [weak self] in self?.submit(.apple) }
        self.apple = apple
        column.addActionUnderKeyboard(apple, top: Metrics.spaceM)
        if logInWithGoogle != nil {
            let google = googleButton(theme: theme, clock: clock, strings: strings) { [weak self] in self?.submit(.google) }
            self.google = google
            column.addActionUnderKeyboard(google, top: Metrics.spaceM)
        }
        column.addActionUnderKeyboard(
            LegalText.view(theme: theme, strings: strings, template: "sign_in_agree", style: .caption), top: Metrics.spaceM)
        update()
        allParts = column.parts()
        return column
    }

    override func parts() -> [UIView] { allParts }

    /// An email restored after a relaunch is checked as if typed.
    override func restorePendingViews() {
        super.restorePendingViews()
        update()
    }

    /// Send the code is possible once an email is typed and no answer is waited for.
    private func update() {
        email?.refresh()
        button?.isEnabled = !waiting && email?.holds == true
        apple?.isEnabled = !waiting
        apple?.alpha = waiting ? 0.5 : 1
        google?.isEnabled = !waiting
    }

    private func submit(_ provider: OauthProvider) {
        guard !waiting, let logIn = provider == .apple ? logInWithApple : logInWithGoogle else { return }
        waiting = true
        notice?.isHidden = true
        update()
        logIn { [weak self] outcome in
            guard let self else { return }
            waiting = false
            if outcome == .signedIn {
                signedIn(notice, theme: theme(), clock: clock, strings: strings, done: done)
            } else if let key = outcome.notice(provider) {
                showNotice(key)
            }
            update()
        }
    }

    private func submit() {
        guard let field = email, !waiting, field.holds else { return }
        let typed = field.typed
        waiting = true
        notice?.isHidden = true
        update()
        requestCode(typed) { [weak self] outcome in
            guard let self else { return }
            waiting = false
            switch outcome {
            case .done: openCode(typed)
            case .refused(let status, _): showNotice(AccountForm.codeRequestRefusal(status).notice)
            case .unavailable: showNotice("account_no_answer")
            }
            update()
        }
    }

    private func showNotice(_ key: String) {
        notice?.show(strings(key))
        notice?.isHidden = false
        UIAccessibility.post(notification: .announcement, argument: strings(key))
    }
}
