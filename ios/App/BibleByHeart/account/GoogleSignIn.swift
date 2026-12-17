import AuthenticationServices
import Core
import UIKit

/// Google's sign-in page in the system's web sheet, over `window`. The only class that knows
/// AuthenticationServices' web session; the app sees Google's code for `google` or how it ended.
/// It keeps itself while the sheet is open.
@MainActor
final class GoogleSignIn: NSObject, ASWebAuthenticationPresentationContextProviding {
    enum Answer {
        /// The person chose an account: `code`, traded with `google`'s verifier, gives the token.
        case code(String, GoogleWebSignIn)

        case ended(ProviderOutcome)
    }

    private let window: UIWindow
    private var session: ASWebAuthenticationSession?

    init(window: UIWindow) {
        self.window = window
    }

    /// Opens the sheet; `onAnswer` hears how it ended on the main thread, once.
    func ask(onAnswer: @escaping (Answer) -> Void) {
        guard let google = GoogleWebSignIn.fresh(), let url = google.authorizationUrl else { return onAnswer(.ended(.notOnPhone)) }
        let heard = OnMain(onAnswer)
        let me = OnMain(self)
        let session = ASWebAuthenticationSession(url: url, callbackURLScheme: google.callbackScheme) { callback, error in
            let answer = OnMain(Self.answer(google, callback, error))
            DispatchQueue.main.async {
                MainActor.assumeIsolated {
                    me.value.session = nil
                    heard.value(answer.value)
                }
            }
        }
        session.presentationContextProvider = self
        self.session = session
        if !session.start() {
            self.session = nil
            onAnswer(.ended(.notOnPhone))
        }
    }

    nonisolated func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        MainActor.assumeIsolated { window }
    }

    nonisolated private static func answer(_ google: GoogleWebSignIn, _ callback: URL?, _ error: (any Error)?) -> Answer {
        if let error = error as? ASWebAuthenticationSessionError, error.code == .canceledLogin { return .ended(.cancelled) }
        guard let callback else { return .ended(.noToken) }
        switch google.read(callback) {
        case .code(let code): return .code(code, google)
        case .refused: return .ended(.cancelled)
        case .unreadable: return .ended(.noToken)
        }
    }
}
