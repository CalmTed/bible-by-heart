import AuthenticationServices
import Core
import UIKit

/// Apple's own sign-in sheet, over `window`. The only class that knows AuthorizationServices'
/// Apple ID request; the app sees Apple's token, code and nonce, or how it ended. It keeps itself
/// while the sheet is open.
@MainActor
final class AppleSignIn: NSObject, ASAuthorizationControllerDelegate, ASAuthorizationControllerPresentationContextProviding {
    enum Answer {
        /// The person signed in: `idToken` was asked over `nonce`'s hash; `code` lets the server
        /// keep the grant it revokes when the account is deleted.
        case token(idToken: String, code: String?, nonce: AppleNonce)

        case ended(ProviderOutcome)
    }

    private let window: UIWindow
    private var nonce = AppleNonce()
    private var onAnswer: ((Answer) -> Void)?
    private var controller: ASAuthorizationController?
    private var keptWhileOpen: AppleSignIn?

    init(window: UIWindow) {
        self.window = window
    }

    /// Opens the sheet; `onAnswer` hears how it ended on the main thread, once.
    func ask(onAnswer: @escaping (Answer) -> Void) {
        nonce = AppleNonce()
        self.onAnswer = onAnswer
        let request = ASAuthorizationAppleIDProvider().createRequest()
        // The email only: the server makes the login name from it, and the person's name is not asked for.
        request.requestedScopes = [.email]
        request.nonce = nonce.hashed
        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = self
        controller.presentationContextProvider = self
        self.controller = controller
        keptWhileOpen = self
        controller.performRequests()
    }

    nonisolated func authorizationController(
        controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization
    ) {
        let credential = authorization.credential as? ASAuthorizationAppleIDCredential
        let idToken = credential?.identityToken.map { String(decoding: $0, as: UTF8.self) }
        let code = credential?.authorizationCode.map { String(decoding: $0, as: UTF8.self) }
        MainActor.assumeIsolated {
            guard let idToken, !idToken.isEmpty else { return finish(.ended(.noToken)) }
            finish(.token(idToken: idToken, code: code, nonce: nonce))
        }
    }

    nonisolated func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: any Error) {
        let cancelled = (error as? ASAuthorizationError)?.code == .canceled
        MainActor.assumeIsolated { finish(.ended(cancelled ? .cancelled : .noToken)) }
    }

    nonisolated func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        MainActor.assumeIsolated { window }
    }

    private func finish(_ answer: Answer) {
        controller = nil
        keptWhileOpen = nil
        let heard = onAnswer
        onAnswer = nil
        heard?(answer)
    }
}
